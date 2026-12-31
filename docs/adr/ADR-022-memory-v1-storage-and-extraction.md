# ADR-022: P4 Memory v1 storage, extraction, and lifecycle

- **Status:** Proposed for P4 implementation; supersedes nothing in ADR-021.
- **Date:** 2027-01-01
- **Scope:** P4 Memory v1 only.

## Context

The Master Blueprint defines P4 as Memory v1: structured memory, candidate extraction, user approval, relevant retrieval, edit/delete/export, and lifecycle tests. ADR-021 establishes the long-term provider-neutral memory direction and requires local encryption, provenance, user control, and no silent cloud synchronization.

The current app has no durable memory module. Profile/settings DataStore is not an appropriate store for conversation-derived or sensitive memory. Backend conversation SQLite is a development single-instance conversation archive, not a production personal-memory store.

## Decisions for P4

1. **User-controlled extraction:** candidate extraction is initiated by an explicit user action on a selected conversation. No background extraction and no automatic upload of conversation text.
2. **Candidate vs confirmed:** model output is untrusted. Candidates remain pending and are excluded from retrieval until the user approves them. Rejection discards the candidate.
3. **Local-first confirmed memory:** confirmed memory is stored on the Android device, user-scoped, encrypted at rest with AES-GCM and AndroidKeyStore-protected keys. No cloud memory sync is introduced.
4. **Provenance:** each item stores source conversation/message IDs, source timestamps, extraction timestamp, category, confidence, sensitivity classification, scope, status, and retention metadata.
5. **Sensitive-data default deny:** credentials, tokens, passwords, precise location, health, financial secrets, and other highly sensitive content are rejected from automatic candidate storage by default. A future explicit consent design requires a separate ADR; P4 does not silently opt users in.
6. **Bounded retrieval:** local search returns a small ranked set with an explicit character budget. It does not automatically attach the whole memory store to requests in the first P4 delivery.
7. **Edit and conflict handling:** edits preserve provenance and timestamps. Conflicting memories coexist as disputed candidates until the user resolves them; no silent overwrite.
8. **Deletion:** deleting a memory removes its encrypted primary record and all derived in-memory search state. If a separate persistent index is later added, it must be covered by the same deletion transaction/contract.
9. **Export:** JSON export is explicit and user initiated. Export data is treated as sensitive; no automatic cloud upload or shared storage write.
10. **Provider-neutral contract:** the Android memory domain API is independent of the extraction provider. Cloud extraction is an adapter; a future local inference adapter can use the same candidate schema without changing the domain contract.

## Consequences

- P4 remains useful with the existing cloud gateway when configured, while confirmed memory stays local.
- Extraction cannot work when the backend/provider is unavailable; the user must receive an honest error and can still manually create/edit memories.
- A deterministic CI provider may test protocol behavior only; it is not evidence of real AI extraction quality.
- The implementation must add tests for sensitive-data rejection, approval gating, provenance, deletion and encrypted persistence.
- Full offline model execution, automatic background extraction, cloud sync, semantic embeddings, and Life OS remain out of scope.
