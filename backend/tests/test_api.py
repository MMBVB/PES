import atexit
import os
import tempfile
import unittest
from dataclasses import replace

_TMP = tempfile.TemporaryDirectory()
atexit.register(_TMP.cleanup)
os.environ["PES_DATABASE_PATH"] = os.path.join(_TMP.name, "api.sqlite3")
os.environ["PES_API_TOKENS"] = "test-user-token"
os.environ["PES_PROVIDER_API_KEY"] = ""
os.environ["PES_ENV"] = "test"
os.environ["PES_AUTH_MODE"] = "static_test"

from fastapi.testclient import TestClient
from pes_ai import main
from pes_ai.security import token_fingerprint, SlidingWindowLimiter

class ApiTests(unittest.TestCase):
    def setUp(self):
        main.limiter = SlidingWindowLimiter(main.settings.rate_limit_per_minute)
        self.client = TestClient(main.app)
        self.headers = {"Authorization": "Bearer test-user-token"}

    def tearDown(self):
        self.client.close()

    def test_auth_is_required(self):
        response = self.client.get("/v1/models")
        self.assertEqual(response.status_code, 401)

    def test_models_are_allow_listed(self):
        response = self.client.get("/v1/models", headers=self.headers)
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["models"][0]["id"], main.settings.default_model)

    def test_missing_provider_is_explicit_not_fake(self):
        response = self.client.post("/v1/chat", headers=self.headers, json={"message": "سلام"})
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json()["detail"]["code"], "provider_not_configured")

    def test_non_test_model_requires_explicit_zero_cost_allowlist(self):
        old_settings = main.settings
        try:
            configured = replace(
                main.settings,
                environment="development",
                provider_api_key="configured-but-not-free",
                free_models=(),
            )
            main.settings = configured
            blocked = self.client.post("/v1/chat", headers=self.headers, json={"message": "must not call paid route"})
            self.assertEqual(blocked.status_code, 503)
            self.assertEqual(blocked.json()["detail"]["code"], "provider_not_configured")

            wrong_provider = replace(
                configured,
                free_models=(configured.default_model,),
                model_provider_routes={configured.default_model: "unapproved-provider"},
            )
            main.settings = wrong_provider
            self.assertFalse(main.provider_is_configured(main.orchestrator.registry.provider, wrong_provider.default_model))

            approved = replace(configured, free_models=(configured.default_model,), model_provider_routes={})
            main.settings = approved
            self.assertTrue(main.provider_is_configured(main.orchestrator.registry.provider, approved.default_model))
        finally:
            main.settings = old_settings

    def test_gateway_rate_limit_returns_429(self):
        old_limiter = main.limiter
        try:
            main.limiter = SlidingWindowLimiter(1)
            first = self.client.get("/v1/models", headers=self.headers)
            second = self.client.get("/v1/models", headers=self.headers)
            self.assertEqual(first.status_code, 200)
            self.assertEqual(second.status_code, 429)
        finally:
            main.limiter = old_limiter

    def test_owner_scoped_delete(self):
        owner = token_fingerprint("test-user-token")
        main.store.append(owner, "api-c1", "user", "secret")
        response = self.client.delete("/v1/conversations/api-c1", headers=self.headers)
        self.assertEqual(response.status_code, 204)
        self.assertEqual(main.store.history(owner, "api-c1"), [])


    def test_incomplete_stream_emits_error_and_does_not_save_assistant(self):
        class BrokenProvider:
            name = "broken-provider"
            async def complete(self, messages, model, max_tokens):
                raise AssertionError("stream route should not call complete")
            async def stream(self, messages, model, max_tokens):
                yield "partial"
                raise RuntimeError("provider_stream_incomplete")

        old_settings = main.settings
        old_provider = main.orchestrator.registry.provider
        try:
            main.settings = replace(main.settings, provider_api_key="mock-key")
            main.orchestrator.registry.provider = BrokenProvider()
            response = self.client.post("/v1/chat/stream", headers=self.headers, json={"message": "سلام", "conversation_id": "failed-stream-c1"})
            self.assertEqual(response.status_code, 200)
            self.assertIn('"type": "delta"', response.text)
            self.assertIn('"type": "error"', response.text)
            self.assertNotIn('"type": "done"', response.text)
            owner = token_fingerprint("test-user-token")
            # Failed streaming must not persist a completed assistant message.
            self.assertFalse(any(m["role"] == "assistant" for m in main.store.history(owner, "failed-stream-c1")))
        finally:
            main.settings = old_settings
            main.orchestrator.registry.provider = old_provider

    def test_non_stream_retry_is_idempotent_and_calls_provider_once(self):
        from pes_ai.providers import ProviderReply
        class CountingProvider:
            name = "counting-complete-provider"
            calls = 0
            async def complete(self, messages, model, max_tokens):
                self.calls += 1
                return ProviderReply("single answer", model)
            async def stream(self, messages, model, max_tokens):
                raise AssertionError("non-stream route should not call stream")
        old_settings = main.settings
        old_provider = main.orchestrator.registry.provider
        try:
            main.settings = replace(main.settings, provider_api_key="mock-key")
            provider = CountingProvider()
            main.orchestrator.registry.provider = provider
            payload = {"message": "idempotent complete", "conversation_id": "complete-idem-c1", "client_message_id": "complete-idem-1", "stream": False}
            first = self.client.post("/v1/chat", headers=self.headers, json=payload)
            second = self.client.post("/v1/chat", headers=self.headers, json=payload)
            self.assertEqual(first.status_code, 200)
            self.assertEqual(second.status_code, 200)
            self.assertEqual(first.json()["message_id"], second.json()["message_id"])
            self.assertEqual(provider.calls, 1)
        finally:
            main.settings = old_settings
            main.orchestrator.registry.provider = old_provider

    def test_streaming_emits_deltas_and_done_with_mock_provider(self):
        class MockProvider:
            name = "mock-provider"
            async def complete(self, messages, model, max_tokens):
                raise AssertionError("stream route should not call complete")
            async def stream(self, messages, model, max_tokens):
                yield "سلام "
                yield "دنیا"
        old_settings = main.settings
        old_provider = main.orchestrator.registry.provider
        try:
            main.settings = replace(main.settings, provider_api_key="mock-key")
            main.orchestrator.registry.provider = MockProvider()
            response = self.client.post("/v1/chat/stream", headers=self.headers, json={"message": "سلام"})
            self.assertEqual(response.status_code, 200)
            self.assertIn('"type": "start"', response.text)
            self.assertIn('"type": "delta"', response.text)
            self.assertIn('"type": "done"', response.text)
            self.assertIn("سلام ", response.text)
            self.assertIn("دنیا", response.text)
        finally:
            main.settings = old_settings
            main.orchestrator.registry.provider = old_provider


    def test_oidc_subjects_are_isolated_between_users(self):
        class FakeVerifier:
            async def verify(self, token):
                if token not in {"alice-token", "bob-token"}:
                    from fastapi import HTTPException
                    raise HTTPException(status_code=401, detail="Invalid access token")
                return token.removesuffix("-token")
        old_settings, old_verifier = main.settings, main.oidc_verifier
        try:
            main.settings = replace(main.settings, auth_mode="oidc")
            main.oidc_verifier = FakeVerifier()
            main.store.append("alice", "shared-id", "user", "Alice private message")
            alice = self.client.get("/v1/conversations/shared-id/messages", headers={"Authorization": "Bearer alice-token"})
            bob = self.client.get("/v1/conversations/shared-id/messages", headers={"Authorization": "Bearer bob-token"})
            self.assertEqual(alice.status_code, 200)
            self.assertEqual(alice.json()["messages"][0]["content"], "Alice private message")
            self.assertEqual(bob.status_code, 200)
            self.assertEqual(bob.json()["messages"], [])
        finally:
            main.settings, main.oidc_verifier = old_settings, old_verifier

    def test_oidc_rejects_unknown_token(self):
        class FakeVerifier:
            async def verify(self, token):
                from fastapi import HTTPException
                raise HTTPException(status_code=401, detail="Invalid access token")
        old_settings, old_verifier = main.settings, main.oidc_verifier
        try:
            main.settings = replace(main.settings, auth_mode="oidc")
            main.oidc_verifier = FakeVerifier()
            response = self.client.get("/v1/models", headers={"Authorization": "Bearer forged"})
            self.assertEqual(response.status_code, 401)
        finally:
            main.settings, main.oidc_verifier = old_settings, old_verifier


    def test_stream_usage_is_persisted_and_cost_is_reported(self):
        from pes_ai.providers import ProviderUsage
        class UsageProvider:
            name = "usage-provider"
            async def complete(self, messages, model, max_tokens):
                raise AssertionError("stream route should not call complete")
            async def stream(self, messages, model, max_tokens):
                yield "response"
                yield ProviderUsage(50, 10)
        old_settings = main.settings
        old_orchestrator_settings = main.orchestrator.settings
        old_provider = main.orchestrator.registry.provider
        try:
            configured = replace(main.settings, provider_api_key="mock-key", model_prices={main.settings.default_model: {"input_per_1m": 2.0, "output_per_1m": 3.0}})
            main.settings = configured
            main.orchestrator.settings = configured
            main.orchestrator.registry.provider = UsageProvider()
            response = self.client.post("/v1/chat/stream", headers=self.headers, json={"message": "usage test", "conversation_id": "usage-c1"})
            self.assertEqual(response.status_code, 200)
            self.assertIn('"usage_available": true', response.text)
            self.assertIn('"input_tokens": 50', response.text)
            self.assertIn('"output_tokens": 10', response.text)
            self.assertIn('"cost_usd_estimate": 0.00013', response.text)
            owner = token_fingerprint("test-user-token")
            assistant = [m for m in main.store.history(owner, "usage-c1") if m["role"] == "assistant"]
            self.assertEqual(len(assistant), 1)
            self.assertEqual((assistant[0]["input_tokens"], assistant[0]["output_tokens"]), (50, 10))
        finally:
            main.settings = old_settings
            main.orchestrator.settings = old_orchestrator_settings
            main.orchestrator.registry.provider = old_provider


    def test_models_endpoint_exposes_only_configured_allow_list(self):
        old_settings = main.settings
        try:
            main.settings = replace(main.settings, allowed_models=(main.settings.default_model, "safe-reasoning-model"))
            response = self.client.get("/v1/models", headers=self.headers)
            self.assertEqual(response.status_code, 200)
            self.assertEqual([item["id"] for item in response.json()["models"]], [main.settings.default_model, "safe-reasoning-model"])
        finally:
            main.settings = old_settings


    def test_stream_retry_with_same_client_id_does_not_duplicate_user_turn(self):
        class RetryProvider:
            name = "retry-provider"
            calls = 0
            last_messages = []
            async def complete(self, messages, model, max_tokens):
                raise AssertionError("stream route should not call complete")
            async def stream(self, messages, model, max_tokens):
                self.calls += 1
                self.last_messages = messages
                if self.calls == 1:
                    yield "partial"
                    raise RuntimeError("temporary provider interruption")
                yield "complete"
        old_settings = main.settings
        old_provider = main.orchestrator.registry.provider
        try:
            main.settings = replace(main.settings, provider_api_key="mock-key")
            provider = RetryProvider()
            main.orchestrator.registry.provider = provider
            payload = {"message": "retry exactly once", "conversation_id": "retry-c1", "client_message_id": "client-retry-1"}
            first = self.client.post("/v1/chat/stream", headers=self.headers, json=payload)
            self.assertIn('"type": "error"', first.text)
            second = self.client.post("/v1/chat/stream", headers=self.headers, json=payload)
            self.assertIn('"type": "done"', second.text)
            user_turns = [item for item in provider.last_messages if item["role"] == "user"]
            self.assertEqual(len(user_turns), 1)
            owner = token_fingerprint("test-user-token")
            history = main.store.history(owner, "retry-c1")
            self.assertEqual([item["role"] for item in history].count("user"), 1)
            self.assertEqual([item["role"] for item in history].count("assistant"), 1)
        finally:
            main.settings = old_settings
            main.orchestrator.registry.provider = old_provider


    def test_completed_stream_retry_returns_cached_assistant_without_second_provider_call(self):
        class CountingProvider:
            name = "counting-provider"
            calls = 0
            async def complete(self, messages, model, max_tokens):
                raise AssertionError("stream route should not call complete")
            async def stream(self, messages, model, max_tokens):
                self.calls += 1
                yield "once-only answer"
        old_settings = main.settings
        old_provider = main.orchestrator.registry.provider
        try:
            main.settings = replace(main.settings, provider_api_key="mock-key")
            provider = CountingProvider()
            main.orchestrator.registry.provider = provider
            payload = {"message": "idempotent", "conversation_id": "cached-c1", "client_message_id": "client-cached-1"}
            first = self.client.post("/v1/chat/stream", headers=self.headers, json=payload)
            main.settings = replace(main.settings, provider_api_key="")
            second = self.client.post("/v1/chat/stream", headers=self.headers, json=payload)
            self.assertIn('"type": "done"', first.text)
            self.assertIn('"type": "done"', second.text)
            self.assertEqual(provider.calls, 1)
            conflict = self.client.post("/v1/chat/stream", headers=self.headers, json={**payload, "message": "different content"})
            self.assertEqual(conflict.status_code, 409)
            owner = token_fingerprint("test-user-token")
            history = main.store.history(owner, "cached-c1")
            self.assertEqual([item["role"] for item in history].count("user"), 1)
            self.assertEqual([item["role"] for item in history].count("assistant"), 1)
        finally:
            main.settings = old_settings
            main.orchestrator.registry.provider = old_provider


    def test_unknown_interaction_mode_is_rejected_by_request_schema(self):
        response = self.client.post("/v1/chat/stream", headers=self.headers, json={"message": "hello", "mode": "root"})
        self.assertEqual(response.status_code, 422)

