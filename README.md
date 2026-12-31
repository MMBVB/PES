# PES — Personal Evolution System

**Android app + Python AI gateway · P1 Foundation, P2 Core App, P3 AI Infrastructure (source implementation)**  
**Snapshot:** 2026-12-31

PES is an Android-first personal evolution companion designed to help people become more capable and independent. This source tree contains P1/P2 Android foundations, a P3 AI gateway, Android SSE integration, and source-level OIDC identity/session integration. It is not a live production service: no provider credentials or deployed HTTPS backend have been configured, and Android Gradle/device plus live Keycloak verification remain outstanding. Long-term memory, local inference and agent execution remain future phases. The approved local intelligence and automatic memory direction is documented in `docs/adr/ADR-021-local-intelligence-and-automatic-memory.md` and `docs/LOCAL_INTELLIGENCE_ROADMAP.md`.

## P1 + P2 features

- Kotlin, Jetpack Compose, Material 3, Gradle Kotlin DSL, Version Catalog.
- Multi-module architecture with a focused app composition root.
- PES Premium Dark design tokens, typography, reusable cards, and Persian RTL support.
- Home Dashboard with Tehran local time, Solar Hijri date, day-aware greeting, sample-labelled focus card, and no fabricated progress.
- Navigation Compose destinations: Home, Chat, Life, Progress, Profile, Settings.
- Chat screen is wired to the backend SSE client, offers OIDC login/register/logout, supports five interaction modes, restores the active conversation ID through SavedStateHandle, and reloads owner-scoped history after session restoration. Requests fail closed until issuer, backend and provider are configured.
- Profile editing with locally persisted display name and optional short bio.
- Settings with a real persisted Persian-digit preference and honest information about fixed language/theme and unavailable notifications.
- Pure Kotlin Persian calendar conversion and `Instant` / `Asia/Tehran` time model.
- Unit and Compose instrumentation tests for navigation, profile persistence, settings persistence, chat behavior, and calendar conversion.
- Architecture, security, dependency, test, and ADR documentation, including the approved future local intelligence and automatic memory architecture.

## Project status and reports

See `PROJECT_STATE.md`, `P2_IMPLEMENTATION_REPORT.md`, and `docs/TEST_REPORT.md` for implementation status and exact verification evidence. Android Gradle build and Compose instrumentation tests remain blocked until the pinned Gradle distribution and Android SDK are available.

## Modules

- `:app` — app entry point, dependency composition, navigation.
- `:core:designsystem` — theme, colors, typography, spacing, shared components.
- `:core:time` — Persian calendar and Tehran date/time logic.
- `:feature:home` — dashboard and clock/date state.
- `:feature:settings` — settings UI, ViewModel, DataStore repository.
- `:feature:chat` — backend SSE conversation flow, message lifecycle, cancellation/retry, history and delete transport.
- `:feature:profile` — profile UI, ViewModel, DataStore repository.
- `:feature:life` — informational Life and Progress destinations.

## Toolchain

| Component | Version |
|---|---:|
| Android Gradle Plugin | 8.13.2 |
| Gradle distribution | 8.14.9 |
| Kotlin / Compose compiler plugin | 2.5.0 |
| Compose BOM | 2026.12.00 |
| Navigation Compose | 2.10.2 |
| Lifecycle | 2.11.0 |
| DataStore Preferences | 1.3.0 |
| JDK | 17 minimum; JDK 21 suitable |
| compileSdk / targetSdk | 36 / 36 |
| minSdk | 26 |

Versions are pinned in `gradle/libs.versions.toml`. The authoring environment did not have Android SDK or Gradle cached and could not resolve external DNS, so Android Gradle Sync and full Android Build could not be completed. See `docs/TEST_REPORT.md` and `PROJECT_STATE.md`.

## Open in Android Studio

