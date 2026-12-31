# ADR-017: Initial conversation storage

- Status: Accepted for P3 development, production gate remains open
- Decision: Use SQLite with owner-scoped message rows and explicit deletion for the first single-instance backend.
- Rationale: Provides durable ordered history and testable deletion without adding a database service during the initial implementation.
- Consequences: SQLite is not approved for multi-instance production. Encryption at rest, retention automation, backups and managed database migration are required before storing sensitive production conversations.