if __name__ == "__main__":
    unittest.main()

    def test_models_endpoint_reports_actual_provider_route(self):
        class SecondaryProvider:
            name = "secondary-provider"
            api_key = "configured-only-in-test"
            async def complete(self, messages, model, max_tokens):
                raise AssertionError("models endpoint must not call provider")
            async def stream(self, messages, model, max_tokens):
                raise AssertionError("models endpoint must not call provider")
        registry = main.orchestrator.registry
        old_providers = registry.providers
        old_routes = registry.model_provider_routes
        old_settings = main.settings
        try:
            secondary = SecondaryProvider()
            registry.providers = {registry.provider.name: registry.provider, secondary.name: secondary}
            registry.model_provider_routes = {main.settings.default_model: secondary.name}
            response = self.client.get("/v1/models", headers=self.headers)
            self.assertEqual(response.status_code, 200)
            self.assertEqual(response.json()["models"][0]["provider"], "secondary-provider")
        finally:
            registry.providers = old_providers
            registry.model_provider_routes = old_routes
            main.settings = old_settings

    def test_secondary_provider_can_be_used_without_primary_api_key(self):
        from pes_ai.providers import ProviderReply
        class SecondaryProvider:
            name = "secondary-provider"
            api_key = "configured-only-in-test"
            calls = 0
            async def complete(self, messages, model, max_tokens):
                self.calls += 1
                return ProviderReply("secondary answer", model)
            async def stream(self, messages, model, max_tokens):
                yield "secondary answer"
        registry = main.orchestrator.registry
        old_providers = registry.providers
        old_routes = registry.model_provider_routes
        old_settings = main.settings
        old_orchestrator_settings = main.orchestrator.settings
        try:
            secondary = SecondaryProvider()
            registry.providers = {registry.provider.name: registry.provider, secondary.name: secondary}
            registry.model_provider_routes = {main.settings.default_model: secondary.name}
            configured = replace(main.settings, provider_api_key="")
            main.settings = configured
            main.orchestrator.settings = configured
            response = self.client.post("/v1/chat", headers=self.headers, json={"message": "route to secondary"})
            self.assertEqual(response.status_code, 200)
            self.assertEqual(response.json()["provider"], "secondary-provider")
            self.assertEqual(response.json()["content"], "secondary answer")
            self.assertEqual(secondary.calls, 1)
        finally:
            registry.providers = old_providers
            registry.model_provider_routes = old_routes
            main.settings = old_settings
            main.orchestrator.settings = old_orchestrator_settings


    def test_memory_candidates_are_untrusted_and_require_approval(self):
        from pes_ai.providers import ProviderReply

        class ExtractionProvider:
            name = "memory-test-provider"
            source_id = ""
            async def complete(self, messages, model, max_tokens):
                import json
                return ProviderReply(json.dumps({"candidates": [
                    {"category": "goal", "content": "Wants to become a professional programmer", "confidence": 0.91, "sensitivity": "non_sensitive", "source_message_ids": [self.source_id]},
                    {"category": "experience", "content": "Has a medical diagnosis", "confidence": 0.99, "sensitivity": "sensitive", "source_message_ids": ["m2"]},
                    {"category": "project", "content": "Unsupported source", "confidence": 0.8, "sensitivity": "non_sensitive", "source_message_ids": ["forged-id"]}
                ]}), model)
            async def stream(self, messages, model, max_tokens):
                raise AssertionError("memory extraction uses complete")

        old_settings = main.settings
        old_provider = main.orchestrator.registry.provider
        try:
            main.settings = replace(main.settings, provider_api_key="mock-key")
            from pes_ai.security import token_fingerprint
            owner = token_fingerprint("test-user-token")
            m1 = main.store.append(owner, "memory-c1", "user", "I want to become a professional programmer.")
            main.store.append(owner, "memory-c1", "assistant", "You mentioned a medical diagnosis.")
            provider = ExtractionProvider()
            provider.source_id = m1
            main.orchestrator.registry.provider = provider
            response = self.client.post("/v1/memory/candidates", headers=self.headers, json={
                "conversation_id": "memory-c1"
            })
            self.assertEqual(response.status_code, 200)
            body = response.json()
            self.assertEqual(len(body["candidates"]), 1)
            self.assertEqual(body["candidates"][0]["status"], "candidate")
            self.assertEqual(body["candidates"][0]["source_message_ids"], [m1])
            self.assertTrue(body["requires_user_approval"])
            self.assertFalse(body["stored"])
            forged = self.client.post("/v1/memory/candidates", headers=self.headers, json={
                "conversation_id": "memory-c1", "source_message_ids": ["forged-source"]
            })
            self.assertEqual(forged.status_code, 404)
        finally:
            main.settings = old_settings
            main.orchestrator.registry.provider = old_provider

    def test_memory_candidates_require_authentication(self):
        response = self.client.post("/v1/memory/candidates", json={"conversation_id": "memory-c2"})
        self.assertEqual(response.status_code, 401)

    def test_memory_candidates_reject_duplicate_source_ids(self):
        from pes_ai.security import token_fingerprint
        owner = token_fingerprint("test-user-token")
        main.store.append(owner, "memory-c3", "user", "first")
        source_id = main.store.history(owner, "memory-c3")[0]["id"]
        response = self.client.post("/v1/memory/candidates", headers=self.headers, json={
            "conversation_id": "memory-c3", "source_message_ids": [source_id, source_id]
        })
        self.assertEqual(response.status_code, 422)
