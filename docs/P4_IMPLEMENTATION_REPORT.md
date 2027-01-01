# P4 Implementation Report — Memory v1

**Authority:** PES Master Blueprint 1.0, P4 — Memory v1, with ADR-021 and ADR-022 constraints.
**Snapshot:** 2027-01-01
**Status:** Core implementation and additional key-loss/schema-preservation hardening are present; P4 remains **not accepted** until the latest connected Android emulator run and final evidence review pass.
**Scope boundary:** P4 only. P5 Life OS, local model runtime, agent execution and later phases are not included.

## 1. Authoritative P4 scope

P4 delivers structured memory data/lifecycle, candidate extraction from conversation context, explicit user approval, relevant bounded retrieval, user review/editing, individual deletion/safe export, and lifecycle/ownership/privacy/migration tests.

P4 is not automatic training, silent learning, a local LLM runtime, or a Life OS implementation.

## 2. Current implementation

### Domain and lifecycle
- core/memory contains structured memory categories, statuses (CANDIDATE, CONFIRMED, EXPIRED, DISPUTED), confidence, sensitivity, usage scope, retention, provenance IDs and timestamps.
- Candidate approval is explicit. Candidates and disputed/expired records are excluded from retrieval.
- Confirmed records can be edited while preserving provenance, marked disputed, explicitly resolved, or deleted.
- Duplicate candidate content is normalized and rejected.

### Candidate extraction
- POST /v1/memory/candidates is authenticated and owner-scoped.
- The Android UI starts extraction only after a user action and discloses that up to 40 recent messages are sent to the configured backend and AI provider. The app sends the stored conversation ID; when no explicit source IDs are supplied, the backend selects a bounded recent slice from that owner's persisted history.
- Transcript text is treated as untrusted data. Model output is schema-validated, limited, source-linked, deduplicated and filtered for sensitive/credential-like content.
- The endpoint returns requires_user_approval=true and stored=false; the backend never persists or confirms a proposal.
- Android accepts only non-sensitive, source-linked candidates and stores them locally as pending proposals.

### Local storage and retrieval
- EncryptedMemoryStore uses AES-GCM with an AndroidKeyStore-backed non-exportable key and app-private AtomicFile storage. There is no plaintext fallback.
- Account-specific namespace/key aliases partition local memory across OIDC accounts. This is a local storage partition, not an authorization mechanism.
- Search is bounded by result count and character budget; only confirmed memories in eligible usage scopes are returned.
- Sending relevant confirmed memory to the chat backend is opt-in and disabled by default. The whole archive is never attached to a request.

### User interface
- MemoryScreen exposes pending, confirmed, disputed and expired groups.
- User actions include approve, reject, edit, dispute, resolve, delete with confirmation, and explicit JSON export/share.
- Export includes only confirmed non-sensitive items, omits internal/source message identifiers, applies retention expiry at export time, and warns that the selected destination app controls its own handling of shared plaintext JSON.
- Memory context has a visible opt-in switch and explanatory text.

## 3. Evidence currently present in source

- Backend parser tests cover safe candidate extraction, sensitive/forged-source rejection, deduplication, malformed output and prompt-injection-resistant transcript framing.
- Backend API tests cover owner-scoped source selection, approval gating (stored=false), forged source rejection, duplicate source rejection and authentication.
- Android instrumentation test source covers memory screen extraction/approval/edit/delete and opt-in switch.
- Android instrumentation test source covers approval gating (candidate is not retrievable before approval), encrypted-at-rest content, persistence across store instances, edit/delete, export filtering, deduplication, retention, dispute lifecycle, provenance, unknown-schema byte preservation, missing-KeyStore-key fail-closed behavior without key recreation or ciphertext modification, and ciphertext tamper rejection.
- Source tests are not evidence of runtime execution until the emulator job passes.

## 4. Latest connected-emulator evidence — run 53151513284

The latest corrective run on branch `fix/p4-emulator-regressions` (tested source commit `d61b299e`) completed with:
- Backend tests and static checks: PASS.
- Android compile, unit tests and release packaging: PASS.
- Live Keycloak discovery and JWKS smoke test: PASS.
- Core memory connected instrumentation: 15/15 PASS.
- App connected instrumentation: 9/12 PASS, 3 FAIL.

