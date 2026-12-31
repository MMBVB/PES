# PES AI Gateway API v0.3

The deployment base URL must be HTTPS. Except `/health`, requests require `Authorization: Bearer <OIDC access token>`.

## Authentication

Android is a public OIDC client (`pes-android`) using Authorization Code + PKCE S256. It has no client secret. Backend configuration:

- `PES_AUTH_MODE=oidc`
- `PES_OIDC_ISSUER`
- `PES_OIDC_AUDIENCE` (the API audience, `pes-api` in local Keycloak)
- `PES_OIDC_JWKS_URL`

The backend verifies RS256 signature and `iss`, `aud`, `exp`, `iat`, and `sub`. The verified subject owns the conversation records. Static token authentication is test-only (`PES_AUTH_MODE=static_test`) and is rejected in production.

## POST `/v1/chat`

```json
{
  "conversation_id": null,
  "client_message_id": "client-generated-uuid",
  "message": "سلام PES",
  "history": [],
  "mode": "companion",
  "stream": false,
  "preferred_model": null
}
```

Response includes `conversation_id`, `message_id`, `content`, `provider`, `model`, and `usage`. Token counts can be null; `cost_usd_estimate` is null unless configured pricing and usage are available. Any returned cost is an estimate.

## POST `/v1/chat/stream`

Same request body. Server-Sent Events:
- `{"type":"start","conversation_id":"...","user_message_id":"..."}` (sent before provider streaming so Android can persist the conversation ID immediately)
- `{"type":"delta","content":"..."}`
- `{"type":"done","conversation_id":"...","message_id":"...","provider":"...","model":"...","usage_available":true,"input_tokens":123,"output_tokens":45,"cost_usd_estimate":0.0001,"cost_is_estimate":true}` (usage/cost fields are nullable when the provider does not return them)
- `{"type":"error","code":"..."}`

A provider stream is accepted as complete only after its terminal `[DONE]` marker. The gateway requests streamed usage where supported, persists returned input/output token counts, and computes an estimated cost only when model prices are configured. An incomplete stream emits an error and is not persisted as a completed assistant message.

## GET `/v1/conversations/{conversation_id}/messages`
Returns only the authenticated owner's messages, including provider/model and token usage metadata when available; cost is recalculated as an estimate using current configured prices.

## DELETE `/v1/conversations/{conversation_id}`
Deletes only the authenticated owner's conversation rows; returns 204.

## GET `/health`
Returns service status and whether a provider key is configured; never returns secret material.

## Android configuration

Gradle properties: `PES_BACKEND_BASE_URL`, `PES_OIDC_ISSUER`, `PES_OIDC_CLIENT_ID`, and `PES_OIDC_REDIRECT_URI`. Local HTTP is available only when `PES_ALLOW_HTTP_DEV=true` and the URL is localhost/10.0.2.2; release Gradle configuration rejects HTTP. AppAuth state is encrypted using AES-GCM with an AndroidKeyStore key. See `P3_OIDC_KEYCLOAK_LOCAL.md`.

OIDC backend verifier unit tests use generated RSA keys and mocked JWKS. Live Keycloak, Android build/runtime, deployed provider, and production security remain unverified.

Streaming usage collection is controlled by backend setting `PES_STREAM_USAGE_ENABLED` (default `true`). Disable it if the selected OpenAI-compatible provider rejects `stream_options.include_usage`; text streaming remains supported but token/cost fields will be unavailable.

Model routing is controlled by backend `PES_ALLOWED_MODELS` (comma-separated allow-list) and optional `PES_MODE_ROUTES_JSON` (mode-to-model map). A client-supplied `preferred_model` is used only if it is allow-listed; otherwise the configured mode/default route is used. `GET /v1/models` returns the configured allow-list.

`client_message_id` is an optional client-generated idempotency key (Android uses a UUID). Repeated sends/retries with the same key and same content in the same owner/conversation do not duplicate the user message. Completed assistant output is cached against the corresponding idempotency key so a retry after a lost response can replay the stored answer without a second provider call. Reusing the same key with different content returns HTTP 409. The streaming endpoint also takes an atomic SQLite request lease before invoking the provider, so concurrent duplicate requests across backend workers are rejected with HTTP 409 while one request is active. Failed/cancelled streams release the lease for retry; completed requests retain a completed claim and replay the cached answer. A crashed worker's lease expires after 120 seconds.


## POST /v1/memory/candidates (P4 candidate extraction)

Requires an authenticated owner token. The request contains a conversation ID and optionally source message IDs. If IDs are omitted, the gateway selects the most recent stored turns (up to 40). Source content and IDs are loaded from the authenticated owner's server-side conversation history; arbitrary client-supplied transcript text is not accepted.

The configured provider returns structured candidate proposals. The gateway validates categories, confidence, sensitivity, deduplicates content, and rejects candidates whose source IDs do not belong to the selected conversation. Sensitive candidates are discarded. The response is always marked requires_user_approval=true and stored=false: this endpoint never persists or confirms personal memories. Candidate extraction sends selected conversation text to the configured AI provider, so the client must invoke it only after the user has enabled/initiated the feature and disclosed that data flow.