1. Install a current stable Android Studio release.
2. Install Android SDK Platform 36 and matching Build Tools from SDK Manager.
3. Set Gradle JDK to JDK 17 or newer (JDK 21 is suitable).
4. Open this folder as a project and allow Gradle sync and dependency downloads.
5. Run the `app` configuration on an API 26+ device or emulator.

The repository contains `gradlew` and `gradlew.bat` bootstrap scripts. The standard Gradle wrapper JAR was not available in the isolated authoring environment; the scripts download the pinned Gradle distribution on first use. They require network access and `curl`/`wget` (Linux/macOS) or PowerShell (Windows). This is not represented as the standard wrapper implementation.

## Build and tests

Linux/macOS:

```bash
./gradlew --version
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

Windows:

```bat
gradlew.bat --version
gradlew.bat :app:assembleDebug
gradlew.bat testDebugUnitTest
gradlew.bat :app:connectedDebugAndroidTest
```

`connectedDebugAndroidTest` requires a running emulator or connected device. The expected APK location after a successful build is `app/build/outputs/apk/debug/app-debug.apk`.

## Data and privacy

- Settings and profile are stored locally with separate Preferences DataStore files.
- Chat message UI state is held in the ViewModel; completed conversation history is stored by the backend and fetched through owner-scoped APIs.
- No provider key or OIDC client secret is included in Android. OIDC access/refresh state is AES-GCM encrypted with AndroidKeyStore before persistence. Production endpoints must use HTTPS.
- Notifications are not implemented and no notification permission is requested.
- DataStore is not encrypted. Do not add sensitive fields without an approved encryption design.
- Android backup is disabled for this initial local-only product foundation.

## Persian calendar and time

`core:time` stores actual moments as `Instant`, converts them to `Asia/Tehran` for display, and uses `LocalDate` / `PersianDate` for date-only values. The pure Kotlin Jalaali break-year algorithm was verified independently over 73,414 dates from 1900 through 2100. Full Gradle/JUnit execution is still pending an Android build environment.

## Font

Noto Sans Arabic UI font assets are bundled with the upstream copyright and SIL Open Font License 1.1 notice under `docs/licenses/`. The assets and license must remain together in redistributions.

## P3 AI infrastructure

The `backend/` directory contains a FastAPI AI gateway with provider adapter, bounded context, owner-scoped history, SSE, error normalization and optional cost estimation. Backend authentication validates RS256 OIDC access tokens using issuer/audience/JWKS settings. Android uses AppAuth Authorization Code + PKCE, encrypted local session state, token refresh, and Chat UI login/register/logout. See `backend/README.md`, `docs/P3_OIDC_KEYCLOAK_LOCAL.md`, `docs/AI_ARCHITECTURE.md`, `docs/API.md`, and `docs/SECURITY.md`. Backend regression suite: 55 tests and 7 subtests pass locally (mock provider environment). Model IDs and interaction-mode routes are allow-listed; streamed token usage/cost is captured when the provider supports it. Android Gradle build, Keycloak startup, live provider call, deployed HTTPS and VPN-free Iranian network tests remain unverified.
## Verification and release acceptance

See [docs/FINAL_ACCEPTANCE.md](docs/FINAL_ACCEPTANCE.md) for the exact checks already executed, the environment blockers, and the remaining live integration gates. GitHub Actions is configured in `.github/workflows/ci.yml` for backend tests, Android unit tests, debug/release APK builds, and emulator instrumentation tests. A configured workflow is not a passing workflow; build verification requires a successful CI run.


## Android and Keycloak integration verification

GitHub Actions workflow `.github/workflows/ci.yml` builds debug and release APK variants, runs Android unit tests, runs instrumentation tests on an API 36 Google Play emulator, and exercises a live Keycloak browser login using a per-run temporary test user. The emulator test uses the local-only `10.0.2.2` bridge and HTTP setting; release builds continue to reject HTTP. Workflow configuration is not a test result: check the Actions run and download the `pes-android-apks` artifact before treating Android build or emulator acceptance as passed.
