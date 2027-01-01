from __future__ import annotations

import os
import tempfile
import unittest
from datetime import datetime, timezone

from pes_ai.life import LIFE_KINDS, LifeRecordError, LifeStore


class LifeStoreTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.store = LifeStore(os.path.join(self.temp.name, "life.sqlite3"))
        self.now = datetime.now(timezone.utc).isoformat()

    def tearDown(self):
        self.temp.cleanup()

    def create_area(self, owner="alice"):
        return self.store.save(owner, "area", {"title": "Study"}, "area-1")

    def test_round_trip_and_update_preserves_creation_time(self):
        first = self.store.save("alice", "task", {"title": "Read", "status": "TODO"}, "task-1")
        updated = self.store.save("alice", "task", {
            "title": "Read book", "status": "DONE", "completed_at": self.now
        }, "task-1")
        self.assertEqual(first["created_at"], updated["created_at"])
        self.assertEqual(updated["data"]["title"], "Read book")
        self.assertEqual(updated["data"]["status"], "DONE")
        self.assertNotEqual(first["updated_at"], "")

    def test_owner_isolation_for_get_list_and_delete(self):
        self.create_area()
        self.store.save("alice", "goal", {"area_id": "area-1", "title": "Finish course"}, "goal-1")
        self.assertIsNone(self.store.get("bob", "goal", "goal-1"))
        self.assertEqual(self.store.list("bob", "goal"), [])
        self.assertFalse(self.store.delete("bob", "goal", "goal-1"))
        self.assertIsNotNone(self.store.get("alice", "goal", "goal-1"))

    def test_record_kinds_cover_all_six_validated_entities(self):
        self.assertEqual(LIFE_KINDS, {"area", "goal", "task", "event", "habit", "check_in"})
        self.create_area("owner")
        self.store.save("owner", "goal", {"area_id": "area-1", "title": "Goal"}, "goal-1")
        self.store.save("owner", "task", {"title": "Task"}, "task-1")
        self.store.save("owner", "event", {"title": "Exam", "start_at": self.now}, "event-1")
        self.store.save("owner", "habit", {"title": "Walk", "active_from": "2027-01-01"}, "habit-1")
        self.store.save("owner", "check_in", {
            "habit_id": "habit-1", "date": "2027-01-01", "value": "COMPLETED"
        }, "check-1")
        self.assertEqual({x["kind"] for kind in LIFE_KINDS for x in self.store.list("owner", kind)}, LIFE_KINDS)

    def test_delete_is_owner_scoped_and_idempotent(self):
        self.store.save("alice", "event", {"title": "Exam", "start_at": self.now}, "event-1")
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

    def test_rejects_orphan_references_unknown_fields_and_invalid_status(self):
        with self.assertRaisesRegex(LifeRecordError, "missing_area_reference"):
            self.store.save("alice", "goal", {"area_id": "missing", "title": "Goal"})
        with self.assertRaisesRegex(LifeRecordError, "unknown_life_record_field"):
            self.store.save("alice", "task", {"title": "Task", "owner": "forged"})
        with self.assertRaisesRegex(LifeRecordError, "invalid_status"):
            self.store.save("alice", "task", {"title": "Task", "status": "MAGIC"})

    def test_rejects_invalid_task_completion_and_event_time_order(self):
        with self.assertRaisesRegex(LifeRecordError, "task_completion_timestamp_mismatch"):
            self.store.save("alice", "task", {"title": "Task", "status": "DONE"})
        with self.assertRaisesRegex(LifeRecordError, "event_end_before_start"):
            self.store.save("alice", "event", {
                "title": "Event", "start_at": "2027-01-02T10:00:00+00:00",
                "end_at": "2027-01-02T09:00:00+00:00"
            })

    def test_custom_habit_requires_unique_iso_weekdays(self):
        with self.assertRaisesRegex(LifeRecordError, "custom_weekdays_required"):
            self.store.save("alice", "habit", {
                "title": "Exercise", "active_from": "2027-01-01", "frequency": "CUSTOM"
            })
        with self.assertRaisesRegex(LifeRecordError, "duplicate_weekdays"):
            self.store.save("alice", "habit", {
                "title": "Exercise", "active_from": "2027-01-01",
                "frequency": "CUSTOM", "weekdays": [1, 1]
            })

    def test_pagination_is_bounded_and_stable(self):
        for number in range(5):
            self.store.save("alice", "habit", {
                "title": str(number), "active_from": "2027-01-01"
            }, f"h-{number}")
        page = self.store.list("alice", "habit", limit=2, offset=0)
        self.assertEqual(len(page), 2)
        self.assertEqual(len(self.store.list("alice", "habit", limit=2, offset=4)), 1)

    def test_parent_deletion_is_blocked_while_children_exist(self):
        self.create_area()
        self.store.save("alice", "goal", {"area_id": "area-1", "title": "Goal"}, "goal-1")
        self.store.save("alice", "task", {"goal_id": "goal-1", "title": "Task"}, "task-1")
        with self.assertRaisesRegex(LifeRecordError, "area_is_in_use"):
            self.store.delete("alice", "area", "area-1")
        with self.assertRaisesRegex(LifeRecordError, "goal_is_in_use"):
            self.store.delete("alice", "goal", "goal-1")
        self.assertTrue(self.store.delete("alice", "task", "task-1"))
        self.assertTrue(self.store.delete("alice", "goal", "goal-1"))
        self.assertTrue(self.store.delete("alice", "area", "area-1"))

    def test_deleting_habit_cascades_only_its_checkins(self):
        self.store.save("alice", "habit", {"title": "Walk", "active_from": "2027-01-01"}, "habit-1")
        self.store.save("alice", "habit", {"title": "Read", "active_from": "2027-01-01"}, "habit-2")
        self.store.save("alice", "check_in", {
            "habit_id": "habit-1", "date": "2027-01-01", "value": "COMPLETED"
        }, "check-1")
        self.store.save("alice", "check_in", {
            "habit_id": "habit-2", "date": "2027-01-01", "value": "COMPLETED"
        }, "check-2")
        self.assertTrue(self.store.delete("alice", "habit", "habit-1"))
        self.assertIsNone(self.store.get("alice", "check_in", "check-1"))
        self.assertIsNotNone(self.store.get("alice", "check_in", "check-2"))


if __name__ == "__main__":
    unittest.main()
