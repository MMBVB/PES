# PES AI Backend (P3)

FastAPI gateway with an OpenAI-compatible provider adapter. Provider credentials stay on the backend. The Android app authenticates with a public OIDC client and sends short-lived access tokens; the backend validates them against the configured issuer's JWKS.

## Local development

1. Start local Keycloak using [`../docs/P3_OIDC_KEYCLOAK_LOCAL.md`](../docs/P3_OIDC_KEYCLOAK_LOCAL.md).
2. From the repository root, create a local backend `.env` from the tracked safe template:

```bash
cd backend
cp .env.example .env
# Edit .env and set PES_PROVIDER_API_KEY only if you have a provider key.
```

3. Install and run (the explicit `source` step exports the `.env` values; Python does not load it automatically):

```bash
python -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
set -a
. ./.env
set +a
uvicorn pes_ai.main:app --host 127.0.0.1 --port 8000
```

A provider API key is required only for actual AI responses. Never put it in Android or commit it. `PES_AUTH_MODE=static_test` is reserved for isolated tests and is rejected in production.

## API

- `POST /v1/chat`: authenticated non-streaming response.
- `POST /v1/chat/stream`: authenticated SSE (`delta`, `done`, `error`). EOF without the provider `[DONE]` marker is an error and is not stored as a completed assistant response. When supported by the provider, stream usage is captured and persisted; costs are estimates based on configured per-model prices. Set `PES_STREAM_USAGE_ENABLED=false` for compatible providers that reject `stream_options.include_usage`.
- `GET /v1/conversations/{id}/messages`: owner-scoped history.
- `DELETE /v1/conversations/{id}`: owner-scoped deletion.
- `POST /v1/memory/candidates`: proposes source-linked candidates from stored owner-scoped history; no persistence or confirmation occurs on the backend.
- `GET /health`: basic health status; no credentials are returned.

Android sends a client-generated `client_message_id` for idempotent retries. The backend deduplicates user turns, removes the matching prior turn from retry context, and replays completed assistant responses for duplicate completed requests. Reusing an ID with different content is rejected. Streaming requests acquire an atomic SQLite lease before provider invocation; concurrent duplicates receive HTTP 409, failed streams release the lease for retry, completed requests retain a completed claim, and abandoned leases expire after 120 seconds.

All endpoints except `/health` require `Authorization: Bearer <OIDC access token>`. The backend validates RS256, issuer, API audience, expiration, issued-at and subject. The verified `sub` claim is used as the owner identifier. OIDC settings are provider-neutral: `PES_OIDC_ISSUER`, `PES_OIDC_AUDIENCE`, and `PES_OIDC_JWKS_URL`.

Before multi-instance production use, replace the in-process limiter with Redis and SQLite with managed encrypted storage. Configure trusted TLS termination and explicit proxy trust boundaries. Production also requires data retention/deletion policy, monitoring, provider data-processing review and a security review.

The configured provider uses the OpenAI-compatible Chat Completions API. `PES_ALLOWED_MODELS` defines the model allow-list and `PES_MODE_ROUTES_JSON` can route interaction modes to allow-listed models; all currently share the configured provider adapter. Prices are estimates and are omitted unless configured in `PES_MODEL_PRICES_JSON` and provider usage is returned.

## Multiple provider routing

The default provider remains configured with `PES_PROVIDER_BASE_URL` and `PES_PROVIDER_API_KEY`. Additional OpenAI-compatible endpoints can be declared using `PES_EXTRA_PROVIDERS_JSON`; each entry supplies a `base_url` and the *name* of an environment variable containing its secret, never the secret itself. Example:

```dotenv
PES_EXTRA_PROVIDERS_JSON={"secondary":{"base_url":"https://api.example.net/v1","api_key_env":"PES_SECONDARY_API_KEY"}}
PES_SECONDARY_API_KEY=replace-in-secret-manager
PES_MODEL_PROVIDER_ROUTES_JSON={"reasoning-model":"secondary","fast-model":"openai-compatible"}
PES_ALLOWED_MODELS=fast-model,reasoning-model
PES_MODE_ROUTES_JSON={"analyst":"reasoning-model","companion":"fast-model"}
```

Provider routing is server-side and model IDs remain allow-listed. Each configured endpoint is validated before use. This first multi-provider release supports independent routing; automatic cross-provider failover is deliberately not enabled because retrying a non-idempotent generation after an ambiguous network failure can incur duplicate cost or produce conflicting answers. Add explicit provider health/circuit-breaker semantics before enabling failover.
