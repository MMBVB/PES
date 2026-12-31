from __future__ import annotations
import uuid
from dataclasses import dataclass
from .config import Settings
from .context import build_context
from .providers import ModelProvider, ProviderReply
from .schemas import ChatRequest
from .storage import ConversationStore, assistant_idempotency_key


@dataclass
class ModelChoice:
    provider: ModelProvider
    model: str
    reason: str


class ModelRegistry:
    def __init__(self, provider: ModelProvider, default_model: str,
                 allowed_models: tuple[str, ...] | None = None,
                 mode_routes: dict[str, str] | None = None,
                 providers: dict[str, ModelProvider] | None = None,
                 model_provider_routes: dict[str, str] | None = None):
        self.provider = provider
        self.providers = dict(providers or {provider.name: provider})
        # Preserve the historical primary-provider hook used by tests and local overrides.
        self.providers.setdefault(provider.name, provider)
        self.default_model = default_model
        self.allowed_models = tuple(allowed_models or (default_model,))
        self.mode_routes = dict(mode_routes or {})
        self.model_provider_routes = dict(model_provider_routes or {})
        if default_model not in self.allowed_models:
            raise ValueError("Default model must be allow-listed")
        if any(model not in self.allowed_models for model in self.mode_routes.values()):
            raise ValueError("Mode route references a non-allow-listed model")
        if any(model not in self.allowed_models for model in self.model_provider_routes):
            raise ValueError("Provider route references a non-allow-listed model")
        if any(name not in self.providers for name in self.model_provider_routes.values()):
            raise ValueError("Model route references an unconfigured provider")

    def provider_for(self, model: str) -> ModelProvider:
        provider_name = self.model_provider_routes.get(model)
        if provider_name is None:
            return self.provider
        # Primary provider remains dynamically replaceable for test injection.
        if provider_name == self.provider.name:
            return self.provider
        return self.providers[provider_name]

    def select(self, request: ChatRequest) -> ModelChoice:
        if request.preferred_model and request.preferred_model in self.allowed_models:
            model = request.preferred_model
            return ModelChoice(self.provider_for(model), model, "explicit-allow-listed-preference")
        model = self.mode_routes.get(request.mode, self.default_model)
        reason = f"mode-route:{request.mode}" if request.mode in self.mode_routes else "default-safe-route"
        return ModelChoice(self.provider_for(model), model, reason)


class AIOrchestrator:
    def __init__(self, settings: Settings, registry: ModelRegistry, store: ConversationStore):
        self.settings, self.registry, self.store = settings, registry, store

    def prepare(self, owner: str, request: ChatRequest) -> tuple[str, ModelChoice, list[dict[str, str]]]:
        if len(request.message) > self.settings.max_request_chars:
            raise ValueError("message_too_large")
        conversation_id = request.conversation_id or str(uuid.uuid4())
        choice = self.registry.select(request)
        # Never trust client-supplied role-tagged history: it can forge assistant turns.
        # Conversation context is sourced only from owner-scoped backend storage.
        history = []
        if request.conversation_id:
            stored = self.store.history(owner, conversation_id, self.settings.max_history_messages)
            if request.client_message_id:
                stored = [item for item in stored if item.get("client_message_id") != request.client_message_id]
            history = [type("Turn", (), item)() for item in stored]
        bounded_request = request.model_copy(update={"history": history[-self.settings.max_history_messages:]})
        context = build_context(bounded_request, self.settings.max_history_messages, self.settings.max_context_chars)
        return conversation_id, choice, context

    def estimate_cost(self, model: str, input_tokens: int | None, output_tokens: int | None) -> float | None:
        prices = self.settings.model_prices.get(model)
        if not prices or input_tokens is None or output_tokens is None:
            return None
        return (input_tokens * float(prices.get("input_per_1m", 0)) +
                output_tokens * float(prices.get("output_per_1m", 0))) / 1_000_000

    async def complete(self, owner: str, request: ChatRequest, persist_assistant: bool = True) -> tuple[str, str, ProviderReply, str | None]:
        conversation_id, choice, context = self.prepare(owner, request)
        self.store.append(owner, conversation_id, "user", request.message,
                          client_message_id=request.client_message_id)
        reply = await choice.provider.complete(context, choice.model, self.settings.max_output_tokens)
        assistant_message_id = None
        if persist_assistant:
            assistant_message_id = self.store.append(owner, conversation_id, "assistant", reply.content,
                              provider=choice.provider.name, model=reply.model,
                              input_tokens=reply.input_tokens, output_tokens=reply.output_tokens,
                              client_message_id=assistant_idempotency_key(request.client_message_id))
        return conversation_id, choice.provider.name, reply, assistant_message_id
