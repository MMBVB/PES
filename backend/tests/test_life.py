from __future__ import annotations

import os
import tempfile
import unittest

from pes_ai.life import LIFE_KINDS, LifeRecordError, LifeStore


class LifeStoreTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.store = LifeStore(os.path.join(self.temp.name, "life.sqlite3"))

    def tearDown(self):
        self.temp.cleanup()

    def test_round_trip_and_update_preserves_creation_time(self):
        first = self.store.save("alice", "task", {"title": "Read", "status": "todo"}, "task-1")
        updated = self.store.save("alice", "task", {"title": "Read book", "status": "done"}, "task-1")
        self.assertEqual(first["created_at"], updated["created_at"])
        self.assertEqual(updated["data"]["title"], "Read book")
        self.assertNotEqual(first["updated_at"], "") 

    def test_owner_isolation_for_get_list_and_delete(self):
        self.store.save("alice", "goal", {"title": "Finish course"}, "goal-1")
        self.assertIsNone(self.store.get("bob", "goal", "goal-1"))
        self.assertEqual(self.store.list("bob", "goal"), [])
        self.assertFalse(self.store.delete("bob", "goal", "goal-1"))
        self.assertIsNotNone(self.store.get("alice", "goal", "goal-1"))

    def test_record_kinds_cover_p5_entities(self):
        self.assertEqual(LIFE_KINDS, {"area", "goal", "task", "event", "habit", "check_in"})
        for kind in LIFE_KINDS:
            saved = self.store.save("owner", kind, {"title": kind})
            self.assertEqual(saved["kind"], kind)

    def test_delete_is_owner_scoped_and_idempotent(self):
        self.store.save("alice", "event", {"title": "Exam"}, "event-1")
        self.assertFalse(self.store.delete("alice", "event", "missing"))
        self.assertTrue(self.store.delete("alice", "event", "event-1"))
        self.assertFalse(self.store.delete("alice", "event", "event-1"))

    def test_rejects_invalid_kind_owner_payload_and_pagination(self):
        with self.assertRaises(LifeRecordError):
            self.store.save("alice", "unknown", {"title": "x"})
        with self.assertRaises(LifeRecordError):
            self.store.list("", "task")
        with self.assertRaises(LifeRecordError):
            self.store.save("alice", "task", ["not", "an", "object"])
        with self.assertRaises(LifeRecordError):
            self.store.list("alice", "task", limit=201)

    def test_pagination_is_bounded_and_stable(self):
        for number in range(5):
            self.store.save("alice", "habit", {"title": str(number)}, f"h-{number}")
        page = self.store.list("alice", "habit", limit=2, offset=0)
        self.assertEqual(len(page), 2)
        self.assertEqual(len(self.store.list("alice", "habit", limit=2, offset=4)), 1)


if __name__ == "__main__":
    unittest.main()
