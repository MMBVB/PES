from __future__ import annotations

import time
from typing import Any

import httpx
import jwt
from fastapi import HTTPException


class OidcVerifier:
    """Provider-neutral RS256 OIDC access-token verifier using an explicitly configured JWKS URL."""

    def __init__(self, issuer: str, audience: str, jwks_url: str, timeout: float = 5.0,
                 cache_ttl_seconds: int = 300, clock_skew_seconds: int = 30,
                 transport: httpx.AsyncBaseTransport | None = None):
        self.issuer = issuer.rstrip("/")
        self.audience = audience
        self.jwks_url = jwks_url
        self.timeout = timeout
        self.cache_ttl_seconds = cache_ttl_seconds
        self.clock_skew_seconds = clock_skew_seconds
        self.transport = transport
        self._keys: dict[str, dict[str, Any]] = {}
        self._expires_at = 0.0

    async def _load_keys(self, force: bool = False) -> None:
        if not force and self._keys and time.monotonic() < self._expires_at:
            return
        try:
            async with httpx.AsyncClient(timeout=self.timeout, transport=self.transport,
                                         follow_redirects=False) as client:
                response = await client.get(self.jwks_url)
                response.raise_for_status()
                if len(response.content) > 1_048_576:
                    raise ValueError("JWKS document exceeds size limit")
                body = response.json()
            keys = body.get("keys")
            if not isinstance(keys, list):
                raise ValueError("JWKS keys missing")
            parsed = {item["kid"]: item for item in keys
                      if isinstance(item, dict) and item.get("kid") and item.get("kty") == "RSA"
                      and item.get("use", "sig") == "sig" and item.get("alg", "RS256") == "RS256"}
            if not parsed:
                raise ValueError("No supported signing keys")
            self._keys = parsed
            self._expires_at = time.monotonic() + self.cache_ttl_seconds
        except Exception as exc:
            raise HTTPException(status_code=503, detail="Identity provider keys unavailable") from exc

    async def verify(self, token: str) -> str:
        if not isinstance(token, str) or not token or len(token) > 16_384:
            raise HTTPException(status_code=401, detail="Invalid access token")
        try:
            header = jwt.get_unverified_header(token)
        except jwt.PyJWTError as exc:
            raise HTTPException(status_code=401, detail="Invalid access token") from exc
        if header.get("alg") != "RS256" or not isinstance(header.get("kid"), str):
            raise HTTPException(status_code=401, detail="Unsupported access token")
        kid = header["kid"]
        await self._load_keys()
        if kid not in self._keys:
            await self._load_keys(force=True)
        jwk = self._keys.get(kid)
        if jwk is None:
            raise HTTPException(status_code=401, detail="Unknown signing key")
        try:
            key = jwt.algorithms.RSAAlgorithm.from_jwk(jwk)
            claims = jwt.decode(token, key=key, algorithms=["RS256"], audience=self.audience,
                                issuer=self.issuer, leeway=self.clock_skew_seconds,
                                options={"require": ["exp", "iat", "sub", "iss", "aud"]})
            subject = claims.get("sub")
            if not isinstance(subject, str) or not subject.strip() or len(subject) > 255:
                raise jwt.InvalidTokenError("Invalid subject")
            return subject
        except jwt.PyJWTError as exc:
            raise HTTPException(status_code=401, detail="Invalid access token") from exc
