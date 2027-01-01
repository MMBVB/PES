from __future__ import annotations
import json
import logging
import uuid
from contextlib import asynccontextmanager
from fastapi import FastAPI, Header, HTTPException, Request, Response
from fastapi.responses import StreamingResponse, JSONResponse
from .config import Settings
from .orchestrator import AIOrchestrator, ModelRegistry
from .providers import OpenAICompatibleProvider, ProviderUsage
from .schemas import ChatRequest, ChatResponse, Usage, MemoryExtractionRequest
from .security import SlidingWindowLimiter, authenticate, safe_error_code, validate_provider_url
from .storage import ConversationStore, assistant_idempotency_key
from .oidc import OidcVerifier
from .memory import build_extraction_messages, parse_memory_candidates
from .life import LifeRecordError, LifeStore
from pydantic import BaseModel, ConfigDict, Field

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
logger = logging.getLogger("pes.ai")
settings = Settings.from_env()
validate_provider_url(settings.provider_base_url)
provider = OpenAICompatibleProvider(settings.provider_base_url, settings.provider_api_key, settings.request_timeout_seconds, include_stream_usage=settings.stream_usage_enabled)

def _build_provider_registry() -> dict[str, OpenAICompatibleProvider]:
    """Load optional provider endpoints without embedding credentials in source/config files."""
    raw = __import__("os").getenv("PES_EXTRA_PROVIDERS_JSON", "{}")
    try:
        definitions = json.loads(raw)
    except json.JSONDecodeError as exc:
        raise ValueError("Invalid PES_EXTRA_PROVIDERS_JSON") from exc
    if not isinstance(definitions, dict):
        raise ValueError("PES_EXTRA_PROVIDERS_JSON must be an object")
    providers = {provider.name: provider}
    for name, definition in definitions.items():
        if not isinstance(name, str) or not name.strip() or name == provider.name or not isinstance(definition, dict):
            raise ValueError("Invalid extra provider definition")
        base_url = definition.get("base_url")
        key_env = definition.get("api_key_env")
        if not isinstance(base_url, str) or not isinstance(key_env, str) or not key_env.strip():
            raise ValueError("Each extra provider requires base_url and api_key_env")
        validate_provider_url(base_url)
        api_key = __import__("os").getenv(key_env, "")
        if not api_key:
            raise ValueError(f"Missing credential environment variable for provider {name}")
        providers[name] = OpenAICompatibleProvider(base_url, api_key, settings.request_timeout_seconds,
                                                   include_stream_usage=settings.stream_usage_enabled)
        providers[name].name = name
    unknown = set((settings.model_provider_routes or {}).values()) - set(providers)
    if unknown:
        raise ValueError("Model routes reference unconfigured providers: " + ",".join(sorted(unknown)))
    return providers

provider_registry = _build_provider_registry()
if __import__("os").getenv("PES_TEST_FAKE_PROVIDER", "").strip().lower() == "true":
    if settings.environment != "test":
        raise RuntimeError("PES_TEST_FAKE_PROVIDER is permitted only when PES_ENV=test")
    from .testing import DeterministicTestProvider
    provider = DeterministicTestProvider()
    provider_registry[provider.name] = provider
store = ConversationStore(settings.database_path)
orchestrator = AIOrchestrator(settings, ModelRegistry(provider, settings.default_model,
    settings.allowed_models or (settings.default_model,), settings.mode_routes or {},
    provider_registry, settings.model_provider_routes or {}), store)
limiter = SlidingWindowLimiter(settings.rate_limit_per_minute)
oidc_verifier = OidcVerifier(settings.oidc_issuer, settings.oidc_audience, settings.oidc_jwks_url,
                              timeout=min(settings.request_timeout_seconds, 5.0),
                              clock_skew_seconds=settings.oidc_clock_skew_seconds) if settings.auth_mode == "oidc" and settings.oidc_issuer and settings.oidc_jwks_url else None

