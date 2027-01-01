# Current verified status — 2027-01-01 (supersedes older snapshot statements below)

## Latest execution update — P4 corrections and P5 task UI

- P4 correction branch: `fix/p4-emulator-regressions`, latest tested commit `d61b299e`, CI run [53151513284](https://github.com/MMBVB/PES/actions/runs/53151513284).
- That run passed Backend tests/static checks, Android compile + unit tests + release packaging, and live Keycloak discovery/JWKS smoke test. Android emulator instrumentation failed; artifact `18407172366` reports 12 app tests with 3 failures and 15/15 core-memory tests passing.
- Exact app failures: `MemoryScreenTest.extractionApprovalEditAndDeletionAreUserControlled` timed out waiting for the edited content to persist; `PESNavigationTest.chatShowsLocalOnlyMessagesWithoutAssistantReply` could not find the sent text as a displayed node; `LiveKeycloakLoginTest.userCanSignInThroughKeycloakBrowserAndReturnToApp` did not observe the authenticated app UI return. P4 remains unaccepted.
- P5 remains on feature branches and has progressed beyond the earlier snapshot that said it had not started. The P5 integration branch already contains task create/complete/delete UI and the backend/domain/API for six life-record kinds.
- A separate branch `feature/p5-task-edit-safety` adds task title/notes editing and explicit destructive-delete confirmation. Compose instrumentation coverage was expanded for create → edit → complete → cancel deletion → confirm deletion. Latest source commit before report update: `d624d316`; report update commit follows.
- P5 CI run [53152805007](https://github.com/MMBVB/PES/actions/runs/53152805007) has passed Backend tests/static checks and live Keycloak discovery/JWKS; Android unit tests passed while Android lint and APK packaging were still running at this snapshot. No full P5 UI acceptance is claimed.
- P5 still lacks Compose CRUD screens for areas, goals, events, habits and check-ins, Shamsi/Tehran date UX, richer dashboards/streaks, offline sync/conflict resolution, accessibility and physical-device validation.
- P4 emulator fixes have not passed the end-to-end gate; P5 remains isolated and must not be merged into `main` until P4 exit criteria pass.


**Repository HEAD:** 44f57832d97e7a146381734213ab992691147b46. **Latest application-source commit:** 1a115dcc924214a639d1bf79deab4ffa3613db39. Later commits in this snapshot update reports only.

## Latest CI evidence

- Corrective run 53099575453 on application source cb27e2f: Backend tests/static checks, production Compose validation/backend image build, live Keycloak discovery/JWKS, Gradle Wrapper/toolchain verification, Android unit tests, Android lint, Debug APK, Release APK, APK secret-pattern scan and artifact upload all passed.
- Its dependent emulator job successfully started Keycloak, created an ephemeral test user and started the backend with real OIDC verification plus deterministic CI-only AI. Browser login, refresh, streaming and logout instrumentation is still in progress; no pass is claimed yet.
- The earlier emulator failure was caused by Gradle evaluating a Release-only HTTPS guard while configuring a Debug instrumentation task. The emulator had booted. The guard was corrected in cb27e2f, and both APK variants then built successfully.
- A separate older run (53062812676) failed before instrumentation because Android Emulator 37.3.10 was launched with `-accel off` on a runner without accessible KVM; it rejected software CPU emulation and `adb` never saw the device. Workflow commit 7c0d7554 now enables KVM via udev where available, exports `ANDROID_I_WANT_MY_TCG=yes` through `GITHUB_ENV` only as fallback, uses clean no-snapshot/wipe-data startup, and allows a 900-second boot window. This fix is pending CI verification.
- P4 source changes after cb27e2f include explicit disclosure before cloud memory extraction, a warning for plaintext Sharesheet export, cancellation propagation, retention enforcement at export time, and an export-expiration instrumentation test. The latest CI run for these changes is still queued/in progress.
- The latest application-source CI run 53100255268 (commit 1a115dcc, including the zero-cost backend gate) is queued. Do not treat queued/in-progress jobs as passes.
- The emulator-workflow correction is in commit 7c0d7554; its run is pending. The prior 53099575453 emulator step remains in progress on the pre-KVM workflow and cannot verify this new fix.

## P3 acceptance boundary

- Backend suite, production Compose validation, backend image build, live Keycloak discovery/JWKS, Android unit tests/lint and Debug/Release packaging have passed on cb27e2f.
- Emulator live Keycloak + backend test remains in progress. The test is designed to exercise browser Authorization Code + PKCE, SSE chat, token refresh after expiry and local logout. The CI AI provider is deterministic, not a real provider.
- P3 is not accepted until the latest source CI and emulator job pass. No external AI provider, production backend/IdP, production signing, physical-device UX, or ordinary Iranian mobile/fixed-network access has been tested.

## P4 acceptance boundary

- Memory v1 source exists: structured lifecycle, authenticated candidate extraction, explicit approval, AES-GCM/AndroidKeyStore local storage, bounded confirmed-memory retrieval, edit/delete/dispute/retention/export, account-specific local namespaces and opt-in memory context (off by default).
- Extraction UI discloses that up to 40 recent messages are sent to the configured backend/provider; export warns that the selected destination app controls its own handling. Cancellation is propagated rather than swallowed.
- Export now applies retention expiry before serializing confirmed memories; an instrumentation test covers exclusion of expired records.
- Backend and Android test source exists. Latest connected Android instrumentation has not yet passed on the current source commit.
- Migration/rollback is not implemented; unknown schema versions fail closed. Backup/restore, key invalidation, full account-switch/logout tests, TalkBack/RTL acceptance and complete deletion review remain outstanding.
- P4 is not accepted. See docs/P4_IMPLEMENTATION_REPORT.md.

## Zero-cost provider gate and evaluation

- Outside isolated test mode, backend chat and memory extraction fail closed unless the selected model is explicitly listed in PES_FREE_MODELS and the selected provider matches the configured model-provider route. The checked-in allow-list is empty; a provider key alone cannot authorize an upstream request.
- Provider research is in docs/AI_PROVIDER_COMPARISON.md. No provider account, API key, payment method, paid tier, wallet top-up or inference request has been activated.
- Benchmark protocol and honest unmeasured status are in docs/AI_PROVIDER_BENCHMARK_REPORT.md. No quality, latency or Iran-connectivity scores have been invented.
- OpenRouter :free and Groq Free remain no-payment evaluation candidates only; Iran VPN-free reachability is unverified. GapGPT offers an initial test credit but charges ongoing API use; Hooshi is pay-per-use. Gemini API region eligibility excludes Iran; Hugging Face Free accounts currently have no inference-provider credits. Local inference remains the long-term zero-cost direction but is not yet implemented or benchmarked.

## P5

- Master Blueprint 1.0 defines P5 as Life OS & Tasks: life areas, goals, tasks, events, habits and check-ins, full CRUD and dashboard integration.
- P5 has not started and must not start until P4 passes its exit gate.

---
# PES Project State

**Latest CI finding (2027-01-01):** Run `53057315320` confirmed the pinned FastAPI/Starlette set still needs the AnyIO compatibility pin; the Android unit-test task also found a manifest-merger conflict between the main and debug `usesCleartextTraffic` values. AnyIO is now pinned to 4.9.0, and the debug manifest now uses the same explicit Gradle placeholder. Both fixes require a new successful CI run. Details: `docs/P3_STABILIZATION_REPORT.md`.

**Latest execution update:** 2027-01-01. P3 stabilization audit is recorded in `docs/P3_STABILIZATION_REPORT.md`. The previous backend CI root cause was dependency incompatibility during test collection; compatible exact pins are now in `backend/requirements.txt`, but the corrective CI run is pending. P4 scope is confirmed from PES Master Blueprint 1.0: Memory v1. The first P4 backend candidate-extraction API is committed but not yet CI-verified; no confirmed-memory persistence or Android approval UI is complete yet. See `docs/P4_IMPLEMENTATION_REPORT.md` and ADR-022.

**Snapshot:** 2026-12-31  
**Scope:** P1 + P2 source implementation present; P3 backend, Android/OIDC and SSE integration source present; production acceptance not met  
**Build verification:** Source-level and isolated JVM checks completed; full Android build remains blocked in the authoring environment (Android SDK unavailable; Gradle distribution cannot be downloaded because DNS/network access is unavailable).

## Consolidated current acceptance (supersedes older historical snapshots below)

- P1/P2 source implementation is present. P3 source implementation includes Android OIDC + SSE wiring, backend OIDC/JWKS validation, multi-provider routing, and the P3.20 hardening described later in this file.
- Current backend result: **55 passed, 7 subtests passed** with warnings treated as errors (`PYTHONPATH=backend python -m pytest -q -W error backend/tests`).
- Android Gradle build, Android/JUnit and instrumentation tasks, APK generation, emulator/device testing, live Keycloak, live provider, production deployment, and VPN-free Iran network verification remain unverified/blocked. The repository's bootstrap scripts are not the standard Gradle Wrapper because `gradle-wrapper.jar` is absent.
- Do not use earlier P3.4/P3.5 test counts or pre-integration descriptions as the current status. The consolidated evidence and acceptance boundary are in `docs/TEST_REPORT.md`.
- ADR-021 and the local-intelligence roadmap are approved architecture only; local inference and automatic memory are not implemented in P1–P3.

## Final source audit additions — 2026-12-31

- Added the previously referenced but missing `infra/.env.keycloak.example` and `backend/.env.example` templates. Both contain placeholders/defaults only; no real provider or admin secret is included.
- Fixed backend local setup instructions so `.env` is explicitly exported into the shell before Uvicorn starts.
- Removed the empty generated root `data/pes.sqlite3` and ignored `/data/` as runtime state.
- Re-ran backend tests after these changes: 55 passed, 7 subtests passed. Python compileall, Gradle TOML, realm JSON and Keycloak Compose YAML parsing passed.

## P1 status

| Deliverable | Status | Evidence / note |
|---|---|---|
| Project bootstrap and modules | Complete (source) | Gradle Kotlin DSL, Version Catalog, app + feature/core modules |
| Architecture foundation | Complete (source) | Application, Activity, UDF, ViewModel, StateFlow, manual composition root |
| Design System | Complete (source) | Dark theme, tokens, typography, reusable PES components |
| Persian RTL foundation | Complete (source) | RTL composition, Persian font assets and license notice |
| Home and Settings base | Complete (source) | Home and persisted Persian digit setting |
| Android Gradle Sync / assembleDebug | Blocked | Not executed successfully in this environment; source dependency/import issues found by inspection were corrected |
| P1 Unit / Compose UI test execution | Blocked | Tests exist; Android Gradle test tasks unavailable |

## P2 status

| Deliverable | Status | Evidence / note |
|---|---|---|
| Main navigation: Home, Chat, Life, Progress | Complete (source) | Navigation Compose destinations and bottom navigation |
| Profile destination and local editing | Complete (source) | Profile UI, ViewModel, DataStore repository |
| Settings experience | Complete (source) | Real digit setting; language/theme are fixed and explained; no inactive controls presented |
| Local Chat interface | Complete (source) | In-memory user messages, empty state, clear action, explicit no-AI notice; no fake replies |
| Home Dashboard | Complete (source) | Tehran clock, Jalali date, quick navigation, sample-labelled focus card, no fabricated progress |
| Life / Progress | Complete (source) | Honest informational states; no fake tracking or metrics |
| Persian calendar conversion | Complete (source; standalone verified) | Jalaali algorithm and date-only API; 73,414 round trips verified by standalone Kotlin/JVM check |
| Android UI and integration tests | Partially Complete | Tests added/expanded, but not executed due environment limitation |
| Android Build / APK | Blocked | Android SDK and Gradle distribution unavailable |

## Verification corrections made during final audit
- Added the missing `androidx.compose.foundation.layout.padding` import used by the app NavHost.
- Added the app module direct Material Icons Core dependency because the app NavHost references Material icons directly.
- Added the app module JUnit dependency required by `PESRoutesTest`.
- Re-ran standalone Kotlin/JVM checks for calendar, Chat ViewModel, Profile ViewModel, and Settings ViewModel; all passed.
- Corrected Home to visibly display the full Solar Hijri date (weekday + day + month + year), and verified the date fields are rendered.

## Current known limitations (after P3.18)
- Live AI is not connected: no provider credential or deployed HTTPS gateway is configured. Backend and Android integration are source-level only until external infrastructure is provisioned and tested.
- Android OIDC/Keycloak source exists, but browser login/register, refresh, logout and AndroidKeyStore runtime have not been executed on a device.
- Multiple independently configured OpenAI-compatible provider endpoints can now be wired and selected per allow-listed model through server-side routes. Automatic failover is intentionally not enabled; provider health/circuit breaking and ambiguity-safe retry semantics remain future work.
- Long-term memory, agent/tool execution, image/PDF/audio input, notifications and background scheduling are not implemented.
- Profile image/avatar is not implemented; no image permission is requested.
- Language remains Persian and theme remains PES Dark; alternatives are not shown as interactive until implemented.
- Settings/profile DataStore is not encrypted and stores only non-sensitive display name/about and one preference. OIDC session state is separately AES-GCM encrypted with AndroidKeyStore.
- Backend SQLite and in-process rate limiter are single-instance development components; managed encrypted storage, distributed rate limiting, retention policy and production security review remain required.
- Android Gradle build, unit test task, instrumentation/UI test task, APK creation and VPN-free Iranian network access remain unverified in this environment.

## Next verification required
Run `./gradlew --version`, `./gradlew :app:assembleDebug`, `./gradlew testDebugUnitTest`, and `./gradlew :app:connectedDebugAndroidTest` in an Android SDK-equipped environment. These are not claimed as passed here.

## P3 — AI Infrastructure (source implementation + local regression hardening)

- Added `backend/` FastAPI gateway, OpenAI-compatible provider adapter, orchestrator, model registry, bounded context builder, owner-scoped conversation storage/deletion, bearer-token authentication, request validation, per-process rate limiting, SSE streaming, normalized provider errors, prompt-injection heuristics, one retry for transient non-stream failures, and optional cost estimation.
- Added Android HTTPS/SSE gateway transport with injected session-token provider. Later P3.5 source work wires AppAuth OIDC session tokens into this client; live IdP/device execution remains unverified.
- Added API, architecture and security documentation plus ADR-015 through ADR-017.
- Provider secrets and user tokens are environment-only; none are placed in Android source or Gradle configuration.
- Provider SSE completion now requires the upstream `[DONE]` marker; incomplete streams are surfaced as errors and are not persisted as completed assistant messages. Android client also detects EOF without a terminal event. Backend suite currently passes 18 local/mock tests (re-run on 2026-12-31).
- Backend authentication in the current source is still configured bearer-token allow-list authentication, not an implemented OIDC/JWKS verifier. The earlier OIDC/JWKS completion wording was inaccurate and is corrected here. P3 is not accepted/complete: no deployed HTTPS backend, live provider request, production OIDC session, Android end-to-end connection, multi-provider deployment, or production security review has been verified. See `docs/TEST_REPORT.md`.


## P3.4 — Android/Backend integration source pass (2026-12-31)

- Replaced the local-only ChatViewModel with a constructor-injected backend client and wired it in the app composition root. The UI no longer owns HTTP logic.
- Added real request lifecycle states (PENDING, STREAMING, COMPLETED, FAILED, CANCELLED), streaming delta rendering, cancellation, retry without concatenating the previous partial response, blank/duplicate-send guards, conversation ID retention, and owner-scoped history/delete client calls.
- Added SSE parsing for data/event fields, terminal `done`/`error` handling, unexpected EOF detection, disabled redirects, HTTPS-only URL validation, same-host target validation, connect/read timeouts, and no auth token logging.
- Backend URL is configured with Gradle property `PES_BACKEND_BASE_URL`; it must be HTTPS when non-empty and defaults to empty. No development URL is silently embedded in Release.
- The current app composition root injects `SessionTokenProvider { null }` deliberately. This prevents fake/static authentication, but also means real requests cannot authenticate until a genuine OIDC client/session implementation is provisioned.
- Inspection found that current backend `security.py` still authenticates against `PES_API_TOKENS`; it does not contain OIDC/JWKS verification. Previous notes suggesting OIDC/JWKS was implemented were incorrect. Production identity integration remains a blocker.
- Backend test command `PYTHONPATH=backend python -m pytest -q backend/tests`: **18 passed**. These are backend local tests, not Android or live-provider integration tests.
- Android Gradle build/unit/UI tests were not run: no installed Gradle executable, no standard `gradle-wrapper.jar`, no confirmed Android SDK, and no successful Gradle distribution download.
- No provider credentials, deployed server, real IdP, or ordinary Iranian mobile network are available; live AI and VPN-free Iran access remain unverified.


## P3.5 — OIDC identity and Android session source implementation (2026-12-31)

- Added provider-neutral backend RS256/JWKS access-token verifier with issuer, audience, expiry, issued-at and subject validation; JWKS caching and key-id refresh; fail-closed behavior when identity keys are unavailable.
- Added production configuration checks: production requires HTTPS OIDC issuer/JWKS and provider credentials; `static_test` auth is rejected in production. OIDC subject is the owner key for history and deletion.
- Added AppAuth Android public-client integration using Authorization Code + PKCE S256, hosted login/registration, token exchange, refresh, logout and session-state flow. No client secret is embedded.
- Added AES-GCM encrypted AppAuth state storage backed by AndroidKeyStore.
- Wired Chat UI login/register/logout actions and injected the OIDC access-token provider into the existing backend client.
- Added local Keycloak 26.3.3 Compose configuration, `pes-dev` realm import, `pes-android` public client, and `pes-api` audience mapping. Container is loopback-bound.
- Added explicit local HTTP development allow-list; release configuration rejects HTTP backend/issuer URLs.
- Backend suite now passes **26 tests** (generated RSA/JWKS mock verification, wrong audience/algorithm, OIDC owner isolation, forged-token rejection, and production static-auth rejection). Python compilation and TOML/XML parsing pass.
- Not verified: Gradle/Kotlin Android compile, AppAuth runtime/browser flow, Keycloak container/import, AndroidKeyStore runtime, live provider request, deployed HTTPS, production review, or no-VPN Iranian network access. P3 is not accepted as production complete.


## P3.6 — Streaming usage and cost tracking (2026-12-31)

- OpenAI-compatible streaming now requests `stream_options.include_usage` and captures provider usage chunks when supplied.
- Backend persists streaming assistant input/output token counts and reports usage availability plus estimated cost in the terminal SSE event.
- Conversation history returns model/provider, token counts and cost estimate metadata. Android parses and displays available model/token/cost information without fabricating missing values.
- Added a regression test proving streamed token usage is persisted and estimated cost is returned. Backend suite now passes **27 tests**.
- Providers that do not return streaming usage still complete correctly with usage marked unavailable; no token counts or costs are invented.


## P3.7 — Provider compatibility control (2026-12-31)

- Added `PES_STREAM_USAGE_ENABLED` so providers that do not support `stream_options.include_usage` can still stream text without failing.
- When disabled, usage remains explicitly unavailable and no cost estimate is generated.
- Backend suite now passes **28 tests**.


## P3.8 — Allow-listed multi-model routing (2026-12-31)

- Added configurable `PES_ALLOWED_MODELS` and `PES_MODE_ROUTES_JSON` settings with startup validation.
- Model registry now routes interaction modes to configured allow-listed model IDs and accepts explicit preferences only from the allow-list; unknown preferences fall back safely.
- `/v1/models` returns the configured model allow-list. Current models share one OpenAI-compatible provider adapter; multi-provider failover is not implemented.
- Added tests for mode routing, unlisted preference fallback, invalid route configuration and model-list exposure. Backend suite now passes **31 tests**.


## P3.9 — Chat interaction mode selection (2026-12-31)

- Added five Persian-labelled mode chips to Chat: Companion, Analyst, Coach, Researcher and Executor.
- Selected mode is passed to the backend with each request; retries preserve the original request mode. Unknown mode values are ignored and cannot inject arbitrary system instructions.
- Added Android unit tests for mode propagation and invalid-mode rejection. These tests are source-only and have not been run through Gradle because the Android build toolchain is unavailable.


## P3.10 — Conversation restoration and session isolation (2026-12-31)

- Android now stores the active conversation ID and selected interaction mode in `SavedStateHandle`, so the current conversation can be restored after Activity/process recreation.
- When a valid OIDC session is available, the app loads owner-scoped history for the restored conversation. When signed out or logged out, it clears visible messages/retry state but retains only the opaque conversation ID; owner-scoped backend history is restored after login, while a different account sees no prior messages.
- Explicit conversation clear still requests owner-scoped backend deletion and resets the saved ID/mode.
- Added tests for SavedStateHandle restore/persist behavior. These Android tests have not been executed through Gradle.
- Isolated Kotlin compilation of ChatViewModel and ChatBackendClient passes using stubs for platform lifecycle/JSON types; this is not a full Android build.


## P3.11 — Idempotent message retries

- Added client-generated `client_message_id` to chat requests and a unique owner/conversation idempotency index in SQLite, including an automatic migration for existing databases.
- Retrying a failed stream with the same message ID does not duplicate the user turn; the matching stored user turn is removed from retry context so it appears exactly once.
- Completed assistant responses are stored under a related idempotency key and replayed on duplicate completed requests without a second provider call. Reusing a key with different content returns HTTP 409.
- SSE now emits a `start` event before deltas so Android can persist the new conversation ID even if streaming later fails or is cancelled.
- Added backend regression tests for storage idempotency, retry context, failed-stream retry, and completed-response replay. Backend suite now passes **37 tests**.
- Android sends the same user-message UUID on retries; Kotlin unit tests cover the stable ID behavior but have not been run through Gradle.

- Added a migration test proving existing pre-idempotency SQLite databases acquire the new client-message ID column without losing existing schema. Backend suite now passes **37 tests**.


## P3.12 — Gradle bootstrap supply-chain hardening

- Confirmed Gradle 8.14.9 is an official release and pinned the official binary distribution SHA-256 in `gradle-wrapper.properties`.
- Added the official wrapper JAR checksum reference and hardened custom Unix/Windows bootstrap scripts to verify the distribution archive before extraction.
- **Not complete:** the standard `gradle-wrapper.jar` is still absent. These remain custom bootstrap scripts, not standard Gradle Wrapper scripts. No Gradle executable or Android SDK is available here, and the distribution download failed DNS resolution; no Android build has been run. See `docs/GRADLE_WRAPPER_STATUS.md`.


## P3.13 — Interrupted request recovery after process recreation

- Android now saves the latest user text and client message ID in `SavedStateHandle`, alongside conversation ID and selected mode.
- On authenticated history restore, if the final stored turn is a user message without a completed assistant reply, the UI exposes retry and reuses the exact client message ID and mode.
- This combines with backend idempotency to avoid duplicating the user turn after process death or a dropped stream.
- Logout clears visible messages and retry payload but retains only the opaque conversation ID; the backend still scopes history to the verified user subject, so a different account cannot see the prior user's messages.
- Added Kotlin unit coverage for restored interrupted-turn retry; not run through Gradle.


## P3.14 — Interaction mode input validation

- Backend request schema now accepts only the five supported interaction modes; arbitrary mode strings are rejected with HTTP 422 before orchestration.
- Android validates restored SavedStateHandle mode values and falls back to Companion if a value is unknown.
- Added backend schema regression test. Backend suite now passes **37 tests**.


## P3.15 atomic streaming idempotency hardening — 2026-12-31
- Added a SQLite-backed atomic request-claim table keyed by owner, conversation and client message ID. `BEGIN IMMEDIATE` ensures only one worker can claim a given in-flight request at a time.
- Concurrent duplicates receive HTTP 409 instead of independently invoking the model. Failed or cancelled streams release the claim; completed streams mark it completed and continue to replay the cached assistant response. Abandoned claims expire after 120 seconds. Conversation deletion removes associated claims.
- Updated SQLite connection lifecycle to commit/rollback and close every connection explicitly.
- Added lease lifecycle, expiration, retry and 16-way concurrent claim regression tests.
- Current backend test result: **40 passed**. This is still backend mock/unit verification; live provider, Keycloak, Android Gradle and device acceptance remain outstanding.

## P3.16 — Cross-endpoint idempotency and renewable leases — 2026-12-31
- Applied the same atomic idempotency claim to both `/v1/chat` and `/v1/chat/stream`, preventing clients from bypassing duplicate protection by switching transport modes.
- Completed requests replay their stored assistant result. In-flight duplicate requests return HTTP 409. Failed non-stream requests release their unfinished claim.
- Streaming workers renew the 120-second lease as upstream events arrive. A worker cannot renew a claim after it expires or another worker takes it over.
- Added regressions for non-stream replay, live lease renewal and expired-lease non-resurrection.
- Backend suite: **43 passed**. This does not change the outstanding Android Gradle, live Keycloak/provider, production deployment, and Iran network verification blockers.


## P3.17 — Fencing-token idempotency and OIDC session race hardening (2026-12-31)

- SQLite request claims now issue a random fencing token. Renew, release and complete operations require the token that was returned to the worker; an old worker cannot operate on a lease after it has been reclaimed.
- Streaming assistant-message persistence and marking the request complete now occur atomically in one SQLite transaction after validating the current unexpired token. The non-stream route defers assistant persistence and uses the same atomic commit path.
- Added a regression test in which an old worker attempts to commit after lease replacement; its stale response is rejected and only the new worker's response is persisted. Added a legacy SQLite request-claim migration test for the new fencing-token column. OIDC verification rejects access tokens over 16 KiB and JWKS documents over 1 MiB before parsing, rejects wrong issuers, and refreshes JWKS after signing-key rotation.
- Android OIDC refresh requests are serialized with a coroutine mutex. A session-generation guard prevents an in-flight refresh callback from restoring state after logout or a newer login attempt. The OIDC authorization state nonce is encrypted and persisted, allowing a callback to be matched after Activity/process recreation. These Android edits are not Gradle-compiled in this environment.
- Corrected lost-lease API error mapping to HTTP 409.
- Backend suite: **49 passed**; Python compileall passed.
- Remaining blockers are unchanged: Android Gradle/SDK build and tests, live Keycloak/AppAuth/AndroidKeyStore flow, real provider, deployed HTTPS, production multi-instance infrastructure, and VPN-free Iran connectivity are not verified.


## P3.18 — Independent provider routing (2026-12-31)

- Extended the model registry to resolve each allow-listed model to a named provider adapter while preserving the default provider behavior and test injection point.
- Added `PES_MODEL_PROVIDER_ROUTES_JSON` to map model IDs to provider names and `PES_EXTRA_PROVIDERS_JSON` to define additional OpenAI-compatible endpoints. Additional provider credentials are referenced by environment-variable name (`api_key_env`) and are never embedded in Android or checked into configuration.
- Startup rejects malformed provider definitions, invalid endpoint URLs, missing provider credentials, unknown provider names, and model routes outside the allow-list.
- Mode routes and explicit allow-listed model preferences now select both the model and its provider.
- Automatic cross-provider failover is deliberately not enabled: an ambiguous timeout after provider acceptance can cause duplicate generation/cost and conflicting output. Circuit breakers and provider-specific retry/idempotency semantics are required first.
- Backend suite after changes: **53 passed**.


## P3.19 — Provider endpoint validation (2026-12-31)

- Hardened upstream provider URL validation before attaching backend credentials: HTTPS is mandatory; missing hosts, localhost, embedded credentials, query strings, fragments, control characters and invalid ports are rejected.
- Added negative tests for malformed and credential-bearing endpoints plus positive tests for valid HTTPS endpoints.
- Backend suite: **53 passed** (including 7 validation subtests); warnings-as-errors enabled.

## P3.20 — Provider routing correctness and exact context budgeting (2026-12-31)

- Corrected `/v1/models` so each allow-listed model reports the provider actually selected by its model-to-provider route.
- Provider credential checks now apply to the selected provider rather than requiring the primary provider's API key for every request. Production startup and health status account for all configured provider adapters.
- Hardened context budgeting to count the exact JSON-quoted content sent upstream. Escaping expansion can no longer silently exceed the configured character budget; a current message that cannot fit is rejected with `context_too_large` (HTTP 413), while history is trimmed to the exact remaining budget.
- Added regression tests for secondary-provider-only execution, truthful model-provider metadata, JSON escaping expansion and oversized current context.
- Backend suite: **55 passed, 7 subtests passed**, with warnings treated as errors.


## Architecture addendum — local intelligence and automatic memory (2026-12-31)

- Accepted ADR-021 and created `docs/LOCAL_INTELLIGENCE_ROADMAP.md` for a dedicated post-P3 implementation phase.
- Recorded provider-neutral local/cloud inference, device-aware model and quantization selection, CPU/GPU/NPU capability checks, benchmark and rollback requirements, structured memory extraction/validation/retrieval, provenance, privacy controls, and automatic online/offline routing.
- No local runtime, model artifact, memory database, extraction job, or fallback behavior was added to P3. P3 scope and current verification claims are unchanged.
- Local inference, automatic memory learning, and offline switching are design decisions only and remain unimplemented/unverified until their dedicated phase.

## Final acceptance hardening — 2026-12-31

A CI workflow now defines backend compile/tests, Android unit tests, debug and release APK builds, API 36 emulator instrumentation, and a live Keycloak discovery/JWKS smoke test. See `.github/workflows/ci.yml` and `docs/FINAL_ACCEPTANCE.md`. The workflow is configured but has not run because this working environment has no Android SDK, Gradle distribution, Docker runtime, or working DNS for the Gradle distribution host. Backend tests were rerun successfully (55 passed, 7 subtests passed); do not claim Android APK, emulator, or live Keycloak/provider acceptance until the corresponding CI/live checks pass.

## 2026-12-31 — Live Keycloak emulator test added

The CI workflow now starts a Keycloak container for the Android emulator job, configures the OIDC issuer through the emulator host bridge, creates an ephemeral user with a random password, and runs two new Android instrumentation tests:

- `LiveKeycloakDiscoveryTest`: AppAuth OIDC discovery from inside Android against the live Keycloak container.
- `LiveKeycloakLoginTest`: real browser login using Authorization Code + PKCE, custom-scheme redirect, and successful token exchange reflected as an authenticated app session.

This is test implementation/configuration only until GitHub Actions runs. The authoring runtime still has no Android SDK, emulator, Docker, or working DNS, so APK and live Keycloak test success are not claimed here.
