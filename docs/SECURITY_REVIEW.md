# PES Security Review

**Review date:** 2027-01-01
**Scope:** Current repository source for Android OIDC/session handling, backend auth/storage/provider boundary, CI APK checks and P4 Memory v1.
**Review type:** Source/configuration review only; not an independent penetration test, production audit or device certification.
**Overall status:** No confirmed credential leak found in the reviewed source. Production deployment remains **blocked** by the open findings below.

## 1. Controls observed in source

### Android identity and transport
- Android uses AppAuth Authorization Code Flow with PKCE S256 as a public client; no client secret is present in the Android configuration.
- OIDC discovery/token calls use a connection builder that requires HTTPS, except explicit localhost/10.0.2.2 development HTTP opt-in.
- Backend chat requests receive an access token through an injected session-token provider; the app does not embed a provider API key or shared backend bearer token.
- AuthState and pending authorization state are persisted through the encrypted auth-state store using AndroidKeyStore-backed AES-GCM.
- A session-generation guard and refresh mutex reduce refresh/logout races. Logout clears local session state immediately; remote end-session completion is best-effort and must not be interpreted as guaranteed token revocation.
- The OIDC subject/issuer decoded from the ID token is used only to derive a local memory namespace. It is not used as an authentication or backend authorization decision.

### Android data protection
- Android manifest sets allowBackup=false and fullBackupContent=false. The extraction rules exclude the app root from both cloud backup and device transfer.
- Memory documents are stored in app-private files and encrypted with AES-GCM using an AndroidKeyStore-backed key. No plaintext fallback exists.
- Memory records reject SENSITIVE items by default. Candidates are not retrievable until the user explicitly approves them.
- Export is user initiated and includes only confirmed, non-sensitive memories; source/internal identifiers are omitted. The Sharesheet passes plaintext JSON to the selected target app, which PES cannot secure.

### Backend identity, data and provider boundary
- OIDC verifier validates signature/JWKS, issuer, audience, expiry, issued-at and subject; the verified subject is used for owner scoping.
- Static test authentication is forbidden in production configuration.
- Provider endpoint validation requires HTTPS and rejects localhost, embedded credentials, query strings, fragments and malformed URLs before credentials are attached.
- Outside isolated test mode, chat and memory extraction fail closed unless the selected model is explicitly listed in PES_FREE_MODELS (which must be a subset of PES_ALLOWED_MODELS). A configured API key alone does not authorize an upstream request; the checked-in allow-list is empty.
- Provider keys are read by the backend from environment configuration and are not intended for Android or repository storage.
- Request schemas are bounded; provider errors are mapped to stable codes; message content and authorization headers are not intended to be logged.
- Conversation deletion removes both message rows and request-claim rows for the authenticated owner/conversation.

### CI evidence
- The workflow builds Debug and Release variants, scans APK DEX/resources/assets for common credential patterns and uploads artifacts.
- This scan is a defense-in-depth heuristic, not proof that every possible secret format is absent.
- The latest source changes have not yet completed a full CI run at the time of this review; do not mark the latest APK scan or emulator instrumentation passed until the run concludes.

## 2. Findings and required remediation

| Severity | Finding | Impact | Required action / gate |
|---|---|---|---|
| High | Backend conversation SQLite is plaintext and single-instance; the in-process rate limiter is not shared across instances. | Sensitive conversation content could be exposed through host/database compromise; limits can be bypassed across replicas. | Do not deploy with real sensitive user data. Select encrypted managed storage, backup/retention/access controls and distributed rate limiting before production. |
| High | No production backend/Keycloak deployment, TLS termination, secret manager or operational monitoring has been reviewed. | Production identity, key rotation, availability and incident response remain unproven. | Complete deployment threat model, TLS, secret manager, rotation, monitoring, restore drill and independent review before production. |
| High | No real provider is configured or tested. | Provider privacy/retention, regional processing, quota and no-paid-fallback behavior are not verified end-to-end. | Review provider terms/data processing and Iran access; test only with an explicitly no-cost endpoint and no billing activation. |
| Medium (future change) | P4 schema v1 has no legacy predecessor; future schema migrations are not yet applicable. Unknown versions fail closed and are preserved byte-for-byte. | A future format change could make existing memory unreadable if shipped without a migration. | Before any schema bump, implement an explicit versioned migration with atomic commit/rollback and failure tests. Never silently reset or overwrite memory. |
| Medium | AndroidKeyStore missing-key behavior is now instrumented, but hardware-backed invalidation/reinstall/restore behavior and a user recovery UX are not fully exercised. | Encrypted memory may become unreadable after device security changes or reinstall/restore. | Existing-file reads now require the original key and never silently create a replacement; instrumentation asserts the ciphertext is preserved. Validate hardware-backed invalidation and document recovery UX on supported physical devices. Backup is intentionally disabled. |
| Medium | Cloud memory extraction sends up to 40 recent messages to the configured backend/provider after a user action. | Users must understand that conversation content leaves the device for extraction. | UI disclosure now states the 40-message bound and backend/provider transfer before the extraction action; verify in RTL UI tests and review retention/logging. |
| Medium | JSON export is shared as plaintext through Android Sharesheet. | Destination apps may retain or sync the exported memory. | Keep export explicit, explain destination-app handling, and never write/upload automatically. |
| Medium | CI secret scanning matches common patterns only. | Unusual or encoded credentials may evade the heuristic. | Keep provider credentials out of build inputs; add repository secret scanning and manual artifact inspection before release. |
| Low | Local memory namespace uses unverified ID-token claims for partitioning. | A malformed token could create a wrong local partition, but does not grant backend access. | Keep this key strictly non-authoritative; backend authorization must continue to rely only on verified access tokens. Add account-switch tests. |

## 3. P4 privacy behavior

- Extraction is user-triggered, not background or silent.
- The backend selects the most recent bounded conversation slice when the request contains no explicit source IDs. The UI now discloses that up to 40 recent messages are sent to the backend and configured AI provider.
- Candidate output is untrusted and source-linked. Sensitive candidates are rejected and approval is mandatory.
- Confirmed memory remains local and encrypted. Only a bounded relevant subset may be sent with chat when the user explicitly enables the opt-in switch; default is off.
- Delete removes the selected memory from the encrypted primary document. No persistent secondary index exists today. Any future index/cache/embedding must join the deletion contract.

## 4. Production release blockers

1. Encrypted managed conversation storage, backup/restore and retention/deletion policy.
2. Distributed rate limiting, quotas, abuse monitoring and audit events without private content.
3. Production OIDC issuer/JWKS rotation and end-to-end login/refresh/logout testing.
4. Provider data-processing review and verified no-cost/no-paid-fallback behavior.
5. Ordinary Iran mobile/fixed-network reachability testing without VPN or proxy.
6. Physical-device testing, accessibility review, key invalidation and recovery testing.
7. Independent security assessment and incident-response/restore drill.

## 5. Conclusion

PES has useful source-level controls: PKCE public-client auth, backend JWT validation, owner-scoped data, HTTPS provider validation, encrypted local memory, backup exclusion, explicit memory approval and bounded opt-in context. These controls do not make the current project production-ready. P3/P4 phase acceptance still depends on current CI/emulator evidence; production remains blocked by plaintext single-instance backend storage, deployment hardening and unverified provider/regional behavior.