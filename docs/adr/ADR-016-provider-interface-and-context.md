# ADR-016: Provider interface and bounded context

- Status: Accepted for P3 implementation
- Decision: Use a provider interface with complete/stream methods; route via an allow-listed registry; build context server-side with a bounded history tail.
- Rationale: UI and orchestration remain independent of provider-specific payloads and model IDs.
- Consequences: The current implementation supports multiple allow-listed model IDs and mode routes through one OpenAI-compatible provider adapter. Multiple provider credentials/failover remain future work.
