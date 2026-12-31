# P4 Implementation Report — Memory v1

**Authority:** PES Master Blueprint 1.0, section 14 (P4 — Memory v1), with sections 6–7 and ADR-021 as architecture constraints.  
**Status:** Scope confirmed; implementation not yet accepted.  
**Scope boundary:** P4 only. Do not implement P5 Life OS, local model runtime, agent execution, or later phases here.

## 1. Authoritative P4 scope

P4 delivers:

1. Structured memory data model and lifecycle.
2. Candidate extraction from conversation context.
3. Explicit user approval before a candidate becomes confirmed memory.
4. Relevant, bounded memory search/retrieval.
5. User-facing memory review and correction/editing.
6. Individual deletion and safe export.
7. Lifecycle, ownership, privacy and migration tests.

The Master Blueprint requires a memory item to carry at least an ID, type, content, status (candidate/confirmed/expired/disputed), creation and last-confirmed times, source, confidence, sensitivity, usage scope and retention policy.

## 2. Architecture constraints

- A model-generated candidate is a proposal, never a confirmed fact.
- No silent automatic learning or cloud transfer of conversation text. Extraction must be explicit and consent-aware.
- Sensitive memory is excluded by default; credentials and authentication secrets are never candidates.
- The memory store must be user-scoped, encrypted at rest using Android Keystore-protected key material, and separate from non-sensitive profile/settings DataStore.
- Every confirmed memory retains source conversation/message identifiers and provenance.
- Retrieval is relevant and bounded; do not inject the full archive into every chat request.
- Conflicts remain visible with provenance/timestamps; do not silently overwrite.
- Deletion must invalidate primary records and any derived indexes/caches.
- Export is explicit, user initiated, and must not write an unencrypted export without a clear user action and destination.
- Cloud and future local inference must consume the same provider-neutral memory contract.
- ADR-021's local inference runtime and automatic online/offline model routing remain deferred; P4 does not ship a local LLM.

## 3. Proposed P4 acceptance matrix

| Requirement | Evidence required |
|---|---|
| Domain model | Unit tests for valid/invalid lifecycle transitions and sensitivity policy |
| Candidate extraction | Tests against provider abstraction; no claim of real extraction when only deterministic test provider is used |
| User approval | UI/integration test proving candidate is not retrievable before approval |
| Encrypted persistence | Android instrumentation test proving data is not plaintext at rest and survives process restart |
| Relevant retrieval | Ranking/filter/budget tests; ownership isolation |
| Edit/correct | Tests proving source provenance remains linked and update timestamps change |
| Delete | Tests proving item and derived search data are removed |
| Export | Round-trip schema test, user-initiated flow, no implicit file/network export |
| Privacy | Sensitive/credential candidate rejection tests and no content logging |
| Migration | Versioned schema migration tests with rollback/failure behavior |
| UX | RTL, empty/loading/error, accessibility and confirmation states |

## 4. Initial implementation slice (2027-01-01)

- Added authenticated `POST /v1/memory/candidates` to the backend. It accepts a bounded, source-ID-labelled transcript and asks the configured provider for structured candidate proposals.
- The endpoint does not persist or confirm memories. It returns `requires_user_approval=true` and `stored=false`.
- Provenance is resolved from the authenticated owner's stored conversation history on the backend. The client can select message IDs but cannot submit arbitrary transcript content or forge source records; unknown/foreign source IDs are rejected.
- Added strict Pydantic input validation, source-ID validation, duplicate source rejection, a bounded prompt, strict output schema validation, deduplication, and default-deny filtering for sensitive/credential-like candidates.
- Added parser unit tests and API tests for approval gating, authentication and duplicate source IDs.
- Commit: `056375a4685fbea25af1c486371378241edf523b`.
- Verification: **not yet run in CI**. The first workflow for this commit is pending. This slice is not a complete P4 implementation.

## 5. Remaining implementation status

No P4 feature is considered complete merely because a data model or UI exists. Confirmed-memory persistence, Android Keystore encryption, candidate review/approval UI, edit/delete/export, bounded retrieval integration, migrations, and device tests are still outstanding. Each must have code, integration, tests and evidence.

## 5. Deferred work

- P5 Life OS and task/event/habit CRUD.
- P6 adaptive planning and discipline.
- P7 learning and research pipelines.
- P8 agents and integrations.
- P9 analytics and Prime Evolution.
- P10 release hardening.
- LI-1/LI-2 on-device inference runtime and automatic online/offline inference routing.