def provider_is_configured(selected_provider, model: str | None = None) -> bool:
    """Fail closed unless a non-test model is explicitly approved as zero-cost."""
    if getattr(selected_provider, "test_only", False):
        return settings.environment == "test" and __import__("os").getenv("PES_TEST_FAKE_PROVIDER", "").strip().lower() == "true"
    if settings.environment != "test":
        if model is None or model not in settings.free_models:
            return False
        expected_provider = (settings.model_provider_routes or {}).get(model, orchestrator.registry.provider.name)
        if selected_provider.name != expected_provider:
            return False
    if selected_provider is orchestrator.registry.provider:
        return bool(settings.provider_api_key)
    return bool(getattr(selected_provider, "api_key", None))


@asynccontextmanager
async def lifespan(app: FastAPI):
    approved_free_route = any(
        provider_is_configured(orchestrator.registry.provider_for(model), model)
        for model in settings.free_models
    )
    if settings.environment == "production" and not approved_free_route:
        raise RuntimeError("Production requires a configured provider and an explicit PES_FREE_MODELS allow-list")
    if settings.auth_mode == "oidc" and oidc_verifier is None:
        if settings.environment == "production":
            raise RuntimeError("Production requires complete OIDC issuer, audience and JWKS configuration")
    yield

app = FastAPI(title="PES AI Gateway", version="0.3.0", docs_url=None if settings.environment == "production" else "/docs", redoc_url=None, lifespan=lifespan)

@app.middleware("http")
async def request_security_boundary(request: Request, call_next):
    if settings.environment == "production" and request.url.scheme != "https":
        return JSONResponse(status_code=400, content={"detail": {"code": "https_required"}})
    content_length = request.headers.get("content-length")
    if content_length:
        try:
            if int(content_length) > settings.max_context_chars * 4 + 16384:
                return JSONResponse(status_code=413, content={"detail": {"code": "request_too_large"}})
        except ValueError:
            return JSONResponse(status_code=400, content={"detail": {"code": "invalid_content_length"}})
    return await call_next(request)


async def owner_from_header(authorization: str | None) -> str:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Authentication required")
    supplied = authorization[7:].strip()
    if not supplied:
        raise HTTPException(status_code=401, detail="Invalid credentials")
    if settings.auth_mode == "static_test":
        return authenticate(authorization, settings.api_tokens)
    if oidc_verifier is None:
        raise HTTPException(status_code=503, detail="OIDC authentication is not configured")
    return await oidc_verifier.verify(supplied)


def validate_client_message_id(owner: str, conversation_id: str, client_message_id: str | None, content: str) -> dict | None:
    if not client_message_id:
        return None
    existing = store.get_by_client_message_id(owner, conversation_id, client_message_id)
    if existing is not None and (existing.get("role") != "user" or existing.get("content") != content):
        raise HTTPException(status_code=409, detail={"code": "client_message_id_conflict"})
    return existing

