# PES production deployment runbook

## Required infrastructure

- A Linux host with Docker Engine and the Docker Compose plugin.
- A DNS name and TLS termination (Caddy, nginx, or a managed HTTPS proxy).
- A production Keycloak realm reachable by the Android app and the PES API.
- An OpenAI-compatible provider endpoint and a server-side API key.

## Configure

1. Copy `.env.production.example` to `.env.production`.
2. Set `PES_PROVIDER_API_KEY` in the host's secret store or protected environment file.
3. Replace the example OIDC issuer and JWKS URL with the public HTTPS URLs of the production realm.
4. Confirm the configured realm issues access tokens with audience `pes-api`.
5. Keep `.env.production` out of source control. Do not put provider credentials in the Android app.

## Start

From the repository root:

```sh
docker compose -f infra/docker-compose.deploy.yml config --quiet
docker compose -f infra/docker-compose.deploy.yml up -d --build
docker compose -f infra/docker-compose.deploy.yml ps
docker compose -f infra/docker-compose.deploy.yml logs --tail=100 pes-backend
```

The backend listens on container port 8080 and is published only on host loopback port 8000. Configure the HTTPS reverse proxy to forward to `127.0.0.1:8000`, preserving the original host and setting `X-Forwarded-Proto: https`.

## Verify

- Check `https://YOUR_API_HOST/health` through the HTTPS proxy.
- Verify unauthenticated requests to `/v1/models` are rejected.
- Verify an access token from the configured realm is accepted and has audience `pes-api`.
- Test a short streamed chat request from a real Android build configured with HTTPS backend and issuer URLs.
- Check logs for errors; never log bearer tokens or provider keys.

## Operations

- Back up the named Docker volume `pes_backend_data` regularly.
- Rotate provider credentials through the host's secret-management mechanism.
- Apply updates with `docker compose -f infra/docker-compose.deploy.yml up -d --build`.
- Do not expose port 8000 publicly; expose only the HTTPS reverse proxy.
- The sample configuration is a deployment template, not a production identity or provider configuration.
