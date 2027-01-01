# P3 Stabilization Report

**Audit date:** 2027-01-01  
**Audited branch:** `main`  
**Audited commit:** `5f5aab49e049f6fda1fd8b5277ea3c23bfab6366`  
**Status:** Source audit in progress; P3 is not accepted as fully stabilized.

## 1. Backend CI failure: observed root cause

The failed Backend job in Actions run [53055891598](https://github.com/MMBVB/PES/actions/runs/53055891598) failed during test collection, before executing the test suite.

The log shows that pip installed FastAPI 0.170.9, Starlette 1.11.2 and HTTPX 0.29.0 from the then-unbounded dependency declarations. Starlette's TestClient attempted to import `httpx2`, which was not installed, and emitted a deprecation warning. Because CI uses `-W error`, collection terminated with:

- `ModuleNotFoundError: No module named 'httpx2'`
- `StarletteDeprecationWarning: Using httpx with starlette.testclient is deprecated`

This is a dependency-resolution/compatibility failure, not a failing PES business-logic assertion.

## 2. Current source correction

The current `backend/requirements.txt` pins a compatible set:

- FastAPI 0.115.14
- Starlette 0.46.2
- HTTPX 0.28.1
- Pydantic 2.11.7
- Uvicorn 0.34.3
- PyJWT 2.10.1

This is the intended correction for the observed TestClient incompatibility. The corrective commit's workflow run was cancelled before it could provide a result, and the latest run for the audited commit had not started jobs at the time of this audit. Therefore this correction is **not yet CI-verified**.

## 2.1 Follow-up dependency failure found in the next CI attempt

The next workflow attempt installed the pinned FastAPI/Starlette/HTTPX set successfully, but collection still failed because Starlette 0.46.2 references `anyio.abc.BlockingPortal`, and AnyIO 4.15+ emits a deprecation warning at import time. CI promotes warnings to errors, so this is also a dependency compatibility issue. The fix committed on 2027-01-01 is to pin AnyIO to 4.9.0 (a compatible version within Starlette's supported range). The same commit also resets the in-process test limiter for each API test to avoid order-dependent rate-limit interference. A fresh workflow for this exact commit is required; run 53057315320 was built from the preceding commit and therefore still contains the AnyIO failure.

## 3. Android CI evidence

Actions run [53055891598](https://github.com/MMBVB/PES/actions/runs/53055891598), commit `69c5cbfe6521493ed6d8ff9e5b2dee2a4595f3f4`:

- Android compile/unit-test/debug APK/release APK job: success.
- Keycloak discovery/JWKS smoke job: success.
- Emulator job: remained in progress at the last available observation; no successful conclusion or test report was available.
- Backend job: failed as described above.

The successful Android job is evidence for that commit only. It does not establish emulator execution, device UX acceptance, production signing, or successful build of later commits.

## 4. Source-level security and architecture findings

- Android uses AppAuth Authorization Code + PKCE as a public client; no client secret is configured in the app.
- Auth state is encrypted with AES-GCM using AndroidKeyStore-backed key material.
- Backend OIDC verification validates issuer, audience and signature using JWKS; production requires HTTPS configuration.
- Provider API credentials are backend environment values and are not intended for APK inclusion.
- Backend conversation storage and rate limiting remain single-instance SQLite/in-process implementations. They are not production multi-instance infrastructure.
- Profile and settings DataStore values are not encrypted; current fields are non-sensitive display preferences/profile text. Do not store memory or sensitive conversation content there.
- No live production provider, deployed HTTPS gateway, production IdP, or VPN-free Iranian network has been verified.

## 5. Gradle wrapper finding and correction

At audit start, `gradle/wrapper/gradle-wrapper.jar` was absent and the tracked scripts were custom bootstrap scripts. This was corrected in commit `760cd6b88bd0fa172d65ff3d1e1690fd4a8d9b54`: the official Gradle 8.14.9 wrapper JAR and scripts were restored from the upstream Gradle v8.14.9 source. The existing `gradle-wrapper.properties` pins the Gradle 8.14.9 distribution and its SHA-256. CI now invokes `./gradlew` for Android verification. The wrapper's first CI execution and JAR SHA-256 output remain to be verified.

## 6. Required remaining stabilization work

1. Obtain a fresh successful Backend CI run using the pinned dependencies and warnings-as-errors.
2. Confirm Docker Compose validation and backend image build after backend tests pass.
3. Diagnose and complete the emulator instrumentation job; capture its test report and logs.
4. Verify AppAuth login/redirect/token exchange and backend OIDC validation in the emulator job; separately add/execute refresh, logout and expired-session tests.
5. Verify standard Gradle Wrapper JAR and checksum, or clearly retain the custom bootstrap limitation.
6. Review APK contents and signing configuration; a CI release variant without a production signing key is not a publishable production APK.
7. Perform a real provider request only when an authorized credential and endpoint are configured.
8. Test ordinary Iranian mobile and fixed internet paths without VPN before making an Iran-accessibility claim.

## 7. P4 work begun after the P3 audit

The authoritative P4 scope was recovered from the user's Library copy of PES Master Blueprint 1.0. P4 is Memory v1, not Life OS or local inference. The first backend candidate-extraction endpoint is recorded in `docs/P4_IMPLEMENTATION_REPORT.md`; it is source-only until CI and the Android approval/storage path are verified.

## 8. Acceptance

P3 remains **not accepted** until all required CI jobs have successful conclusions and the remaining external/live checks are explicitly verified or retained as blockers. A source implementation or configured workflow is not a passing test.


## 8. Android lint finding and correction

The first full Android lint run (Actions run [53058107943](https://github.com/MMBVB/PES/actions/runs/53058107943)) found one error and 23 warnings. The blocking error was `NewApi`: `android:windowLightNavigationBar` requires API 27 while the app supports API 26. The theme was refactored into a shared base style, and the navigation-bar appearance override was moved to `values-v27/styles.xml`. This preserves API 26 support and applies the attribute only on supported devices. The first rerun exposed a second lint issue: Android's implied style-parent naming inferred a cycle between `Theme.PES` and `Theme.PES.Base`. The shared base style was renamed to `PESBase` to remove the implied-parent collision. The subsequent lint run passed with zero errors and 27 warnings. The warnings were classified as advisory: 1 target-SDK freshness notice, 2 AGP version notices, 9 dependency freshness notices, 4 general newer-version notices, 7 KTX suggestions, and 4 version-catalog suggestions. The 4 version-catalog suggestions were corrected in commit `4951d1e145a439d97ad8769e50d5a7d0845ed662`. The remaining recommendations were not blindly upgraded because they require a coordinated toolchain/dependency compatibility change; none were lint errors or security findings.

## 9. Corrective Android emulator CI run — 2027-01-01

Actions run [53099575453](https://github.com/MMBVB/PES/actions/runs/53099575453), application-source commit `cb27e2f88b13455b724ecc2de1b4757515ddccb6`: Backend tests/static checks and production Compose validation completed successfully; live Keycloak discovery/JWKS smoke test completed successfully; Android Wrapper/toolchain verification, unit tests, lint, Debug APK, Release APK, APK secret-pattern scan and artifact upload all completed successfully.

The emulator job successfully started Keycloak, created an ephemeral test user, and started the PES backend with real OIDC verification and a deterministic CI-only AI provider. The browser-based login/refresh/logout and chat streaming instrumentation test was still running at the time of this report; no passing conclusion is claimed yet.

The preceding emulator failure was diagnosed from the Gradle log: the Release build-type configuration rejected the explicitly opted-in local HTTP endpoint even though the requested task was a Debug instrumentation task. The emulator had booted; the failure was a build-configuration guard. Commit `cb27e2f` now evaluates the HTTPS-only Release guard only when a Release task is actually requested. The corrected run's Debug and Release packaging both passed.

These results verify the P3 source snapshot at `cb27e2f` only. Later commits add P4 privacy disclosures, retention-on-export and zero-cost provider gating; those later changes require their own latest-commit CI. P3 remains not accepted until the emulator job passes and live provider/production/Iran-network checks are separately completed or explicitly retained as blockers.
## 10. Separate emulator boot failure and KVM correction

Actions run [53062812676](https://github.com/MMBVB/PES/actions/runs/53062812676) failed before Gradle instrumentation could start. The log shows Android Emulator 37.3.10 launched with `-accel off`; the hosted runner had no accessible KVM device, and this emulator version rejected software CPU emulation unless `ANDROID_I_WANT_MY_TCG=yes` reached the emulator process. Consequently ADB never detected `emulator-5554` and the action ended with `Timeout waiting for emulator to boot`.

Workflow commit `7c0d7554a2e79953c87ab345354971e62e912a60` now adds a KVM permission setup step (the udev rule recommended by the emulator action), checks read/write access, and writes the TCG opt-in to `$GITHUB_ENV` only when KVM is unavailable or inaccessible. It also uses a clean no-snapshot/wipe-data AVD and extends the boot window to 900 seconds. This is a workflow correction, not yet a verified pass; the new run must confirm that KVM is detected or TCG successfully boots before the application instrumentation can execute.

## 11. Zero-cost model routing and latest CI follow-up — 2027-01-01

Commits after the earlier emulator attempt add a fail-closed runtime rule: outside isolated test mode, a model must be present in `PES_FREE_MODELS`, that list must be a subset of `PES_ALLOWED_MODELS`, and the selected provider must match the configured route. A configured API key alone does not permit an upstream request. Chat and memory extraction apply the same check; the model catalogue exposes only configured approved routes. The checked-in `.env.example` keeps `PES_FREE_MODELS` empty. This prevents accidental paid use, but also means real AI calls remain disabled until a provider is independently verified as genuinely free and deliberately configured.

A follow-up CI run [53100523466](https://github.com/MMBVB/PES/actions/runs/53100523466), commit `81bbf403`, completed Backend tests/static checks, live Keycloak discovery/JWKS, Android unit tests, lint, Debug/Release APK builds, APK common-secret-pattern scan and artifact upload successfully. The emulator instrumentation job is dependent on the Android job; it has not yet been confirmed as passed for the latest source snapshot.

The current HEAD at this report update is `0b8871e43cbd69675ad49cc33b42a3eabb19b822`, with Actions run [53100582755](https://github.com/MMBVB/PES/actions/runs/53100582755) in progress. Do not transfer the preceding run's pass status to this newer commit until its jobs complete. P3 remains unaccepted pending current-head CI and emulator evidence, and separate production/provider/Iran-network checks.
