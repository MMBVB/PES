# ADR-018: OIDC authentication for Android and backend

- Status: Accepted for P3 source implementation
- Decision: Android uses a public OIDC client with Authorization Code + PKCE S256 through AppAuth. The backend verifies RS256 access tokens against a configured JWKS endpoint and scopes conversation ownership to the verified `sub`.
- Security: No client secret or provider key is embedded in the APK. AppAuth state is encrypted with AES-GCM using an AndroidKeyStore key. Static token auth is test-only and rejected in production.
- Consequences: The design is provider-neutral; Keycloak is the first local IdP configuration. Live IdP/device testing, token revocation and production infrastructure remain deployment gates.
