"""Owner-scoped SQLite persistence primitives for P5 Life OS.

This module deliberately uses only the Python standard library. Every read,
update and delete is scoped by the authenticated owner, never by record ID alone.
"""
from __future__ import annotations

import json
import sqlite3
import uuid
from contextlib import contextmanager
from datetime import datetime, timezone
from typing import Any, Iterable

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
            cursor = db.execute(
                "DELETE FROM life_records WHERE owner=? AND kind=? AND id=?",
                (owner, kind, record_id),
            )
        return cursor.rowcount == 1

    @staticmethod
    def _decode(row: sqlite3.Row) -> dict[str, Any]:
        return {"id": row["id"], "kind": row["kind"], "data": json.loads(row["payload"]),
                "created_at": row["created_at"], "updated_at": row["updated_at"]}
