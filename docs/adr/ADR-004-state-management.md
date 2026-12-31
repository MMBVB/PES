# ADR-004: UI state management

- **Status:** Accepted
- **Decision:** Unidirectional data flow; ViewModels expose immutable `StateFlow` UI state; UI emits callbacks.
- **Reason:** predictable rendering, lifecycle-aware collection, and testable state transitions.
