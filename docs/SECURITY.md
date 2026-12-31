# PES Security and Privacy — P3

## Secrets and transport
- Provider API keys are read only by the backend from `PES_PROVIDER_API_KEY`.
- Android `HttpChatBackendClient` accepts only an injected OIDC session-token provider, disables redirects, and refuses non-HTTPS URLs except explicit debug-only localhost development.
- Android source, resources, Gradle config and APK must never contain provider keys, OIDC client secrets, or shared backend bearer tokens. The Android OIDC client is public and has no client secret.
- Provider base URL must use HTTPS. Production deployment must terminate TLS and reject plaintext traffic.
- Backend verifies OIDC access-token signatures with the configured RS256 JWKS key and validates issuer, audience, expiry, issued-at and subject. The verified subject is the owner identifier. `static_test` token allow-list is restricted to test/development and rejected in production.

## Request and model safety
- Pydantic schemas reject unknown fields and bound content sizes.
- A bounded context tail is sent; system instructions remain first and user/history content is JSON-quoted as untrusted. A small heuristic flags common injection phrases; it is not a complete prompt-injection defense.
- Model selection is allow-listed to the configured default. Unknown requested model names are not passed to the provider.
- Model output is treated as display text; no generated output is executed or dispatched as a tool call.
- Provider exceptions are mapped to stable codes; raw exception bodies and authorization headers are not returned or logged.

## Abuse controls
- Auth is required for chat and conversation endpoints.
- A per-user sliding-window rate limiter is present for a single process. Before production scaling, replace it with a shared Redis-backed limiter and add account-level quotas, abuse monitoring and billing controls.
- Request body limits are enforced at schema and message level; production reverse proxy must also enforce byte-size and connection limits.

## Data
- Backend conversation content is stored in SQLite and is owner-scoped. Delete endpoint removes all rows for that owner and conversation.
- The current backend has no automated retention expiry, export flow, or encryption-at-rest guarantee. Do not deploy with real sensitive user data until managed encrypted storage, backup policy, retention/deletion policy and access auditing are approved.
- Logs exclude message content and credentials.

## Deployment gate
Production is blocked until unique user credentials, TLS, managed encrypted database, distributed rate limiting, retention policy, provider data-processing review, monitoring and security review are complete.


## P3.4 Android transport boundary

- Production gateway URLs must be HTTPS. Android rejects other schemes and disables HTTP redirects to prevent Authorization header forwarding.
- Requests use a short-lived access-token provider abstraction; the app contains no provider API key and no hardcoded bearer token. No token source is configured in this snapshot, so authenticated calls fail closed.
- The backend rejects access tokens larger than 16 KiB and JWKS documents larger than 1 MiB before parsing. - The current source includes a provider-neutral RS256 OIDC/JWKS verifier and Android AppAuth Authorization Code + PKCE flow with encrypted local AuthState. This is source-level implementation only: live Keycloak, browser redirect, refresh, logout, and Android Gradle/device verification remain outstanding. Token revocation and immediate remote logout semantics are not guaranteed; access tokens remain valid until expiry unless the issuer/provider applies a revocation mechanism.
- No token, prompt, or response content is written to app logs by this transport.

## Idempotency and request ownership
- Both synchronous and streaming chat endpoints share a SQLite atomic request claim keyed by authenticated owner, conversation ID and client message ID. Completed assistant results are replayed; in-flight duplicates are rejected.
- Claims have a 120-second lease and a random fencing token. Renew, release and completion require the exact token; a stale worker cannot act after lease replacement. Streaming assistant persistence and claim completion are atomic in SQLite. Streaming claims renew on each upstream event. This remains a single-database coordination mechanism and must be validated against the chosen production database/deployment topology.


### Upstream provider endpoint validation

Provider URLs are operator-controlled backend configuration. Before a provider adapter is created, the URL must use HTTPS and contain a valid host. Localhost targets, embedded user credentials, query strings, fragments, control characters and malformed ports are rejected. API credentials are added only in the backend Authorization header and must be supplied through environment variables or a secret manager.
