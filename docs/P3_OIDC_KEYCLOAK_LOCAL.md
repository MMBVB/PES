# PES OIDC / Keycloak local integration

**Status:** Source implementation added; live Keycloak and Android end-to-end execution remain unverified.

## Identity architecture

- Android is a public OIDC client (`pes-android`); no client secret is embedded in the APK.
- Android uses AppAuth Authorization Code flow with PKCE S256, browser-based login/registration, token exchange, refresh through `AuthState.performActionWithFreshTokens`, and end-session request on logout. Sign-in/refresh use standard OIDC; the initial Keycloak registration action uses Keycloak's `kc_action=register` parameter and must be adapted for a different IdP.
- AuthState is serialized only after AES-GCM encryption using an AndroidKeyStore-managed AES key. Backup and device-transfer rules exclude app data.
- The backend validates RS256 access tokens against a configured JWKS URL and validates `iss`, `aud`, `exp`, `iat`, and `sub`. The `sub` claim is the owner key for conversation isolation.
- Backend auth is provider-neutral: set issuer, API audience and JWKS URL through environment variables. Keycloak is only the first local IdP configuration.
- Static bearer-token auth is available only as explicit `PES_AUTH_MODE=static_test` for isolated tests; production configuration rejects it.

## Local Keycloak

Requires Docker Compose on the developer's machine. This authoring environment does not have Docker installed, so the container was not started here.

```bash
cd infra
cp .env.keycloak.example .env
# Edit .env and set a long random local admin password.
docker compose --env-file .env -f docker-compose.keycloak.yml up -d
```

Keycloak is bound to `127.0.0.1:8081`, not exposed on the LAN. The imported realm is `pes-dev`; self-registration is enabled for local development. Public client: `pes-android`; API audience: `pes-api`; redirect: `com.pes.evolution:/oauth2redirect`.

## Backend local settings

Use the same issuer advertised by Keycloak's discovery document. With the supplied local compose file:

```dotenv
PES_ENV=development
PES_AUTH_MODE=oidc
PES_OIDC_ISSUER=http://localhost:8081/realms/pes-dev
PES_OIDC_AUDIENCE=pes-api
PES_OIDC_JWKS_URL=http://localhost:8081/realms/pes-dev/protocol/openid-connect/certs
PES_PROVIDER_BASE_URL=https://api.openai.com/v1
PES_PROVIDER_API_KEY=
```

A provider key is required only for real AI responses. Never put it in Android or commit it. The backend's OIDC verifier allows HTTP issuer/JWKS only in non-production development; production requires HTTPS.

## Android local settings

Use the exact `localhost` issuer below for both emulator and USB-connected device; `adb reverse` maps device localhost to the host and preserves the issuer advertised by Keycloak discovery:

```properties
PES_ALLOW_HTTP_DEV=true
PES_OIDC_ISSUER=http://localhost:8081/realms/pes-dev
PES_OIDC_CLIENT_ID=pes-android
PES_OIDC_REDIRECT_URI=com.pes.evolution:/oauth2redirect
PES_BACKEND_BASE_URL=http://localhost:8000
```

Forward both services from the host before opening the app (works with a USB-connected device or an emulator):

```bash
adb reverse tcp:8081 tcp:8081
adb reverse tcp:8000 tcp:8000
```

HTTP is enabled only through the explicit development property and local host allow-list. Release Gradle configuration rejects HTTP backend and issuer URLs. Production must use valid HTTPS domains and trusted certificates.

## Important boundaries

- Keycloak container startup, realm import, browser registration/login, refresh, logout, Android token encryption, Android Gradle compilation and physical-device/emulator tests are not yet verified.
- The backend verifier tests use generated RSA keys and a mocked JWKS endpoint, not a live Keycloak server.
- No provider credential or deployed backend is configured. A successful OIDC login alone does not make the AI provider live.
- Access tokens already issued may remain valid until expiry after local logout; provider-side revocation/introspection is not implemented.
- No ordinary Iranian carrier/ISP no-VPN test has been performed.


## AppAuth API reference

The Android implementation targets AppAuth 0.11.1. Its API surface was manually checked against the [AppAuth 0.11.1 Javadocs](https://www.javadoc.io/doc/net.openid/appauth/0.11.1), including issuer discovery with a custom connection builder, Authorization Code + PKCE, token exchange/refresh and end-session requests. This review is not a substitute for compiling or running the Android app.

## Infrastructure retry — 2026-12-31

Checked for Docker, Podman, a Docker socket and a cached Keycloak runtime; none is available in this execution environment. Attempted package-index refresh to install the missing runtime, but Debian repository DNS resolution failed. The compose file and realm configuration therefore remain source-reviewed only; Keycloak was not started and no browser-based OIDC flow is claimed.

## CI live emulator acceptance

The Android instrumentation workflow starts Keycloak with issuer `http://10.0.2.2:8081/realms/pes-dev`, creates a temporary user with a randomly generated password, and runs the app on an API 36 Google Play emulator. `LiveKeycloakDiscoveryTest` checks AppAuth discovery from the emulator. `LiveKeycloakLoginTest` opens the real browser-based Keycloak login page, submits the temporary user credentials, follows the custom-scheme redirect, and waits for the app to report an authenticated session. The test credentials are passed only as instrumentation runner arguments and are not stored in BuildConfig or the APK.

This workflow verifies the local development realm and test client, not the production Keycloak deployment. Refresh, remote logout, production HTTPS, and backend-to-Keycloak JWT validation remain separate production acceptance items.
