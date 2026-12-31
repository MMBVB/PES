# ADR-001: P1 module boundaries

- **Status:** Accepted
- **Decision:** `:app`, `:core:designsystem`, `:feature:home`, `:feature:settings`.
- **Reason:** UI feature code is isolated, shared visual primitives live in core, and the app is the only composition root. Settings is a real independently navigable feature with its own persisted preference, so it merits a module.
- **Consequence:** app depends on both feature modules and design system transitively; features never depend on each other; core never depends on features.
