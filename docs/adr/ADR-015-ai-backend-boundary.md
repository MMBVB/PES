# ADR-015: Secure AI backend boundary

- Status: Accepted for P3 implementation
- Decision: Android communicates only with a PES HTTPS gateway. Provider credentials and provider calls remain server-side.
- Rationale: APK secrets are extractable; client-side provider calls cannot enforce central quotas, routing, retention or policy.
- Consequences: A deployed HTTPS backend and user credential lifecycle are prerequisites for real Android chat. No API key fallback is permitted in Android.
