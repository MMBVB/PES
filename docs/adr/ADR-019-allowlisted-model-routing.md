# ADR-019: Allow-listed model routing

- Status: Accepted for P3 source implementation
- Decision: Operators configure `PES_ALLOWED_MODELS` and optional `PES_MODE_ROUTES_JSON`. Explicit user model preferences are honored only when allow-listed; otherwise the mode route or default model is selected.
- Consequences: Multiple model IDs can be routed through the current OpenAI-compatible adapter. Multi-provider failover requires a later provider registry and separate credentials.
