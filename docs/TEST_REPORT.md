# PES — Consolidated Verification Report

**Snapshot:** 2026-12-31  
**Scope:** P1 Foundation, P2 Core App Experience, P3 AI Infrastructure + Android OIDC/SSE source integration  
**Overall status:** Source implementation and backend regression suite are present. Full Android build, live identity/provider integration, and production deployment are not verified; do not treat this snapshot as a production release.

## Verified in this environment

### P1/P2 Android source

- Project modules, Gradle Kotlin DSL files, Version Catalog and module dependency declarations were inspected.
- Persian calendar implementation was compiled independently with `kotlinc`; 73,414 Gregorian-to-Persian-to-Gregorian round trips covering 1900-01-01 through 2100-12-31 passed. Nowruz, leap-year and Tehran timezone boundary fixtures passed.
- Chat, Profile and Settings ViewModel behavior was checked with isolated Kotlin/JVM harnesses and minimal platform stubs. These checks cover state logic only, not Android framework or Compose runtime behavior.
- Version Catalog TOML and Android XML resources/manifests were parsed successfully.
- Added the missing tracked local configuration templates `infra/.env.keycloak.example` and `backend/.env.example`; verified the Keycloak Compose YAML, realm JSON, Gradle TOML and environment-template presence. Backend README now explicitly exports `.env` before starting Uvicorn (it is not auto-loaded by Python).
- Removed the empty local SQLite runtime database from the source delivery and added the repository-root `/data/` runtime path to `.gitignore`.
- Compose UI and Android instrumentation test source files exist but have not been executed through Gradle.

### P3 backend

Command:

```bash
PYTHONPATH=backend python -m pytest -q -W error backend/tests
```

Result: **55 passed, 7 subtests passed**.

Python bytecode compilation also passed:

```bash
python -m compileall -q backend/pes_ai backend/tests
```

The suite covers API authentication, OIDC/JWKS verification with generated test keys, owner isolation, model/provider routing, provider configuration failures, SSE terminal/error handling, context budgeting, cost/usage accounting, request idempotency, concurrent claims, lease renewal/fencing, and relevant configuration validation. Provider calls are mocked; this is not evidence of live provider connectivity.

## Not verified / external blockers

- Android Gradle Sync, `:app:assembleDebug`, `testDebugUnitTest`, and `:app:connectedDebugAndroidTest` were not completed.
- No APK was generated and no Android emulator or physical device UI test was run.
- The environment has JDK 21 and `kotlinc`, but no installed Gradle, standard `gradle-wrapper.jar`, verified Android SDK, `adb`, emulator, or cached Gradle distribution.
- Downloading the pinned Gradle distribution and Android dependencies was blocked by DNS/network resolution failure. The repository's `gradlew` and `gradlew.bat` are checksum-validating custom bootstrap scripts, not the standard Gradle Wrapper scripts.
- Keycloak was not started in this environment; AppAuth browser login/registration, AndroidKeyStore encryption, token refresh, logout, and callback lifecycle have not been exercised on an Android device.
- No production HTTPS backend deployment, real OIDC issuer/JWKS, provider API credentials, or live provider request/stream was available.
- SQLite and the in-process rate limiter are single-instance development components. Distributed rate limiting, managed encrypted production storage, retention/backup policy, operational monitoring, and independent security review remain deployment work.
- VPN-free reachability from ordinary Iranian mobile carriers/ISPs has not been tested.

## P3 acceptance boundary

P3 source includes the FastAPI gateway, OIDC/JWKS validation, Android AppAuth Authorization Code + PKCE integration, encrypted auth-state storage, Android HTTP/SSE client, ChatViewModel wiring, provider routing, bounded context, conversation history, idempotency, and backend regression tests. The app is configured to fail closed when required endpoints, credentials, or a valid user session are absent. It must not be described as a live-connected or production-ready AI service until the external checks above pass.

## Next external verification sequence

On a machine with Android Studio/SDK Platform 36, Build Tools, JDK 17+, and network access to the configured repositories:

