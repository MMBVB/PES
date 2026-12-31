# ADR-003: Dependency wiring

- **Status:** Accepted for P1
- **Decision:** Manual dependency construction in the app composition root; no Hilt.
- **Reason:** P1 has one repository and two ViewModels. Hilt would add plugins, generated code, scopes, and configuration without solving a current scale problem.
- **Revisit when:** repositories/scopes grow across multiple features or constructor graphs become hard to maintain.