@app.get("/v1/models")
async def models(authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    model_ids = settings.allowed_models or (settings.default_model,)
    if settings.environment != "test":
        model_ids = tuple(
            model_id for model_id in model_ids
            if provider_is_configured(orchestrator.registry.provider_for(model_id), model_id)
        )
    return {"models": [{
        "id": model_id,
        "provider": orchestrator.registry.provider_for(model_id).name,
        "capabilities": ["text", "streaming"],
        "zero_cost_approved": settings.environment == "test" or model_id in settings.free_models,
    } for model_id in model_ids]}

@app.get("/health")
async def health():
    configured = any(provider_is_configured(orchestrator.registry.provider_for(model), model) for model in settings.free_models)
    if settings.environment == "test":
        configured = any(provider_is_configured(item) for item in provider_registry.values())
    return {"status": "ok", "provider_configured": configured, "environment": settings.environment}

@app.post("/v1/chat")
async def chat(request: ChatRequest, authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    conversation_id = request.conversation_id
    if conversation_id and request.client_message_id:
        validate_client_message_id(owner, conversation_id, request.client_message_id, request.message)
        cached = store.get_by_client_message_id(owner, conversation_id, assistant_idempotency_key(request.client_message_id))
        if cached is not None:
            cost = orchestrator.estimate_cost(cached.get("model") or "", cached.get("input_tokens"), cached.get("output_tokens"))
            input_tokens, output_tokens = cached.get("input_tokens"), cached.get("output_tokens")
            return ChatResponse(
                conversation_id=conversation_id, message_id=cached["id"], content=cached["content"],
                provider=cached.get("provider") or provider.name, model=cached.get("model") or settings.default_model,
                usage=Usage(input_tokens=input_tokens, output_tokens=output_tokens,
                    total_tokens=(input_tokens + output_tokens) if input_tokens is not None and output_tokens is not None else None,
                    cost_usd_estimate=cost, cost_is_estimate=True),
            )
    selected_choice = orchestrator.registry.select(request)
    if not provider_is_configured(selected_choice.provider, selected_choice.model):
        raise HTTPException(status_code=503, detail={"code": "provider_not_configured", "message": "Selected AI provider/model is not configured or not approved for zero-cost use"})
    lease_token = None
    claimed_conversation_id = conversation_id
    try:
        if conversation_id and request.client_message_id:
            lease_token = store.claim_request(owner, conversation_id, request.client_message_id)
            if lease_token is None:
                raise HTTPException(status_code=409, detail={"code": "request_in_progress_or_completed"})
        conversation_id, provider_name, reply, assistant_message_id = await orchestrator.complete(
            owner, request, persist_assistant=lease_token is None)
        if lease_token is not None:
            assistant_message_id = store.append_assistant_and_complete_request(
                owner, claimed_conversation_id, request.client_message_id, lease_token,
                reply.content, provider_name, reply.model, reply.input_tokens, reply.output_tokens)
    except HTTPException:
        raise
    except ValueError as exc:
        code = str(exc)
        status = 409 if code in {"client_message_id_conflict", "idempotency_lease_lost"} else 413
        raise HTTPException(status_code=status, detail={"code": code})
    except Exception as exc:
        logger.warning("provider request failed code=%s", safe_error_code(exc))
        raise HTTPException(status_code=502, detail={"code": safe_error_code(exc), "message": "AI provider request failed"})
    finally:
        if lease_token is not None:
            store.release_request(owner, claimed_conversation_id or request.conversation_id, request.client_message_id, lease_token)
    cost = orchestrator.estimate_cost(reply.model, reply.input_tokens, reply.output_tokens)
    return ChatResponse(
        conversation_id=conversation_id, message_id=assistant_message_id, content=reply.content,
        provider=provider_name, model=reply.model,
        usage=Usage(input_tokens=reply.input_tokens, output_tokens=reply.output_tokens,
                    total_tokens=(reply.input_tokens + reply.output_tokens) if reply.input_tokens is not None and reply.output_tokens is not None else None,
                    cost_usd_estimate=cost, cost_is_estimate=True),
    )

@app.post("/v1/chat/stream")
async def chat_stream(request: ChatRequest, authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    try:
        conversation_id, choice, context = orchestrator.prepare(owner, request)
    except ValueError as exc:
        raise HTTPException(status_code=413, detail={"code": str(exc)})
    existing_user = validate_client_message_id(owner, conversation_id, request.client_message_id, request.message)
    cached_assistant = store.get_by_client_message_id(owner, conversation_id, assistant_idempotency_key(request.client_message_id)) if request.client_message_id else None
    if cached_assistant is not None:
        user_message_id = existing_user["id"] if existing_user else ""
        async def cached_events():
            yield "data: " + json.dumps({"type": "start", "conversation_id": conversation_id, "user_message_id": user_message_id}, ensure_ascii=False) + "\n\n"
            if cached_assistant["content"]:
                yield "data: " + json.dumps({"type": "delta", "content": cached_assistant["content"]}, ensure_ascii=False) + "\n\n"
            cost = orchestrator.estimate_cost(cached_assistant.get("model") or "", cached_assistant.get("input_tokens"), cached_assistant.get("output_tokens"))
            yield "data: " + json.dumps({
                "type": "done", "conversation_id": conversation_id, "message_id": cached_assistant["id"],
                "provider": cached_assistant.get("provider"), "model": cached_assistant.get("model"),
                "usage_available": cached_assistant.get("input_tokens") is not None and cached_assistant.get("output_tokens") is not None,
                "input_tokens": cached_assistant.get("input_tokens"), "output_tokens": cached_assistant.get("output_tokens"),
                "cost_usd_estimate": cost, "cost_is_estimate": True,
            }, ensure_ascii=False) + "\n\n"
        return StreamingResponse(cached_events(), media_type="text/event-stream", headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"})
    if not provider_is_configured(choice.provider, choice.model):
        raise HTTPException(status_code=503, detail={"code": "provider_not_configured_or_not_zero_cost_approved"})
    lease_token = None
    if request.client_message_id:
        lease_token = store.claim_request(owner, conversation_id, request.client_message_id)
        if lease_token is None:
            raise HTTPException(status_code=409, detail={"code": "request_in_progress_or_completed"})
    try:
        user_message_id = store.append(owner, conversation_id, "user", request.message,
            status="completed", client_message_id=request.client_message_id)
    except ValueError as exc:
        if lease_token is not None:
            store.release_request(owner, conversation_id, request.client_message_id, lease_token)
        raise HTTPException(status_code=409, detail={"code": str(exc)})
    async def events():
        content = ""
        completed = False
        yield "data: " + json.dumps({"type": "start", "conversation_id": conversation_id, "user_message_id": user_message_id}, ensure_ascii=False) + "\n\n"
        usage = ProviderUsage()
        try:
            async for chunk in choice.provider.stream(context, choice.model, settings.max_output_tokens):
                if lease_token is not None and not store.renew_request(owner, conversation_id, request.client_message_id, lease_token):
                    raise RuntimeError("idempotency_lease_lost")
                if isinstance(chunk, ProviderUsage):
                    usage = chunk
                    continue
                content += chunk
                yield "data: " + json.dumps({"type": "delta", "content": chunk}, ensure_ascii=False) + "\n\n"
            if not content:
                raise RuntimeError("empty_stream")
            cost = orchestrator.estimate_cost(choice.model, usage.input_tokens, usage.output_tokens)
            if lease_token is not None:
                assistant_message_id = store.append_assistant_and_complete_request(
                    owner, conversation_id, request.client_message_id, lease_token, content,
                    choice.provider.name, choice.model, usage.input_tokens, usage.output_tokens)
            else:
                assistant_message_id = store.append(owner, conversation_id, "assistant", content,
                    provider=choice.provider.name, model=choice.model,
                    input_tokens=usage.input_tokens, output_tokens=usage.output_tokens)
            completed = True
            yield "data: " + json.dumps({
                "type": "done", "conversation_id": conversation_id, "message_id": assistant_message_id,
                "provider": choice.provider.name, "model": choice.model,
                "usage_available": usage.input_tokens is not None and usage.output_tokens is not None,
                "input_tokens": usage.input_tokens, "output_tokens": usage.output_tokens,
                "cost_usd_estimate": cost, "cost_is_estimate": True,
            }, ensure_ascii=False) + "\n\n"
        except ValueError as exc:
            code = str(exc) if str(exc) in {"idempotency_lease_lost", "client_message_id_conflict"} else "provider_error"
            logger.warning("stream failed code=%s", code)
            yield "data: " + json.dumps({"type": "error", "code": code}, ensure_ascii=False) + "\n\n"
        except Exception as exc:
            logger.warning("stream failed code=%s", safe_error_code(exc))
            yield "data: " + json.dumps({"type": "error", "code": safe_error_code(exc)}, ensure_ascii=False) + "\n\n"
        finally:
            if lease_token is not None and not completed:
                store.release_request(owner, conversation_id, request.client_message_id, lease_token)
    return StreamingResponse(events(), media_type="text/event-stream", headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"})

@app.get("/v1/conversations/{conversation_id}/messages")
async def conversation_history(conversation_id: str, authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    messages = store.history(owner, conversation_id, 100)
    for message in messages:
        message["cost_usd_estimate"] = orchestrator.estimate_cost(
            message.get("model") or "", message.get("input_tokens"), message.get("output_tokens")
        ) if message.get("role") == "assistant" else None
    return {"conversation_id": conversation_id, "messages": messages}

@app.delete("/v1/conversations/{conversation_id}", status_code=204)
async def delete_conversation(conversation_id: str, authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    store.delete_conversation(owner, conversation_id)
    return Response(status_code=204)


@app.post("/v1/memory/candidates")
async def extract_memory_candidates(request: MemoryExtractionRequest, authorization: str | None = Header(default=None)):
    """Return untrusted, source-linked memory proposals; never persist or auto-confirm them."""
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    history = store.history(owner, request.conversation_id, 100)
    if request.source_message_ids:
        if len(set(request.source_message_ids)) != len(request.source_message_ids):
            raise HTTPException(status_code=422, detail={"code": "duplicate_source_message_id"})
        by_id = {item["id"]: item for item in history}
        if any(message_id not in by_id for message_id in request.source_message_ids):
            raise HTTPException(status_code=404, detail={"code": "memory_source_not_found"})
        selected = [by_id[message_id] for message_id in request.source_message_ids]
        selected.sort(key=lambda item: item["created_at"])
    else:
        selected = history[-40:]
    if not selected:
        raise HTTPException(status_code=404, detail={"code": "conversation_history_not_found"})
    total_chars = sum(len(item["content"]) for item in selected)
    if total_chars > settings.max_context_chars:
        raise HTTPException(status_code=413, detail={"code": "memory_source_too_large"})
    extraction_request = ChatRequest(message="Extract candidate memories from the stored conversation.", mode="companion")
    choice = orchestrator.registry.select(extraction_request)
    if not provider_is_configured(choice.provider, choice.model):
        raise HTTPException(status_code=503, detail={"code": "provider_not_configured_or_not_zero_cost_approved"})
    transcript = [{"id": item["id"], "role": item["role"], "content": item["content"]} for item in selected]
    source_ids = {item["id"] for item in selected}
    messages = build_extraction_messages(transcript)
    try:
        reply = await choice.provider.complete(messages, choice.model, min(settings.max_output_tokens, 900))
    except Exception as exc:
        logger.warning("memory extraction failed code=%s", safe_error_code(exc))
        raise HTTPException(status_code=502, detail={"code": "memory_extraction_failed"})
    candidates = parse_memory_candidates(reply.content, source_ids)
    return {
        "conversation_id": request.conversation_id,
        "candidates": candidates,
        "requires_user_approval": True,
        "stored": False,
    }


# P5 Life OS storage shares the configured SQLite database but uses a separate
# owner-scoped table and independent entity namespace.
life_store = LifeStore(settings.database_path)


class LifeRecordBody(BaseModel):
    model_config = ConfigDict(extra="forbid")
    id: str | None = Field(default=None, max_length=80)
    data: dict


@app.get("/v1/life/{kind}")
async def list_life_records(kind: str, limit: int = 100, offset: int = 0,
                            authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    try:
        records = life_store.list(owner, kind, limit=limit, offset=offset)
    except LifeRecordError as exc:
        raise HTTPException(status_code=422, detail={"code": str(exc)})
    return {"kind": kind, "records": records, "limit": limit, "offset": offset}


@app.post("/v1/life/{kind}", status_code=201)
async def create_life_record(kind: str, body: LifeRecordBody,
                             authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    try:
        record = life_store.save(owner, kind, body.data, body.id)
    except LifeRecordError as exc:
        raise HTTPException(status_code=422, detail={"code": str(exc)})
    return record


@app.get("/v1/life/{kind}/{record_id}")
async def get_life_record(kind: str, record_id: str,
                          authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    try:
        record = life_store.get(owner, kind, record_id)
    except LifeRecordError as exc:
        raise HTTPException(status_code=422, detail={"code": str(exc)})
    if record is None:
        raise HTTPException(status_code=404, detail={"code": "life_record_not_found"})
    return record


@app.put("/v1/life/{kind}/{record_id}")
async def update_life_record(kind: str, record_id: str, body: LifeRecordBody,
                             authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    try:
        existing = life_store.get(owner, kind, record_id)
        if existing is None:
            raise HTTPException(status_code=404, detail={"code": "life_record_not_found"})
        record = life_store.save(owner, kind, body.data, record_id)
    except LifeRecordError as exc:
        raise HTTPException(status_code=422, detail={"code": str(exc)})
    return record


@app.delete("/v1/life/{kind}/{record_id}", status_code=204)
async def delete_life_record(kind: str, record_id: str,
                             authorization: str | None = Header(default=None)):
    owner = await owner_from_header(authorization)
    limiter.check(owner)
    try:
        deleted = life_store.delete(owner, kind, record_id)
    except LifeRecordError as exc:
        raise HTTPException(status_code=422, detail={"code": str(exc)})
    if not deleted:
        raise HTTPException(status_code=404, detail={"code": "life_record_not_found"})
    return Response(status_code=204)
