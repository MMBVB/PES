from __future__ import annotations

from collections.abc import AsyncIterator

from .providers import ProviderReply, ProviderUsage


class DeterministicTestProvider:
    """Deterministic provider available only to isolated CI integration tests."""

    name = "pes-ci-test"
    test_only = True

    async def complete(self, messages: list[dict[str, str]], model: str, max_tokens: int) -> ProviderReply:
        return ProviderReply("PES_CI_E2E_OK", model, input_tokens=1, output_tokens=1)

    async def stream(self, messages: list[dict[str, str]], model: str, max_tokens: int) -> AsyncIterator[str | ProviderUsage]:
        yield "PES_CI_E2E_OK"
        yield ProviderUsage(input_tokens=1, output_tokens=1)
