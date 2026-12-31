# ADR-009: P1 storage and backup

- **Status:** Accepted for P1
- **Decision:** No sensitive data storage; DataStore holds one non-sensitive preference; Android backup is disabled.
- **Reason:** Backup behavior and encryption policy have not yet been approved for future personal data.
- **Consequence:** Any future sensitive store requires an explicit encryption and backup ADR. Android Keystore alone is not database encryption.