```bash
./gradlew --version
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

Then start the documented local Keycloak environment, configure a development HTTPS (or explicitly permitted emulator-local HTTP) backend and test credentials, and execute login, registration, token refresh, logout, chat streaming, retry, history, and account-isolation flows on an emulator/device. Live provider and production deployment checks must follow separately.

## Additional Android/Keycloak CI coverage — 2026-12-31

Added (not yet executed in this authoring environment):

- `app/src/androidTest/java/com/pes/app/auth/LiveKeycloakDiscoveryTest.kt`: verifies AppAuth discovery from an API 36 emulator against the live Keycloak container via `10.0.2.2`.
- `app/src/androidTest/java/com/pes/app/auth/LiveKeycloakLoginTest.kt`: launches the actual browser-based Keycloak login page, authenticates an ephemeral CI user, receives the AppAuth redirect and verifies the app's signed-in state after authorization-code token exchange.
- The emulator CI job provisions Keycloak and creates random per-run admin/test-user passwords. Test credentials are passed through instrumentation arguments and are not compiled into BuildConfig or APK resources.
- The emulator job uses a Google Play system image to provide a browser for the AppAuth Custom Tab flow.

These are configured tests, not passing test results. A successful GitHub Actions run is required to mark Android build, emulator, or live Keycloak acceptance as passed.

## Updated CI evidence — 2027-01-01

**Corrective run:** [53099575453](https://github.com/MMBVB/PES/actions/runs/53099575453), application-source commit `cb27e2f88b13455b724ecc2de1b4757515ddccb6`.

| Check | Result |
|---|---|
| Backend tests and static checks | Passed |
| Production Compose configuration validation / backend image build | Passed |
| Live Keycloak discovery and JWKS smoke test | Passed |
| Gradle Wrapper and Android toolchain verification | Passed |
| Android unit tests | Passed |
| Android lint | Passed |
| Debug APK build | Passed |
| Release APK build | Passed |
| APK common-secret-pattern scan | Passed |
| APK artifact upload | Passed |
| Emulator live Keycloak + PES backend instrumentation | Started; still in progress at report time |

The emulator job has started the Keycloak container, created a per-run test user, and started the backend with real OIDC verification and the deterministic CI-only AI provider. The test source exercises browser-based Authorization Code + PKCE login, authenticated streaming chat, refresh after the short-lived access token expires, and RP-initiated logout. Until the job concludes successfully, these flows are **not** counted as passing.

### Important distinction

The CI deterministic provider returns a fixed response and is used only to verify the Android → Keycloak → PES backend → SSE integration. It is not a real external AI provider and is not evidence of provider quality, production uptime, data-processing terms or Iran accessibility. No paid API request, billing activation, provider account or payment method was used.

### Later source changes not covered by run 53099575453

Subsequent commits added P4 extraction/export privacy disclosures, retention enforcement at export time, and an explicit PES_FREE_MODELS gate that blocks non-test requests unless the model and its provider route are allow-listed. Their latest-commit CI runs are queued/in progress separately; do not transfer the earlier pass results to those later changes until the latest run succeeds.
### Emulator infrastructure failure and correction

A separate run, [53062812676](https://github.com/MMBVB/PES/actions/runs/53062812676), failed before test execution: Android Emulator 37.3.10 was started with `-accel off` on a runner without accessible KVM, rejected software CPU emulation, and never registered with ADB. The workflow now enables KVM permissions where available and exports the TCG opt-in through `$GITHUB_ENV` only as a fallback; the boot timeout is 900 seconds. Commit `7c0d7554` contains this correction. It is pending CI verification, so emulator acceptance remains open.

## Updated source and CI status — 2027-01-01

- Added P4 privacy disclosures before user-triggered extraction (up to 40 recent messages are sent to the configured backend/provider) and before plaintext JSON sharing.
- Memory export now applies retention expiry before selecting confirmed, non-sensitive records; an Android instrumentation regression test covers expired-record exclusion.
- Added a zero-cost model allow-list enforced before upstream chat and memory-extraction requests, bound to the configured provider route. The checked-in allow-list is empty.
- On commit `81bbf403`, CI completed Backend tests/static checks, Keycloak discovery/JWKS, Android unit tests, lint, Debug/Release APK builds, APK secret-pattern scan and artifact upload successfully. Emulator instrumentation was not yet confirmed.
- Current HEAD `0b8871e43cbd69675ad49cc33b42a3eabb19b822` is under Actions run [53100582755](https://github.com/MMBVB/PES/actions/runs/53100582755). Earlier pass results are not a pass for this HEAD until its jobs finish.
- No real external AI provider benchmark or Iran no-VPN test has been executed. No paid provider request, payment method, billing activation, wallet top-up or paid service was used.
- P3/P4 are not accepted yet. P4 migration/rollback and key invalidation/recovery evidence remain outstanding.
