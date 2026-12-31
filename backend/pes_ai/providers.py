from __future__ import annotations
import json
import asyncio
from dataclasses import dataclass
from typing import AsyncIterator, Protocol
import httpx


@dataclass
class ProviderReply:
    content: str
    model: str
    input_tokens: int | None = None
    output_tokens: int | None = None


@dataclass
class ProviderUsage:
    input_tokens: int | None = None
    output_tokens: int | None = None


class ModelProvider(Protocol):
    name: str
    async def complete(self, messages: list[dict[str, str]], model: str, max_tokens: int) -> ProviderReply: ...
    async def stream(self, messages: list[dict[str, str]], model: str, max_tokens: int) -> AsyncIterator[str | ProviderUsage]: ...


class OpenAICompatibleProvider:
    """OpenAI-compatible Chat Completions transport; secrets stay on the backend."""
    name = "openai-compatible"
    def __init__(self, base_url: str, api_key: str, timeout: float = 45,
                 transport: httpx.AsyncBaseTransport | None = None, include_stream_usage: bool = True):
        self.url = base_url.rstrip("/") + "/chat/completions"
        self.api_key = api_key
        self.timeout = timeout
        self.transport = transport
        self.include_stream_usage = include_stream_usage

    def _headers(self) -> dict[str, str]:
        return {"Authorization": f"Bearer {self.api_key}", "Content-Type": "application/json"}

    async def complete(self, messages: list[dict[str, str]], model: str, max_tokens: int) -> ProviderReply:
        last_error: Exception | None = None
        for attempt in range(2):
            try:
                async with httpx.AsyncClient(timeout=self.timeout, transport=self.transport) as client:
                    response = await client.post(self.url, headers=self._headers(), json={
                        "model": model, "messages": messages, "max_tokens": max_tokens, "stream": False,
                    })
                    if response.status_code >= 500 and attempt == 0:
                        await asyncio.sleep(0.2)
                        continue
                    response.raise_for_status()
                    data = response.json()
                    break
            except (httpx.TimeoutException, httpx.ConnectError) as exc:
                last_error = exc
                if attempt == 0:
                    await asyncio.sleep(0.2)
                    continue
                raise
        else:
            if last_error:
                raise last_error
            raise RuntimeError("provider_retry_exhausted")
        choice = data["choices"][0]
        usage = data.get("usage") or {}
        return ProviderReply(
            content=choice["message"]["content"], model=data.get("model", model),
            input_tokens=usage.get("prompt_tokens"), output_tokens=usage.get("completion_tokens"),
        )

    async def stream(self, messages: list[dict[str, str]], model: str, max_tokens: int) -> AsyncIterator[str | ProviderUsage]:
        """Yield text deltas and final usage; reject EOF unless the provider sent [DONE]."""
        terminal_marker_seen = False
        usage: dict = {}
        async with httpx.AsyncClient(timeout=self.timeout, transport=self.transport) as client:
            payload = {"model": model, "messages": messages, "max_tokens": max_tokens, "stream": True}
            if self.include_stream_usage:
                payload["stream_options"] = {"include_usage": True}
            async with client.stream("POST", self.url, headers=self._headers(), json=payload) as response:
                response.raise_for_status()
                async for line in response.aiter_lines():
                    if not line.startswith("data: "):
                        continue
                    payload = line[6:]
                    if payload == "[DONE]":
                        terminal_marker_seen = True
                        break
                    try:
                        data = json.loads(payload)
                    except json.JSONDecodeError:
                        # Ignore non-JSON keepalive/comment payloads, but never mistake EOF for success.
                        continue
                    if data.get("error"):
                        raise RuntimeError("provider_stream_error")
                    raw_usage = data.get("usage")
                    if isinstance(raw_usage, dict):
                        usage = raw_usage
                    choices = data.get("choices") or []
                    if not choices:
                        continue
                    delta = (choices[0].get("delta") or {}).get("content")
                    if isinstance(delta, str) and delta:
                        yield delta
        if not terminal_marker_seen:
            raise RuntimeError("provider_stream_incomplete")
        yield ProviderUsage(
            input_tokens=usage.get("prompt_tokens", usage.get("input_tokens")),
            output_tokens=usage.get("completion_tokens", usage.get("output_tokens")),
        )
