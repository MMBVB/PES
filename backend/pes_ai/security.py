from __future__ import annotations
import hashlib
import hmac
import os
import re
import time
from urllib.parse import urlsplit
from collections import defaultdict, deque
from fastapi import Header, HTTPException, Request


def token_fingerprint(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


def authenticate(authorization: str | None, configured_tokens: tuple[str, ...]) -> str:
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="Authentication required")
    supplied = authorization[7:].strip()
    if not supplied or not configured_tokens:
        raise HTTPException(status_code=503, detail="Backend authentication is not configured")
    supplied_hash = token_fingerprint(supplied)
    for token in configured_tokens:
        if hmac.compare_digest(supplied_hash, token_fingerprint(token)):
            return supplied_hash
    raise HTTPException(status_code=401, detail="Invalid credentials")


class SlidingWindowLimiter:
    """Single-process limiter. Use a shared Redis limiter before multi-instance deployment."""
    def __init__(self, limit: int, window_seconds: int = 60):
        if limit <= 0 or window_seconds <= 0:
            raise ValueError("Rate limit and window must be greater than zero")
        self.limit = limit
        self.window_seconds = window_seconds
        self.events: dict[str, deque[float]] = defaultdict(deque)

    def check(self, key: str, now: float | None = None) -> None:
        current = time.monotonic() if now is None else now
        q = self.events[key]
        while q and current - q[0] >= self.window_seconds:
            q.popleft()
        if len(q) >= self.limit:
            raise HTTPException(status_code=429, detail="Rate limit exceeded; retry shortly")
        q.append(current)


def safe_error_code(exc: Exception) -> str:
    if hasattr(exc, "response") and getattr(exc, "response", None) is not None:
        status = getattr(exc.response, "status_code", None)
        if status == 402:
            return "provider_billing_or_credit_error"
        if status == 429:
            return "provider_rate_limited"
        if status in (401, 403):
            return "provider_authentication_error"
        if isinstance(status, int) and status >= 500:
            return "provider_unavailable"
    name = type(exc).__name__.lower()
    if "timeout" in name:
        return "provider_timeout"
    if "connect" in name or "network" in name:
        return "provider_unavailable"
    return "provider_error"


def validate_provider_url(url: str) -> None:
    """Validate an operator-configured upstream URL before attaching credentials."""
    if not isinstance(url, str) or not url or any(ord(char) < 32 for char in url):
        raise ValueError("Invalid provider endpoint URL")
    try:
        parsed = urlsplit(url)
        hostname = parsed.hostname
        port = parsed.port  # Forces validation of malformed/out-of-range ports.
    except ValueError as exc:
        raise ValueError("Invalid provider endpoint URL") from exc
    if (parsed.scheme != "https" or not hostname or parsed.username is not None or
            parsed.password is not None or parsed.query or parsed.fragment):
        raise ValueError("Provider endpoint must be an HTTPS URL without credentials, query or fragment")
    if hostname.lower() in {"localhost", "localhost.localdomain"} or hostname.endswith(".localhost"):
        raise ValueError("Provider endpoint cannot target localhost")
    if port is not None and not (1 <= port <= 65535):
        raise ValueError("Invalid provider endpoint port")
