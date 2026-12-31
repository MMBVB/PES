# PES Backend deployment

## Build and run

1. Copy the example environment file and replace every placeholder:

   `cp .env.production.example .env.production`

2. Set `PES_PROVIDER_API_KEY` to a provider API key, `PES_OIDC_ISSUER` to the exact HTTPS issuer emitted in access-token `iss`, `PES_OIDC_JWKS_URL` to that issuer's HTTPS JWKS endpoint, and `PES_OIDC_AUDIENCE` to an audience present in access tokens (example: `pes-api`).

3. Build and start:

   `docker compose -f infra/docker-compose.deploy.yml up -d --build`

4. Check health locally:

   `curl http://127.0.0.1:8000/health`

The API binds to loopback only. Put it behind a TLS reverse proxy and forward the original HTTPS scheme using trusted proxy headers. Do not expose port 8000 directly to the public internet.

## Security and operations

- Production startup fails closed if no AI provider credential is configured or OIDC issuer/JWKS are not HTTPS.
- Provider keys stay in the backend environment; never add them to Android resources, committed Gradle properties, or an APK.
- `.env.production` is ignored by Git and must be managed as a deployment secret.
- SQLite persists in the named Docker volume `pes_backend_data`. This is a single-instance starter deployment; before horizontal scaling or high availability, move conversation storage and rate limiting to shared managed services.
- Back up the volume before upgrades. Monitor container logs and health.
- Configure the Android release build with `PES_BACKEND_BASE_URL=https://your-api-domain` and the matching `PES_OIDC_ISSUER`.
