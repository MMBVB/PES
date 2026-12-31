# PES — Personal Evolution System

PES is an Android-first personal evolution companion with a Kotlin/Jetpack Compose client and a Python/FastAPI AI backend.

## Project components

- Android app: Kotlin, Jetpack Compose, Material 3, Navigation, ViewModel and StateFlow.
- Backend: FastAPI AI gateway and orchestration layer.
- Identity: Keycloak / OpenID Connect using Authorization Code Flow with PKCE on Android.
- Local development: Docker Compose Keycloak configuration and environment-variable examples.

## Verification status

- Backend automated tests in the recovered source archive: 55 passed; 7 subtests passed.
- Python compilation and static configuration checks: passed.
- Android APK build and emulator instrumentation: not yet executed in a provisioned Android environment.
- Live Keycloak end-to-end and live AI-provider integration: not yet verified.
- The complete source archive has been recovered and inspected, but its 126-file source tree has **not yet been imported into this GitHub repository**.

See [source import status](docs/SOURCE_IMPORT_STATUS.md) for the archive fingerprint and exact remaining work.