The three failing app tests are:
1. `MemoryScreenTest.extractionApprovalEditAndDeletionAreUserControlled`: timed out waiting for the edited content `Build useful software` to appear in confirmed local memory after the save action.
2. `PESNavigationTest.chatShowsLocalOnlyMessagesWithoutAssistantReply`: the sent text `سلام PES` was not found as a displayed node immediately after tapping send.
3. `LiveKeycloakLoginTest.userCanSignInThroughKeycloakBrowserAndReturnToApp`: the test did not observe the authenticated app UI after browser submission.

Artifact `18407172366` contains the instrumentation XML, HTML reports and logcat. The source changes for Chat auto-scroll, Memory IME-aware layout and OIDC debug diagnostics/custom-scheme registration checks are present, but this run proves they do not yet pass the complete app instrumentation gate. No test has been weakened and P4 remains unaccepted.

## 5. Remaining acceptance work

| Requirement | Current state | Evidence still required |
|---|---|---|
| Domain lifecycle | Implemented | Connected Android test execution and transition edge cases |
| Candidate extraction | Implemented | CI integration run with deterministic provider; real provider quality remains separate and must not cost money |
| Explicit approval | Implemented | Passing UI test proving candidate unavailable to retrieval before approval |
| Encrypted persistence | Implemented; missing-key path hardened | Passing emulator execution, process restart and AndroidKeyStore hardware/device invalidation behavior |
| Relevant retrieval | Implemented | Ranking, scope, character budget, account switch and opt-in context tests |
| Edit/correct | Implemented | Verify provenance and last-confirmed semantics under UI tests |
| Delete | Implemented | Verify all primary/derived data is invalidated; no persistent secondary index currently exists |
| Export | Implemented | Validate export schema, explicit sharing and no implicit file/network write |
| Privacy | Partial | Expand sensitive-data tests; review logs, Android backup behavior and data retention |
| Schema evolution | Policy defined for v1 baseline | v1 is the first persisted schema; no older on-device schema exists to migrate. Unknown/future versions fail closed and remain byte-for-byte unchanged. A future schema change must add an explicit version-to-version migration, validate into a separate AtomicFile transaction, preserve the original until commit, and test rollback/failure before rollout. |
| UX/accessibility | Partial | Verify RTL, TalkBack labels and busy-state interaction; storage errors no longer masquerade as an empty store |
| Account isolation | Implemented in source | Passing multi-account namespace/store tests and stale-context clearing on logout/account switch |

## 6. Known limitations and design boundaries

- No automatic background extraction or silent upload is implemented.
- Extraction requires a configured backend/provider. With no provider configured, the app must show an honest failure; local inference is a later LI phase.
- The CI deterministic provider is protocol test infrastructure, not evidence of real AI extraction quality.
- Schema v1 is the initial persisted format; there is no legacy v0 format in this repository. Unknown/future versions fail closed and are preserved byte-for-byte. No destructive auto-reset or speculative migration is allowed. A future version must ship a tested, atomic, rollback-safe migration before writing the new schema.
- No cloud memory sync, embeddings, semantic vector search or local model is added.
- Memory context is user opt-in. The opt-in state resets with account namespace changes; tests must verify no previous account context leaks.
- Android backup/restore behavior for encrypted memory files and Keystore key invalidation needs explicit review.
- No production provider, production backend deployment, or VPN-free Iranian network test is claimed.

## 7. P4 exit gate

P4 can be accepted only after all backend and Android unit tests pass on the same latest commit; both connected Android instrumentation tasks pass; approval/retrieval, persistence, encryption, deletion, account isolation and opt-in context tests pass; schema-evolution policy and preservation tests are implemented; security review confirms backup/key-loss behavior/log redaction/deletion; and all status documents contain identical commit-specific evidence.

## 8. P5 scope recovered from Master Blueprint

P5 is Life OS & Tasks: life areas, goals, tasks, events, habits and check-ins, with full CRUD and dashboard integration. It starts only after P4 passes its exit gate. Adaptive planning, Focus Session, UsageStats/Accessibility and other P6 work are explicitly out of P5 scope.