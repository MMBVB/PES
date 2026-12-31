from __future__ import annotations
import os
import sqlite3
import uuid
import time
from contextlib import contextmanager
from datetime import datetime, timezone


def assistant_idempotency_key(client_message_id: str | None) -> str | None:
    return f"{client_message_id}:assistant" if client_message_id else None


class ConversationStore:
    def __init__(self, path: str):
        self.path = path
        parent = os.path.dirname(path)
        if parent:
            os.makedirs(parent, exist_ok=True)
        with self._connect() as db:
            db.execute("PRAGMA journal_mode=WAL")
            db.execute("""CREATE TABLE IF NOT EXISTS messages (
                id TEXT PRIMARY KEY, owner TEXT NOT NULL, conversation_id TEXT NOT NULL,
                role TEXT NOT NULL, content TEXT NOT NULL, created_at TEXT NOT NULL,
                status TEXT NOT NULL, provider TEXT, model TEXT,
                input_tokens INTEGER, output_tokens INTEGER, client_message_id TEXT
            )""")
            columns = {row["name"] for row in db.execute("PRAGMA table_info(messages)").fetchall()}
            if "client_message_id" not in columns:
                db.execute("ALTER TABLE messages ADD COLUMN client_message_id TEXT")
            db.execute("CREATE INDEX IF NOT EXISTS idx_messages_owner_conversation ON messages(owner, conversation_id, created_at)")
            db.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_messages_client_idempotency ON messages(owner, conversation_id, client_message_id) WHERE client_message_id IS NOT NULL")
            db.execute("""CREATE TABLE IF NOT EXISTS request_claims (
                owner TEXT NOT NULL, conversation_id TEXT NOT NULL, client_message_id TEXT NOT NULL,
                lease_until REAL NOT NULL, completed INTEGER NOT NULL DEFAULT 0,
                lease_token TEXT,
                PRIMARY KEY(owner, conversation_id, client_message_id)
            )""")
            claim_columns = {row["name"] for row in db.execute("PRAGMA table_info(request_claims)").fetchall()}
            if "lease_token" not in claim_columns:
                db.execute("ALTER TABLE request_claims ADD COLUMN lease_token TEXT")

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

    def append(self, owner: str, conversation_id: str, role: str, content: str,
               status: str = "completed", provider: str | None = None, model: str | None = None,
               input_tokens: int | None = None, output_tokens: int | None = None,
               client_message_id: str | None = None) -> str:
        message_id = str(uuid.uuid4())
        with self._connect() as db:
            cursor = db.execute("""INSERT OR IGNORE INTO messages
                (id, owner, conversation_id, role, content, created_at, status, provider, model,
                 input_tokens, output_tokens, client_message_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", (
                message_id, owner, conversation_id, role, content,
                datetime.now(timezone.utc).isoformat(), status, provider, model,
                input_tokens, output_tokens, client_message_id,
            ))
            if cursor.rowcount == 0 and client_message_id is not None:
                existing = db.execute("""SELECT id, role, content FROM messages
                    WHERE owner=? AND conversation_id=? AND client_message_id=?""",
                    (owner, conversation_id, client_message_id)).fetchone()
                if existing is None or existing["role"] != role or existing["content"] != content:
                    raise ValueError("client_message_id_conflict")
                return existing["id"]
        return message_id

    def history(self, owner: str, conversation_id: str, limit: int = 40) -> list[dict]:
        with self._connect() as db:
            rows = db.execute("""SELECT id, conversation_id, role, content, created_at,
                status, provider, model, input_tokens, output_tokens, client_message_id FROM messages
                WHERE owner=? AND conversation_id=? AND status='completed'
                ORDER BY created_at DESC LIMIT ?""", (owner, conversation_id, limit)).fetchall()
        return [dict(row) for row in reversed(rows)]

    def get_by_client_message_id(self, owner: str, conversation_id: str, client_message_id: str) -> dict | None:
        with self._connect() as db:
            row = db.execute("""SELECT id, conversation_id, role, content, created_at, status,
                provider, model, input_tokens, output_tokens, client_message_id
                FROM messages WHERE owner=? AND conversation_id=? AND client_message_id=?""",
                (owner, conversation_id, client_message_id)).fetchone()
        return dict(row) if row else None

    def delete_conversation(self, owner: str, conversation_id: str) -> None:
        with self._connect() as db:
            db.execute("DELETE FROM messages WHERE owner=? AND conversation_id=?", (owner, conversation_id))
            db.execute("DELETE FROM request_claims WHERE owner=? AND conversation_id=?", (owner, conversation_id))

    def claim_request(self, owner: str, conversation_id: str, client_message_id: str,
                      lease_seconds: int = 120, now: float | None = None) -> str | None:
        """Atomically reserve a request and return a fencing token for this lease."""
        timestamp = time.time() if now is None else now
        lease_token = str(uuid.uuid4())
        with self._connect() as db:
            db.execute("BEGIN IMMEDIATE")
            row = db.execute("""SELECT lease_until, completed FROM request_claims
                WHERE owner=? AND conversation_id=? AND client_message_id=?""",
                (owner, conversation_id, client_message_id)).fetchone()
            if row is not None and (row["completed"] or row["lease_until"] > timestamp):
                return None
            db.execute("""INSERT INTO request_claims(owner, conversation_id, client_message_id, lease_until, completed, lease_token)
                VALUES (?, ?, ?, ?, 0, ?)
                ON CONFLICT(owner, conversation_id, client_message_id)
                DO UPDATE SET lease_until=excluded.lease_until, completed=0, lease_token=excluded.lease_token""",
                (owner, conversation_id, client_message_id, timestamp + lease_seconds, lease_token))
            return lease_token

    def renew_request(self, owner: str, conversation_id: str, client_message_id: str,
                      lease_token: str, lease_seconds: int = 120, now: float | None = None) -> bool:
        """Extend only the still-live lease owned by this exact worker."""
        timestamp = time.time() if now is None else now
        with self._connect() as db:
            cursor = db.execute(
                "UPDATE request_claims SET lease_until=? "
                "WHERE owner=? AND conversation_id=? AND client_message_id=? "
                "AND lease_token=? AND completed=0 AND lease_until>?",
                (timestamp + lease_seconds, owner, conversation_id, client_message_id, lease_token, timestamp),
            )
            return cursor.rowcount == 1

    def complete_request(self, owner: str, conversation_id: str, client_message_id: str,
                         lease_token: str, now: float | None = None) -> bool:
        timestamp = time.time() if now is None else now
        with self._connect() as db:
            cursor = db.execute("UPDATE request_claims SET completed=1 "
                "WHERE owner=? AND conversation_id=? AND client_message_id=? AND lease_token=? "
                "AND completed=0 AND lease_until>?",
                (owner, conversation_id, client_message_id, lease_token, timestamp))
            return cursor.rowcount == 1

    def append_assistant_and_complete_request(self, owner: str, conversation_id: str,
            client_message_id: str, lease_token: str, content: str, provider: str,
            model: str, input_tokens: int | None = None, output_tokens: int | None = None,
            now: float | None = None) -> str:
        """Atomically persist the answer and complete only the current live lease."""
        timestamp = time.time() if now is None else now
        message_id = str(uuid.uuid4())
        with self._connect() as db:
            db.execute("BEGIN IMMEDIATE")
            claim = db.execute("SELECT lease_until, completed, lease_token FROM request_claims "
                "WHERE owner=? AND conversation_id=? AND client_message_id=?",
                (owner, conversation_id, client_message_id)).fetchone()
            if claim is None or claim["completed"] or claim["lease_until"] <= timestamp or claim["lease_token"] != lease_token:
                raise ValueError("idempotency_lease_lost")
            assistant_key = assistant_idempotency_key(client_message_id)
            existing = db.execute("SELECT id, content FROM messages WHERE owner=? AND conversation_id=? AND client_message_id=?",
                (owner, conversation_id, assistant_key)).fetchone()
            if existing is not None:
                if existing["content"] != content:
                    raise ValueError("client_message_id_conflict")
                message_id = existing["id"]
            else:
                db.execute("""INSERT INTO messages(id, owner, conversation_id, role, content, created_at, status,
                    provider, model, input_tokens, output_tokens, client_message_id)
                    VALUES (?, ?, ?, 'assistant', ?, ?, 'completed', ?, ?, ?, ?, ?)""",
                    (message_id, owner, conversation_id, content,
                     datetime.now(timezone.utc).isoformat(), provider, model,
                     input_tokens, output_tokens, assistant_key))
            updated = db.execute("UPDATE request_claims SET completed=1 WHERE owner=? AND conversation_id=? "
                "AND client_message_id=? AND lease_token=? AND completed=0 AND lease_until>?",
                (owner, conversation_id, client_message_id, lease_token, timestamp))
            if updated.rowcount != 1:
                raise ValueError("idempotency_lease_lost")
        return message_id

    def release_request(self, owner: str, conversation_id: str, client_message_id: str,
                        lease_token: str) -> None:
        with self._connect() as db:
            db.execute("DELETE FROM request_claims WHERE owner=? AND conversation_id=? AND client_message_id=? "
                "AND lease_token=? AND completed=0", (owner, conversation_id, client_message_id, lease_token))

