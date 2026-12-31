# Changelog

## P2 — Core App Experience (2026-12-31)
- Added Persian calendar conversion and Tehran date/time handling in `:core:time`.
- Expanded Home with Solar Hijri date, time-aware greeting, and quick navigation.
- Added Chat interface with in-memory local user messages and explicit no-AI status.
- Added Profile editing and local DataStore persistence.
- Added Life and Progress destinations with no fabricated metrics.
- Expanded Navigation Compose with bottom navigation and profile/settings routes.
- Expanded Settings privacy and notification availability information.
- Added P2 unit and instrumentation test coverage and updated architecture/ADR docs.

## P1 — Foundation & Design System
- Established Android project, module foundation, PES dark design system, RTL, Home and Settings base.

## 2026-12-31 — Final P1/P2 source audit
- Fixed missing `Modifier.padding` import in the app navigation host.
- Added direct Material Icons Core dependency to the app module.
- Added JUnit to the app module local unit-test dependencies.
- Re-ran standalone calendar, chat, and profile behavior checks successfully.
- Revalidated Version Catalog TOML and XML resources.
- Full Android Gradle build and Compose instrumentation remain blocked by missing Android SDK and unavailable Gradle distribution download.

- Corrected Home date display to show the full Solar Hijri date alongside the weekday and Tehran clock.
- Added and passed an isolated Settings ViewModel state-flow check; re-ran calendar, Chat, and Profile checks.

## P3 implementation start
- Added secure backend gateway and provider abstraction with bounded context, SSE streaming, authenticated owner-scoped conversation endpoints, rate limiting and usage/cost estimation.
- Added P3 API, architecture, security and ADR documentation.
- Live provider and Android end-to-end verification remain blocked pending secure backend deployment and credentials.


## P3 reliability hardening — 2026-12-31
- Provider SSE transport now requires the upstream `[DONE]` terminal marker and surfaces provider error events without exposing provider messages.
- Added deterministic mock-transport tests and API regression coverage for incomplete streams.
- Android backend client now treats EOF without a terminal event as an incomplete stream.

## 2026-12-31 — P3 backend hardening follow-up
- Validate backend environment, resource limits, timeouts, and model pricing at startup.
- Reject invalid rate-limiter configurations.
- Add regression coverage for invalid configuration; backend suite now reports 18 passing tests.
- Document remaining production and Android integration acceptance gaps explicitly.


## 2026-12-31 — P3.5 OIDC identity source pass
- Added backend OIDC RS256/JWKS verification and production auth configuration guards.
- Added Android AppAuth Authorization Code + PKCE session manager and encrypted AndroidKeyStore-backed state.
- Connected Chat UI login/register/logout and session token provider.
- Added local Keycloak realm/compose configuration and explicit debug-only local HTTP support.
- Backend suite: 26 tests pass; Android and live IdP remain unverified.


## 2026-12-31 — P3.6 streaming usage
- Capture optional provider streaming token usage, persist it, and return cost estimates when configured.
- Android Chat UI displays model/token/cost metadata only when supplied.
- Backend suite: 27 tests pass.


## 2026-12-31 — P3.7 provider compatibility
- Added `PES_STREAM_USAGE_ENABLED` switch for providers that reject usage metadata requests.
- Backend suite: 28 tests pass.


## 2026-12-31 — P3.8 allow-listed model routing
- Added model allow-list and mode-to-model routing with safe fallback for unknown preferences.
- Added model discovery endpoint output and configuration validation.
- Backend suite: 31 tests pass.


## 2026-12-31 — P3.9 Chat modes
- Added five selectable interaction modes in the Chat UI.
- Mode is passed to backend requests and preserved for retries.
- Android unit tests added but not executed due unavailable Gradle/SDK.


## 2026-12-31 — P3.10 conversation restoration
- Persist active conversation ID and mode through SavedStateHandle.
- Reload owner-scoped history when an OIDC session is restored; clear local pointer on logout without deleting remote history.
- Android unit tests added; Gradle execution remains blocked.


## 2026-12-31 — P3.11 idempotent retries
- Added client message IDs, SQLite idempotency migration/index, retry-context deduplication, and cached completed-response replay.
- Added early SSE `start` event to persist conversation ID before deltas.
- Backend suite: 37 tests pass.


