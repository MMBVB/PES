# PES AI Architecture — P3

## Runtime topology

`Android UI → Chat feature contract → OIDC-authenticated PES AI Gateway → AI Orchestrator → Model Registry → Provider adapter`

The Android app never contains a provider key or OIDC client secret. The gateway owns access-token verification, provider credentials, rate limiting, context assembly, provider calls, usage accounting, and conversation persistence.

## Backend components

- **AI Gateway**: FastAPI HTTP boundary, RS256/JWKS OIDC authentication, request validation and response mapping.
- **AI Orchestrator**: coordinates context, model choice, provider invocation, persistence and usage.
- **Model Provider Interface**: async `complete` and `stream` contract, including optional streamed usage metadata.
- **Model Registry**: allow-listed model catalogue; mode-to-model routes and explicit preferred-model requests are accepted only when configured. Each model can resolve to a separately named provider adapter. Unknown preferences fall back to the configured mode/default route; unknown provider routes fail startup.
- **Request Manager**: request schema and size limits at the gateway; provider timeout.
- **Response Processor**: normalized provider reply and usage fields.
- **Conversation Manager**: owner-scoped SQLite history and deletion; Android persists the active conversation ID, selected mode and interrupted user-message idempotency key through `SavedStateHandle`; it reloads owner-scoped history after OIDC session restoration and can retry an interrupted final user turn without duplicating it.
- **Context Builder**: system policy, selected mode, bounded history, current user message.
- **Token & Cost Tracker**: provider usage captured when available; cost only estimated from explicitly configured prices. Streaming usage can be disabled for providers that reject `stream_options.include_usage`.
- **Error Handler**: stable error codes; raw provider exception content and secrets are not returned.
- **Safety Layer**: user/history are JSON-quoted as untrusted data; heuristic injection-pattern detection adds a warning to system context. This is defense-in-depth, not a complete injection detector. Model output is returned as text only and is never executed.

## Interaction modes and routing

Companion, Analyst, Coach, Researcher, Executor are selectable in the Chat UI and sent with each request as behavioral instructions, not claims of specialized tools or agents. The selected mode is preserved for a retry. Backend operators may configure `PES_ALLOWED_MODELS` and `PES_MODE_ROUTES_JSON` to route modes to allow-listed model IDs. The registry can route different allow-listed model IDs to independent OpenAI-compatible provider endpoints. Configure additional providers with `PES_EXTRA_PROVIDERS_JSON` (each entry contains `base_url` and `api_key_env`) and model mapping with `PES_MODEL_PROVIDER_ROUTES_JSON`. Secrets are read from environment variables on the backend only. Automatic failover is intentionally disabled until provider health/circuit-breaker and ambiguous-timeout idempotency semantics are implemented.

## Streaming

`POST /v1/chat/stream` emits SSE `delta`, then `done`; on mid-stream provider failure it emits `error`. A failed stream is not marked as a completed assistant message. If the provider supplies usage, the gateway stores input/output tokens and returns an estimated cost when prices are configured. Missing usage is represented as unavailable, never fabricated.

## Current limitations

Android uses AppAuth Authorization Code + PKCE, encrypted session state and injected access tokens, but the live Keycloak browser flow has not been executed in this environment. The provider adapter supports OpenAI-compatible Chat Completions. Image/PDF/audio inputs, long-term memory, tool execution, multi-provider failover, provider revocation/introspection, managed encrypted production storage and distributed rate limiting are not implemented. SQLite and the in-process rate limiter are single-instance development components, not production multi-replica infrastructure.

### Provider route reporting and exact context budget

The model discovery endpoint reports the provider selected for each allow-listed model. Credential readiness is checked against the selected backend provider, so a secondary route does not depend on the primary provider key. Context budgeting measures the actual JSON-quoted strings sent upstream, including escaping overhead; history is trimmed against that exact budget and an oversized current message is rejected explicitly.


## Future local intelligence and shared memory (ADR-021)

PES has an approved architecture direction for genuine on-device language-model inference and provider-independent structured personal memory. This is a future phase and is **not implemented in P3**. The intended topology is:

```text
Chat / Orchestrator
  └── InferenceRouter
        ├── CloudInferenceAdapter → P3 AI Gateway → Model Provider Registry
        └── LocalInferenceAdapter → Runtime Adapter → Device-approved quantized model

Both routes ← ContextBuilder ← StructuredPersonalMemory + ConversationArchive
                                      ↑
                 Extraction → Validation → MemoryManagement
```

The local runtime and model are intentionally not selected yet. A device benchmark and license/security review must compare candidate Android runtimes and models. Selection uses measured RAM/storage/latency/throughput/thermal/battery limits and verified CPU/GPU/NPU support, not parameter count alone. Model manifests and artifact hashes, staged upgrade and rollback are required.

The future memory subsystem separates conversation archive, extraction proposals, validation, structured memory, semantic retrieval, context construction and user management. Memory records carry provenance, confidence, sensitivity and confirmation status. Cloud and local models use the same provider-neutral memory/context contract. Automatic extraction does not mean model fine-tuning.

Learning can be paused. Users can inspect sources, correct facts and delete a memory or topic. Deletion must cover primary records and derived indexes/caches/pending jobs; UI hiding is insufficient. Sensitive data and credentials are excluded by default. Local memory must be encrypted with Android Keystore-protected keys and excluded from logs and unapproved backups. Cloud sync requires a separate consent/security decision.

Automatic routing will distinguish transient availability/quota failures from authentication, validation and policy errors. It will preserve turn identity/context, avoid duplicate partial answers, apply bounded backoff and clearly label Online vs Offline mode and local limitations. See `docs/LOCAL_INTELLIGENCE_ROADMAP.md` and ADR-021.
