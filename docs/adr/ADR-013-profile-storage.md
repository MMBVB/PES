# ADR-013 — Local Profile Storage

- Status: Accepted for P2
- Date: 2026-12-31

## Context
P2 stores a small user-authored profile containing a display name, optional short biography, and creation timestamp. It has no relational data, search requirement, or multi-record query requirement.

## Decision
Use a dedicated Preferences DataStore file (`pes_profile`) behind `ProfileRepository`. The profile remains local to the device. Chat messages remain in-memory for the current process/session and are not persisted in P2.

## Consequences
- No Room database is introduced for a single small profile record.
- The profile repository provides a replaceable boundary for later account/sync work.
- No sensitive health, finance, or identity fields are collected.
- DataStore is not encrypted in this phase; future sensitive fields require an approved encryption design.
