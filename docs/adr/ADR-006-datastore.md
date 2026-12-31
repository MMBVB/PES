# ADR-006: Preferences DataStore

- **Status:** Accepted for P1
- **Decision:** Preferences DataStore 1.3.0 stores only the `use_persian_digits` display preference.
- **Reason:** This setting is visible, useful, user-controlled, and must survive app restarts.
- **Security:** It is non-sensitive; do not place profile, health, financial, or secret values in this store without a new security design.
