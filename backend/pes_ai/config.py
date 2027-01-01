from __future__ import annotations

import json
import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    environment: str
    database_path: str
    provider_base_url: str
    provider_api_key: str
    default_model: str
    api_tokens: tuple[str, ...]
    max_request_chars: int
    max_history_messages: int
    max_context_chars: int
    max_output_tokens: int
    rate_limit_per_minute: int
    request_timeout_seconds: float
    model_prices: dict[str, dict[str, float]]
    auth_mode: str = "oidc"
    oidc_issuer: str = ""
    oidc_audience: str = "pes-api"
    oidc_jwks_url: str = ""
    oidc_clock_skew_seconds: int = 30
    stream_usage_enabled: bool = True
    allowed_models: tuple[str, ...] = ()
    mode_routes: dict[str, str] | None = None
    model_provider_routes: dict[str, str] | None = None
    free_models: tuple[str, ...] = ()

    def __post_init__(self) -> None:
        if self.environment not in {"development", "test", "production"}:
            raise ValueError("PES_ENV must be development, test, or production")
        if not self.default_model.strip():
            raise ValueError("PES_DEFAULT_MODEL must not be empty")
        if self.allowed_models:
            if self.default_model not in self.allowed_models or any(not item.strip() for item in self.allowed_models) or len(set(self.allowed_models)) != len(self.allowed_models):
                raise ValueError("PES_ALLOWED_MODELS must be unique, non-empty and include PES_DEFAULT_MODEL")
        valid_modes = {"companion", "analyst", "coach", "researcher", "executor"}
        for mode, model in (self.mode_routes or {}).items():
            if mode not in valid_modes or (self.allowed_models and model not in self.allowed_models):
                raise ValueError("PES_MODE_ROUTES_JSON contains an unknown mode or non-allow-listed model")
        for model, provider_name in (self.model_provider_routes or {}).items():
            if not model.strip() or not provider_name.strip() or (self.allowed_models and model not in self.allowed_models):
                raise ValueError("PES_MODEL_PROVIDER_ROUTES_JSON contains an invalid or non-allow-listed model route")
        if len(set(self.free_models)) != len(self.free_models) or any(not item.strip() for item in self.free_models):
            raise ValueError("PES_FREE_MODELS must contain unique non-empty model IDs")
        if any(model not in self.allowed_models for model in self.free_models):
            raise ValueError("PES_FREE_MODELS must be a subset of PES_ALLOWED_MODELS")
        if not self.database_path.strip():
            raise ValueError("PES_DATABASE_PATH must not be empty")
        positive = {
            "PES_MAX_REQUEST_CHARS": self.max_request_chars,
            "PES_MAX_HISTORY_MESSAGES": self.max_history_messages,
            "PES_MAX_CONTEXT_CHARS": self.max_context_chars,
            "PES_MAX_OUTPUT_TOKENS": self.max_output_tokens,
            "PES_RATE_LIMIT_PER_MINUTE": self.rate_limit_per_minute,
        }
        for name, value in positive.items():
            if value <= 0:
                raise ValueError(f"{name} must be greater than zero")
        if self.auth_mode not in {"oidc", "static_test"}:
            raise ValueError("PES_AUTH_MODE must be oidc or static_test")
        if self.auth_mode == "oidc" and self.environment == "production":
            if not self.oidc_issuer.startswith("https://") or not self.oidc_jwks_url.startswith("https://") or not self.oidc_audience.strip():
                raise ValueError("Production OIDC requires HTTPS issuer/JWKS URL and an audience")
        if self.auth_mode == "static_test" and self.environment == "production":
            raise ValueError("Static test authentication is forbidden in production")
        if self.oidc_clock_skew_seconds < 0 or self.oidc_clock_skew_seconds > 300:
            raise ValueError("PES_OIDC_CLOCK_SKEW_SECONDS must be between 0 and 300")
        if self.request_timeout_seconds <= 0:
            raise ValueError("PES_REQUEST_TIMEOUT_SECONDS must be greater than zero")
        for model, rates in self.model_prices.items():
            if not isinstance(model, str) or not model.strip() or not isinstance(rates, dict):
                raise ValueError("Invalid model price entry")
            for key in ("input_per_1m", "output_per_1m"):
                value = rates.get(key, 0)
                if isinstance(value, bool) or not isinstance(value, (int, float)) or value < 0:
                    raise ValueError("Model token prices must be non-negative numbers")

    @classmethod
    def from_env(cls) -> "Settings":
        raw_prices = os.getenv("PES_MODEL_PRICES_JSON", "{}")
        try:
            prices = json.loads(raw_prices)
            if not isinstance(prices, dict):
                raise ValueError("PES_MODEL_PRICES_JSON must be an object")
        except (json.JSONDecodeError, ValueError) as exc:
            raise ValueError("Invalid PES_MODEL_PRICES_JSON") from exc
        tokens = tuple(x.strip() for x in os.getenv("PES_API_TOKENS", "").split(",") if x.strip())
        default_model = os.getenv("PES_DEFAULT_MODEL", "gpt-4.1-mini")
        allowed_models = tuple(dict.fromkeys(x.strip() for x in os.getenv("PES_ALLOWED_MODELS", default_model).split(",") if x.strip()))
        try:
            mode_routes = json.loads(os.getenv("PES_MODE_ROUTES_JSON", "{}"))
            if not isinstance(mode_routes, dict) or any(not isinstance(k, str) or not isinstance(v, str) for k, v in mode_routes.items()):
                raise ValueError("PES_MODE_ROUTES_JSON must map mode names to model ids")
        except (json.JSONDecodeError, ValueError) as exc:
            raise ValueError("Invalid PES_MODE_ROUTES_JSON") from exc
        try:
            model_provider_routes = json.loads(os.getenv("PES_MODEL_PROVIDER_ROUTES_JSON", "{}"))
            if not isinstance(model_provider_routes, dict) or any(not isinstance(k, str) or not isinstance(v, str) for k, v in model_provider_routes.items()):
                raise ValueError("PES_MODEL_PROVIDER_ROUTES_JSON must map model ids to provider names")
        except (json.JSONDecodeError, ValueError) as exc:
            raise ValueError("Invalid PES_MODEL_PROVIDER_ROUTES_JSON") from exc
        return cls(
            environment=os.getenv("PES_ENV", "development"),
            database_path=os.getenv("PES_DATABASE_PATH", "./data/pes.sqlite3"),
            provider_base_url=os.getenv("PES_PROVIDER_BASE_URL", "https://api.openai.com/v1").rstrip("/"),
            provider_api_key=os.getenv("PES_PROVIDER_API_KEY", ""),
            default_model=default_model,
            api_tokens=tokens,
            max_request_chars=int(os.getenv("PES_MAX_REQUEST_CHARS", "16000")),
            max_history_messages=int(os.getenv("PES_MAX_HISTORY_MESSAGES", "24")),
            max_context_chars=int(os.getenv("PES_MAX_CONTEXT_CHARS", "48000")),
            max_output_tokens=int(os.getenv("PES_MAX_OUTPUT_TOKENS", "1200")),
            rate_limit_per_minute=int(os.getenv("PES_RATE_LIMIT_PER_MINUTE", "20")),
            request_timeout_seconds=float(os.getenv("PES_REQUEST_TIMEOUT_SECONDS", "45")),
            model_prices=prices,
            auth_mode=os.getenv("PES_AUTH_MODE", "oidc"),
            oidc_issuer=os.getenv("PES_OIDC_ISSUER", "").rstrip("/"),
            oidc_audience=os.getenv("PES_OIDC_AUDIENCE", "pes-api"),
            oidc_jwks_url=os.getenv("PES_OIDC_JWKS_URL", ""),
            oidc_clock_skew_seconds=int(os.getenv("PES_OIDC_CLOCK_SKEW_SECONDS", "30")),
            stream_usage_enabled=os.getenv("PES_STREAM_USAGE_ENABLED", "true").strip().lower() in {"1", "true", "yes", "on"},
            allowed_models=allowed_models,
            mode_routes=mode_routes,
            model_provider_routes=model_provider_routes,
            free_models=tuple(dict.fromkeys(x.strip() for x in os.getenv("PES_FREE_MODELS", "").split(",") if x.strip())),
        )
