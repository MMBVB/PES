# PES P1–P3 Final Acceptance Gate

This document separates source-level checks from environment-dependent acceptance. A source archive is not an APK, and a passing backend unit suite is not proof of a live identity provider or AI provider integration.

## Checks executed in the authoring environment (2026-12-31)

| Check | Result | Evidence |
|---|---|---|
| Backend tests | PASS | `PYTHONPATH=backend python -m pytest -q -W error backend/tests` — 55 passed, 7 subtests passed |
| Backend bytecode compilation | PASS | `python -m compileall -q backend/pes_ai backend/tests` |
| ZIP integrity | PASS | `unzip -t` reports no errors |
| Android Gradle build | BLOCKED / NOT RUN | No installed Gradle distribution, no Gradle wrapper JAR, and no Android SDK in this environment |
| Gradle distribution download | BLOCKED | DNS resolution for `services.gradle.org` failed |
| Android emulator/instrumentation | NOT RUN HERE | No Android SDK, emulator, or adb in the authoring runtime |
| Live Keycloak OIDC flow | NOT RUN HERE | No Docker/Podman runtime or reachable Keycloak instance in the authoring runtime |
| Live AI provider request | NOT RUN | No provider credential or deployed provider endpoint was supplied |

## Automated acceptance in CI

`.github/workflows/ci.yml` defines three jobs:

1. Backend compile and test suite.
2. Android unit tests, debug APK build, and release APK packaging on a runner with Android SDK 36.
3. Android emulator instrumentation tests on API 36, with the Keycloak container reachable through the emulator host bridge.
4. A real AppAuth browser Authorization Code + PKCE login against an ephemeral Keycloak test user. The test user and admin passwords are randomly generated per workflow run and are not committed.
5. A separate Keycloak discovery and JWKS endpoint smoke test.

The emulator suite includes `LiveKeycloakDiscoveryTest` (AppAuth discovery from Android) and `LiveKeycloakLoginTest` (browser login, redirect back into the app, and token exchange). These tests are configured but are not evidence of success until a workflow run completes successfully.

The CI workflow is a configured verification path; it is **not** evidence of a successful run until a GitHub Actions run completes successfully. The repository must be pushed to a GitHub remote and the workflow result inspected.

## Required live integration checks before production sign-off

- Start the local Keycloak realm using `infra/docker-compose.keycloak.yml` with a non-default bootstrap password.
- CI verifies Android Authorization Code + PKCE browser login, redirect handling, and token exchange against an ephemeral Keycloak instance. Before production sign-off, also verify refresh, logout, expired-session recovery, and a real deployed Keycloak configuration.
- Verify backend JWT validation against the live Keycloak JWKS endpoint, including an invalid token and a token for the wrong audience.
- Configure a real AI provider key only in the backend environment/secret manager; verify non-streaming and streaming completion, cancellation, provider errors, and usage reporting. Never place the provider key in Android resources, Gradle properties committed to source, or the APK.
- Verify release APK installation and core navigation/profile/settings/chat flows on at least one physical Android device.
- Confirm production HTTPS endpoints, OIDC issuer/audience, backups, database persistence, rate limits, logging redaction, and operational monitoring.

## Acceptance rule

P1–P3 may be called **source-complete** after source review and the checks listed as PASS above. They may be called **build-verified** only after CI passes Android unit tests and both APK builds. They may be called **device-verified** only after emulator/physical-device tests pass. They may be called **production-ready** only after the live Keycloak and AI provider checks above pass in the intended deployment environment.
