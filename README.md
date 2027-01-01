# PES — Personal Evolution System

**Android app + Python AI gateway · P1/P2 foundation, P3 stabilization, P4 Memory v1 in progress**  
**Snapshot:** 2027-01-01

PES is an Android-first personal evolution companion designed to help people become more capable and independent. This repository continues the existing multi-module Kotlin/Compose application and FastAPI gateway; it is not a rewrite.

The current source includes the P1/P2 Android foundation, P3 OIDC/AI gateway and streaming chat integration, plus the first P4 backend memory-candidate endpoint. P4 is not complete: Android encrypted memory storage, candidate approval, memory management UI, retrieval, edit/delete/export and lifecycle integration remain to be implemented. Local model execution and the LI-0–LI-4 roadmap remain deferred under ADR-021.

## Product and app capabilities

- Kotlin, Jetpack Compose, Material 3, multi-module architecture, Persian RTL and PES dark design system.
- Home dashboard with Tehran local time, Solar Hijri date and clearly labelled sample focus content.
- Navigation destinations: Home, Chat, Life, Progress, Profile and Settings.
- Chat uses an authenticated backend SSE client; it supports OIDC login/register/logout, five interaction modes, cancellation/retry, conversation IDs, owner-scoped history and deletion. Real AI responses require a configured backend and provider.
- Profile and settings are persisted locally. Profile/settings are not cloud-synchronized.
- OIDC Authorization Code + PKCE through AppAuth; auth state is AES-GCM encrypted with AndroidKeyStore-backed key material.
- Backend FastAPI gateway with provider abstraction, bounded context, owner-scoped conversation history, SSE, error normalization, rate limiting, model allow-listing and optional cost estimation.
- Backend P4 endpoint proposes source-linked memory candidates from stored owner-scoped history. It never stores or confirms memory; user approval and encrypted Android persistence are not yet implemented.

## Project status and evidence

- PROJECT_STATE.md — current phase, implementation state and blockers.
- docs/P3_STABILIZATION_REPORT.md — P3 audit, CI failures/root causes and corrections.
- docs/P4_IMPLEMENTATION_REPORT.md — authoritative P4 Memory v1 scope and implementation status.
- docs/TEST_REPORT.md — exact commands and observed results.
- docs/SECURITY.md — security boundaries and remaining risks.
- docs/adr/ADR-021-local-intelligence-and-automatic-memory.md — future local intelligence and automatic memory direction.
- docs/LOCAL_INTELLIGENCE_ROADMAP.md — LI-0 through LI-4 roadmap.

A configured workflow is not a passing workflow. Check [GitHub Actions](https://github.com/MMBVB/PES/actions) for the latest commit's completed jobs and artifacts. Backend CI has passed with the pinned dependency set; Android lint/build/emulator gates are being verified against the current source.

## Modules

- :app — app entry point, auth/session composition, navigation.
- :core:designsystem — theme, colors, typography, spacing and shared components.
- :core:time — Persian calendar and Tehran date/time logic.
- :feature:home — dashboard and clock/date state.
- :feature:settings — settings UI, ViewModel and DataStore repository.
- :feature:chat — backend SSE conversation flow, message lifecycle, cancellation/retry, history and delete transport.
- :feature:profile — profile UI, ViewModel and DataStore repository.
- :feature:life — informational Life and Progress destinations.

## Toolchain

| Component | Version |
|---|---:|
| Android Gradle Plugin | 8.13.2 |
| Gradle distribution | 8.14.9 |
| Kotlin / Compose compiler plugin | 2.2.21 |
| Compose BOM | 2025.12.00 |
| Activity Compose | 1.12.2 |
| Navigation Compose | 2.9.6 |
| Lifecycle | 2.9.4 |
| DataStore Preferences | 1.2.0 |
| Coroutines | 1.10.2 |
| AppAuth | 0.11.1 |
| JDK | 17 |
| compileSdk / targetSdk | 36 / 36 |
| minSdk | 26 |

Versions are pinned in gradle/libs.versions.toml. The repository contains the official Gradle 8.14.9 Wrapper scripts and JAR. The JAR checksum is stored in gradle/wrapper/gradle-wrapper.jar.sha256; the distribution SHA-256 is pinned in gradle/wrapper/gradle-wrapper.properties.

## Build and tests

Linux/macOS:

~~~bash
./gradlew --version
./gradlew testDebugUnitTest
./gradlew lint
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew connectedDebugAndroidTest
~~~

Windows:

~~~bat
gradlew.bat --version
gradlew.bat testDebugUnitTest
gradlew.bat lint
gradlew.bat assembleDebug
gradlew.bat assembleRelease
gradlew.bat connectedDebugAndroidTest
~~~

connectedDebugAndroidTest requires a running API 26+ emulator or connected device. The debug APK is written to app/build/outputs/apk/debug/app-debug.apk. The release variant is unsigned unless a legitimate signing configuration is supplied; do not treat an unsigned release APK as publishable.

## Data, privacy and security

- Settings and profile use local Preferences DataStore and are not cloud-synchronized.
- Completed conversations are sent to the configured backend and stored in its owner-scoped SQLite history.
- The current backend SQLite storage is development/single-instance storage and is not encrypted at rest; production retention, backup, multi-instance and encryption controls remain blockers.
- No provider API key or OIDC client secret belongs in the Android app. Provider credentials remain server-side.
- Android OIDC access/refresh state is encrypted with AES-GCM and AndroidKeyStore-backed key material.
- Production endpoints must use HTTPS. Cleartext HTTP is permitted only with the explicit development build property.
- Android backup is disabled. Notifications and background scheduling are not implemented.
- The current CI scans built APK DEX/resources/assets for common embedded credential patterns; this is a heuristic, not a proof that no secret can ever be embedded.

## AI provider, deployment and Iran accessibility

No production provider credentials, deployed HTTPS backend, production Keycloak realm, domain, signing key or server infrastructure have been supplied. No paid infrastructure or provider account has been created. Real provider connectivity and production deployment therefore remain unverified.

Iran no-VPN accessibility is a product requirement, not a verified property. It requires separate tests from ordinary Iranian mobile and fixed internet connections for Android-to-backend and backend-to-provider paths. No geographic restriction bypass is implemented or assumed.

## P4 and future phases

P4 is Memory v1 as defined in the PES Master Blueprint: structured memory, candidate extraction, explicit user approval, relevant retrieval, correction, deletion, export and lifecycle tests. The first backend proposal endpoint is present, but no confirmed-memory persistence or Android approval flow is complete.

Local model execution, automatic online/offline model routing, cloud memory synchronization and Life OS remain out of P4 unless the authoritative roadmap is formally amended. See ADR-021 and ADR-022.