## 2026-12-31 — P3.12 Gradle bootstrap hardening
- Pinned official Gradle 8.14.9 binary distribution checksum and added wrapper JAR checksum reference.
- Custom Unix/Windows bootstrap scripts now verify distribution ZIP integrity before use.
- Standard wrapper JAR remains missing; no Android build is claimed.


## 2026-12-31 — P3.13 interrupted-turn recovery
- Persist latest user text and idempotency key through SavedStateHandle.
- Restore incomplete last user turn from backend history and offer a safe retry using the same ID/mode.
- Added Android unit coverage; Gradle execution remains blocked.


## 2026-12-31 — P3.14 interaction mode validation
- Restrict backend mode inputs to the five supported values and sanitize restored Android mode state.
- Backend suite: 37 tests pass.


## 2026-12-31 — P3.15 atomic request claims
- Added SQLite atomic request leases to prevent concurrent duplicate streaming requests from calling the provider more than once.
- Failed/cancelled streams release claims for retry; completed claims replay cached results; stale claims expire after 120 seconds.
- Explicitly close SQLite connections with commit/rollback semantics.
- Added concurrency, lease-expiry and lifecycle tests; backend suite: **40 passed**.


## 2026-12-31 — P3.18 independent provider routing
- Added model-to-provider routing for independently configured OpenAI-compatible endpoints.
- Added environment-only secondary credential references and startup validation for provider definitions/routes.
- Deliberately kept automatic cross-provider failover disabled pending circuit-breaker and ambiguity-safe retry design.
- Backend suite: **53 tests passed** with warnings treated as errors.


## 2026-12-31 — P3.19 provider endpoint validation
- Reject insecure or malformed upstream provider URLs before backend credentials are attached.
- Added regression tests for URL authority and credential-injection edge cases.
- Backend suite: **53 tests passed** (7 subtests), warnings-as-errors.

## 2026-12-31 — P3.20 provider/context correctness
- Corrected model discovery metadata and selected-provider credential checks for independent provider routing.
- Enforced exact context character budgets after JSON quoting and escaping.
- Added regression coverage; backend suite: 55 passed, 7 subtests passed with warnings treated as errors.


## 2026-12-31 — Architecture addendum: local intelligence and automatic memory
- Accepted ADR-021 for future genuine on-device inference, capability-aware model selection, provider-neutral structured memory, user privacy controls, and automatic online/offline routing.
- Added a phased implementation roadmap covering runtime/model evaluation, device benchmarks, resilient routing, memory lifecycle, deletion and security gates.
- Documentation-only scope: no P3 behavior or dependency changed; local inference and automatic memory remain unimplemented.

## Final source audit — 2026-12-31

- Added the missing local Keycloak and backend environment templates referenced by setup documentation.
- Corrected backend local-run instructions to explicitly export `.env` before launching Uvicorn.
- Excluded the repository-root local SQLite runtime directory from source tracking and removed the empty generated database from the delivery tree.
- Re-ran the backend regression suite: 55 passed, 7 subtests passed; Python compilation and JSON/TOML/YAML parsing passed.
- Android Gradle build and device/live-service checks remain externally blocked and are not represented as passed.

## 2026-12-31 — P1–P3 acceptance hardening

- Added `.github/workflows/ci.yml` with independent backend tests, Android unit/build jobs, API 36 emulator instrumentation, and a live Keycloak discovery/JWKS smoke test.
- Added `docs/FINAL_ACCEPTANCE.md` to distinguish source checks from build-, device-, and production-level acceptance.
- Added an explicit verification section to the README.
- Re-ran backend tests after these changes: 55 passed, 7 subtests passed. Android/Keycloak CI has been configured but not executed from this environment.

## 2026-12-31 — Live Android/Keycloak acceptance hardening

- Connected the API 36 Android emulator CI job to a real Keycloak container through the emulator host bridge (`10.0.2.2`).
- Added AppAuth discovery instrumentation running on Android itself.
- Added browser-based Keycloak Authorization Code + PKCE login instrumentation, including redirect return and token exchange confirmation in app state.
- Added per-run random Keycloak administrator and test-user passwords; test credentials are supplied as instrumentation arguments and are not embedded in BuildConfig or APK resources.
- Added UI Automator test dependency and configurable Keycloak port binding for isolated CI networking.
- Updated acceptance and OIDC documentation to distinguish configured checks from executed results.
