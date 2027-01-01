"""Owner-scoped SQLite persistence primitives for P5 Life OS.

This module deliberately uses only the Python standard library. Every read,
update and delete is scoped by the authenticated owner, never by record ID alone.
"""
from __future__ import annotations

import json
import sqlite3
import uuid
from contextlib import contextmanager
from datetime import date, datetime, timezone
import re
from typing import Any

LIFE_KINDS = frozenset({"area", "goal", "task", "event", "habit", "check_in"})


class LifeRecordError(ValueError):
    """Invalid Life OS record or unsupported entity kind."""


class LifeStore:
    def __init__(self, path: str):
        self.path = path
        with self._connect() as db:
            db.execute("""
                CREATE TABLE IF NOT EXISTS life_records (
                    id TEXT NOT NULL, owner TEXT NOT NULL, kind TEXT NOT NULL,
                    payload TEXT NOT NULL, created_at TEXT NOT NULL, updated_at TEXT NOT NULL,
                    PRIMARY KEY(owner, kind, id)
                )
            """)
            # Migrate the early P5 prototype's globally unique ID primary key.
            info = db.execute("PRAGMA table_info(life_records)").fetchall()
            primary_key = [row["name"] for row in sorted(info, key=lambda row: row["pk"]) if row["pk"]]
            if primary_key != ["owner", "kind", "id"]:
                db.execute("ALTER TABLE life_records RENAME TO life_records_legacy")
                db.execute("""CREATE TABLE life_records (
                    id TEXT NOT NULL, owner TEXT NOT NULL, kind TEXT NOT NULL,
                    payload TEXT NOT NULL, created_at TEXT NOT NULL, updated_at TEXT NOT NULL,
                    PRIMARY KEY(owner, kind, id))""")
                db.execute("""INSERT OR REPLACE INTO life_records(id, owner, kind, payload, created_at, updated_at)
                    SELECT id, owner, kind, payload, created_at, updated_at FROM life_records_legacy""")
                db.execute("DROP TABLE life_records_legacy")
            db.execute("CREATE INDEX IF NOT EXISTS idx_life_owner_kind_updated ON life_records(owner, kind, updated_at DESC)")
            db.execute("CREATE INDEX IF NOT EXISTS idx_life_owner_kind_id ON life_records(owner, kind, id)")

    @contextmanager
    def _connect(self):
        db = sqlite3.connect(self.path, timeout=10)
        db.row_factory = sqlite3.Row
        try:
            yield db
            db.commit()
        except Exception:
            db.rollback()
            raise
        finally:
            db.close()

    @staticmethod
    def _kind(kind: str) -> str:
        if kind not in LIFE_KINDS:
            raise LifeRecordError("unsupported_life_record_kind")
        return kind

    @staticmethod
    def _owner(owner: str) -> str:
        if not isinstance(owner, str) or not owner.strip() or len(owner) > 256:
            raise LifeRecordError("invalid_owner")
        return owner

    @staticmethod
    def _payload(payload: dict[str, Any]) -> str:
        if not isinstance(payload, dict):
            raise LifeRecordError("life_record_must_be_object")
        if len(payload) > 64:
            raise LifeRecordError("life_record_has_too_many_fields")
        try:
            encoded = json.dumps(payload, ensure_ascii=False, separators=(",", ":"), allow_nan=False)
        except (TypeError, ValueError) as exc:
            raise LifeRecordError("life_record_is_not_json_serializable") from exc
        if len(encoded) > 16_384:
            raise LifeRecordError("life_record_too_large")
        return encoded

    @staticmethod
    def _instant(value: Any, field: str) -> datetime:
        if not isinstance(value, str):
            raise LifeRecordError("invalid_" + field)
        try:
            parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
        except ValueError as exc:
            raise LifeRecordError("invalid_" + field) from exc
        if parsed.tzinfo is None or parsed.utcoffset() is None:
            raise LifeRecordError("timezone_required_" + field)
        return parsed

    @staticmethod
    def _date(value: Any, field: str) -> date:
        if not isinstance(value, str):
            raise LifeRecordError("invalid_" + field)
        try:
            return date.fromisoformat(value)
        except ValueError as exc:
            raise LifeRecordError("invalid_" + field) from exc

    def _validate_payload(self, db: sqlite3.Connection, owner: str, kind: str,
                          payload: dict[str, Any]) -> None:
        schemas = {
            "area": ({"title"}, {"title", "description", "color_key", "status"}),
            "goal": ({"area_id", "title"}, {"area_id", "title", "description", "target_date", "status"}),
            "task": ({"title"}, {"area_id", "goal_id", "title", "notes", "due_date", "status", "priority", "completed_at"}),
            "event": ({"title", "start_at"}, {"title", "description", "start_at", "end_at", "area_id"}),
            "habit": ({"title", "active_from"}, {"area_id", "title", "description", "frequency", "weekdays", "active_from", "active_until", "archived"}),
            "check_in": ({"habit_id", "date", "value"}, {"habit_id", "date", "value", "note"}),
        }
        required, allowed = schemas[kind]
        if set(payload) - allowed:
            raise LifeRecordError("unknown_life_record_field")
        if required - set(payload):
            raise LifeRecordError("missing_life_record_field")

        limits = {
            "title": 160, "description": 2_000, "notes": 4_000,
            "note": 1_000, "color_key": 32,
            "area_id": 80, "goal_id": 80, "habit_id": 80,
        }
        for field, maximum in limits.items():
            if field not in payload or payload[field] is None:
                continue
            value = payload[field]
            if not isinstance(value, str) or len(value) > maximum:
                raise LifeRecordError("invalid_" + field)
            if field in {"title", "area_id", "goal_id", "habit_id"} and not value.strip():
                raise LifeRecordError("invalid_" + field)
        if "title" in payload and (not isinstance(payload["title"], str) or not payload["title"].strip()):
            raise LifeRecordError("invalid_title")
        if "color_key" in payload and payload["color_key"] is not None:
            if not re.fullmatch(r"[a-z0-9_-]{1,32}", payload["color_key"]):
                raise LifeRecordError("invalid_color_key")

        enum_fields = {
            "area": ("status", {"ACTIVE", "PAUSED", "ARCHIVED"}, "ACTIVE"),
            "goal": ("status", {"ACTIVE", "COMPLETED", "PAUSED", "ARCHIVED"}, "ACTIVE"),
            "task": ("status", {"TODO", "IN_PROGRESS", "DONE", "CANCELLED"}, "TODO"),
            "task_priority": ("priority", {"LOW", "NORMAL", "HIGH", "URGENT"}, "NORMAL"),
            "habit": ("frequency", {"DAILY", "WEEKLY", "CUSTOM"}, "DAILY"),
            "check_in": ("value", {"COMPLETED", "SKIPPED", "MISSED"}, None),
        }
        if kind in {"area", "goal", "task", "habit", "check_in"}:
            fields = [kind]
            if kind == "task":
                fields.append("task_priority")
            for schema_name in fields:
                field, choices, default = enum_fields[schema_name]
                value = payload.get(field, default)
                if not isinstance(value, str) or value not in choices:
                    raise LifeRecordError("invalid_" + field)

        for field in ("target_date", "due_date", "date", "active_from", "active_until"):
            if field in payload and payload[field] is not None:
                self._date(payload[field], field)
        instants = {}
        for field in ("start_at", "end_at", "completed_at"):
            if field in payload and payload[field] is not None:
                instants[field] = self._instant(payload[field], field)

        def require_parent(parent_kind: str, parent_id: Any) -> dict[str, Any]:
            if not isinstance(parent_id, str) or not parent_id.strip():
                raise LifeRecordError("invalid_" + parent_kind + "_reference")
            row = db.execute(
                "SELECT payload FROM life_records WHERE owner=? AND kind=? AND id=?",
                (owner, parent_kind, parent_id),
            ).fetchone()
            if row is None:
                raise LifeRecordError("missing_" + parent_kind + "_reference")
            return json.loads(row["payload"])

        if kind == "goal":
            require_parent("area", payload["area_id"])
        elif kind == "task":
            if payload.get("area_id") is not None:
                require_parent("area", payload["area_id"])
            if payload.get("goal_id") is not None:
                goal = require_parent("goal", payload["goal_id"])
                if payload.get("area_id") is not None and goal.get("area_id") != payload["area_id"]:
                    raise LifeRecordError("task_goal_area_mismatch")
            done = payload.get("status", "TODO") == "DONE"
            if done != (payload.get("completed_at") is not None):
                raise LifeRecordError("task_completion_timestamp_mismatch")
        elif kind == "event":
            if payload.get("area_id") is not None:
                require_parent("area", payload["area_id"])
            if "end_at" in instants and instants["end_at"] < instants["start_at"]:
                raise LifeRecordError("event_end_before_start")
        elif kind == "habit":
            if payload.get("area_id") is not None:
                require_parent("area", payload["area_id"])
            frequency = payload.get("frequency", "DAILY")
            weekdays = payload.get("weekdays", [])
            if not isinstance(weekdays, list) or any(isinstance(day, bool) or not isinstance(day, int) or day not in range(1, 8) for day in weekdays):
                raise LifeRecordError("invalid_weekdays")
            if len(set(weekdays)) != len(weekdays):
                raise LifeRecordError("duplicate_weekdays")
            if (frequency == "CUSTOM") != bool(weekdays):
                raise LifeRecordError("custom_weekdays_required")
            if payload.get("active_until") is not None and self._date(payload["active_until"], "active_until") < self._date(payload["active_from"], "active_from"):
                raise LifeRecordError("habit_end_before_start")
            if "archived" in payload and not isinstance(payload["archived"], bool):
                raise LifeRecordError("invalid_archived")
        elif kind == "check_in":
            require_parent("habit", payload["habit_id"])

    def save(self, owner: str, kind: str, payload: dict[str, Any], record_id: str | None = None) -> dict[str, Any]:
        owner = self._owner(owner)
        kind = self._kind(kind)
        encoded = self._payload(payload)
        record_id = record_id or str(uuid.uuid4())
        if not isinstance(record_id, str) or not record_id.strip() or len(record_id) > 80:
            raise LifeRecordError("invalid_life_record_id")
        now = datetime.now(timezone.utc).isoformat()
        with self._connect() as db:
            db.execute("BEGIN IMMEDIATE")
            self._validate_payload(db, owner, kind, payload)
            existing = db.execute(
                "SELECT created_at FROM life_records WHERE owner=? AND kind=? AND id=?",
                (owner, kind, record_id),
            ).fetchone()
            created_at = existing["created_at"] if existing else now
            db.execute("""
                INSERT INTO life_records(id, owner, kind, payload, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(owner, kind, id) DO UPDATE SET
                    payload=excluded.payload, updated_at=excluded.updated_at
            """, (record_id, owner, kind, encoded, created_at, now))
        return {"id": record_id, "kind": kind, "data": json.loads(encoded),
                "created_at": created_at, "updated_at": now}

    def get(self, owner: str, kind: str, record_id: str) -> dict[str, Any] | None:
        owner, kind = self._owner(owner), self._kind(kind)
        with self._connect() as db:
            row = db.execute(
                "SELECT id, kind, payload, created_at, updated_at FROM life_records "
                "WHERE owner=? AND kind=? AND id=?", (owner, kind, record_id),
            ).fetchone()
        return self._decode(row) if row else None

    def list(self, owner: str, kind: str, *, limit: int = 100, offset: int = 0) -> list[dict[str, Any]]:
        owner, kind = self._owner(owner), self._kind(kind)
        if isinstance(limit, bool) or not 1 <= limit <= 200 or isinstance(offset, bool) or not 0 <= offset <= 100_000:
            raise LifeRecordError("invalid_life_record_pagination")
        with self._connect() as db:
            rows = db.execute(
                "SELECT id, kind, payload, created_at, updated_at FROM life_records "
                "WHERE owner=? AND kind=? ORDER BY updated_at DESC, id LIMIT ? OFFSET ?",
                (owner, kind, limit, offset),
            ).fetchall()
        return [self._decode(row) for row in rows]

    def delete(self, owner: str, kind: str, record_id: str) -> bool:
        owner, kind = self._owner(owner), self._kind(kind)
        with self._connect() as db:
            db.execute("BEGIN IMMEDIATE")
            existing = db.execute(
                "SELECT id FROM life_records WHERE owner=? AND kind=? AND id=?",
                (owner, kind, record_id),
            ).fetchone()
            if existing is None:
                return False

            references = {
                "area": (("goal", "area_id"), ("task", "area_id"), ("event", "area_id"), ("habit", "area_id")),
                "goal": (("task", "goal_id"),),
            }
            for child_kind, field in references.get(kind, ()):
                rows = db.execute(
                    "SELECT payload FROM life_records WHERE owner=? AND kind=?",
                    (owner, child_kind),
                ).fetchall()
                if any(json.loads(row["payload"]).get(field) == record_id for row in rows):
                    raise LifeRecordError(kind + "_is_in_use")

            # A habit owns its check-in history; deleting the habit removes only
            # that owner's check-ins in the same transaction.
            if kind == "habit":
                rows = db.execute(
                    "SELECT id, payload FROM life_records WHERE owner=? AND kind='check_in'",
                    (owner,),
                ).fetchall()
                check_ids = [row["id"] for row in rows if json.loads(row["payload"]).get("habit_id") == record_id]
                for check_id in check_ids:
                    db.execute(
                        "DELETE FROM life_records WHERE owner=? AND kind='check_in' AND id=?",
                        (owner, check_id),
                    )

            db.execute(
                "DELETE FROM life_records WHERE owner=? AND kind=? AND id=?",
                (owner, kind, record_id),
            )
        return True

    @staticmethod
    def _decode(row: sqlite3.Row) -> dict[str, Any]:
        return {"id": row["id"], "kind": row["kind"], "data": json.loads(row["payload"]),
                "created_at": row["created_at"], "updated_at": row["updated_at"]}
