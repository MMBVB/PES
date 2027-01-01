from __future__ import annotations

import os
import tempfile
import unittest
from dataclasses import replace

_TMP = tempfile.TemporaryDirectory()
os.environ["PES_DATABASE_PATH"] = os.path.join(_TMP.name, "life-api.sqlite3")
os.environ["PES_API_TOKENS"] = "alice-token,bob-token"
os.environ["PES_PROVIDER_API_KEY"] = ""
os.environ["PES_ENV"] = "test"
os.environ["PES_AUTH_MODE"] = "static_test"

from fastapi.testclient import TestClient
from pes_ai import main
from pes_ai.security import SlidingWindowLimiter


class LifeApiTests(unittest.TestCase):
    def setUp(self):
        self.old_settings = main.settings
        self.old_life_store = main.life_store
        self.temp = tempfile.TemporaryDirectory()
        from pes_ai.life import LifeStore
        main.life_store = LifeStore(os.path.join(self.temp.name, "life-api.sqlite3"))
        main.settings = replace(main.settings, auth_mode="static_test", api_tokens=("alice-token", "bob-token"))
        main.limiter = SlidingWindowLimiter(100)
        self.client = TestClient(main.app)
        self.alice = {"Authorization": "Bearer alice-token"}
        self.bob = {"Authorization": "Bearer bob-token"}

    def tearDown(self):
        self.client.close()
        main.settings = self.old_settings
        main.life_store = self.old_life_store
        self.temp.cleanup()

    def test_create_list_update_get_and_delete(self):
        created = self.client.post("/v1/life/task", headers=self.alice,
                                   json={"data": {"title": "Read book", "status": "todo"}})
        self.assertEqual(created.status_code, 201)
        record = created.json()
        record_id = record["id"]
        self.assertEqual(record["data"]["title"], "Read book")

        listed = self.client.get("/v1/life/task", headers=self.alice)
        self.assertEqual(listed.status_code, 200)
        self.assertEqual([x["id"] for x in listed.json()["records"]], [record_id])

        updated = self.client.put(f"/v1/life/task/{record_id}", headers=self.alice,
                                  json={"data": {"title": "Read two chapters", "status": "in_progress"}})
        self.assertEqual(updated.status_code, 200)
        self.assertEqual(updated.json()["data"]["title"], "Read two chapters")

        fetched = self.client.get(f"/v1/life/task/{record_id}", headers=self.alice)
        self.assertEqual(fetched.status_code, 200)
        self.assertEqual(fetched.json()["data"]["status"], "in_progress")

        deleted = self.client.delete(f"/v1/life/task/{record_id}", headers=self.alice)
        self.assertEqual(deleted.status_code, 204)
        self.assertEqual(self.client.get(f"/v1/life/task/{record_id}", headers=self.alice).status_code, 404)

    def test_users_cannot_read_update_or_delete_each_others_records(self):
        created = self.client.post("/v1/life/goal", headers=self.alice,
                                   json={"data": {"title": "Private goal"}})
        record_id = created.json()["id"]
        self.assertEqual(self.client.get(f"/v1/life/goal/{record_id}", headers=self.bob).status_code, 404)
        self.assertEqual(self.client.put(f"/v1/life/goal/{record_id}", headers=self.bob,
                                         json={"data": {"title": "Hijack"}}).status_code, 404)
        self.assertEqual(self.client.delete(f"/v1/life/goal/{record_id}", headers=self.bob).status_code, 404)
        self.assertEqual(self.client.get(f"/v1/life/goal/{record_id}", headers=self.alice).status_code, 200)

    def test_all_six_p5_kinds_are_supported(self):
        for kind in ("area", "goal", "task", "event", "habit", "check_in"):
            response = self.client.post(f"/v1/life/{kind}", headers=self.alice,
                                        json={"data": {"title": kind}})
            self.assertEqual(response.status_code, 201, kind)

    def test_rejects_unknown_kind_bad_payload_and_unauthenticated_access(self):
        self.assertEqual(self.client.get("/v1/life/not-real", headers=self.alice).status_code, 422)
        self.assertEqual(self.client.post("/v1/life/task", headers=self.alice,
                                          json={"data": ["not", "an", "object"]}).status_code, 422)
        self.assertEqual(self.client.get("/v1/life/task").status_code, 401)

    def test_pagination_is_bounded(self):
        response = self.client.get("/v1/life/task?limit=201", headers=self.alice)
        self.assertEqual(response.status_code, 422)


if __name__ == "__main__":
    unittest.main()
