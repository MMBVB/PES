# PES Architecture

## Product boundary
PES is an Android-only personal evolution companion. P1 establishes the foundation and P2 provides the first usable app experience. P3 adds a backend AI gateway and OIDC-secured Android chat transport. Long-term memory, agent execution, planner, finance, and health processing remain outside these phases.

## Modules

```text
:app
  ├── :core:designsystem
  ├── :core:time
  ├── :feature:home
  ├── :feature:settings
  ├── :feature:chat
  ├── :feature:profile
  └── :feature:life
```

- `:app`: application composition, repositories, Navigation Compose host, and top-level navigation.
- `:core:designsystem`: PES palette, typography, theme, spacing, reusable components.
- `:core:time`: Persian calendar conversion and Tehran time/date types; no Android UI dependency.
- `:feature:home`: dashboard UI and Tehran clock/date ViewModel.
- `:feature:settings`: actual Persian-digit preference and settings information.
- `:feature:chat`: backend-agnostic chat UI, ViewModel message lifecycle, SSE transport, cancellation/retry, history and deletion.
- `:feature:profile`: user-authored profile UI, ViewModel, repository contract, and DataStore implementation.
- `:feature:life`: informational Life and Progress destinations; no fabricated tracking or scores.

## State and UI
Screens use unidirectional data flow. ViewModels expose immutable UI state via StateFlow. Composables receive state and callbacks; they do not own business or persistence logic. Navigation is owned by the app module.

## Persistence
- Settings: Preferences DataStore (`pes_settings`).
- Profile: Preferences DataStore (`pes_profile`).
- Chat: in-memory state only; cleared when the ViewModel/process is cleared or the user clears the conversation.
- Room is not used because P2 has no relational/query-heavy local dataset.

## Time
Date-only values use `LocalDate` and `PersianDate`; real moments use `Instant`. Display conversion uses `Asia/Tehran`. The Home ViewModel refreshes periodically so the displayed date rolls over shortly after local midnight.

## Chat-to-AI seam
`ChatViewModel` depends on the `ChatBackendClient` interface; `HttpChatBackendClient` owns HTTP/SSE transport and receives an injected OIDC session token provider. `ChatScreen` remains transport-agnostic. Backend conversations are scoped to the verified OIDC subject. The Android session uses AppAuth Authorization Code + PKCE and encrypted AndroidKeyStore-backed state. The backend uses a provider interface so the configured AI vendor can be replaced without changing Android. No live provider or production deployment is configured in this snapshot.

## Dependency injection
Manual construction at the app composition root remains sufficient for the current small graph. Hilt is not introduced. Revisit only when graph complexity, scoped bindings, or test setup materially justify it.


## P4 Memory v1 (in progress)

The Master Blueprint defines P4 as structured memory, candidate extraction, user approval, relevant retrieval, edit/delete/export and lifecycle tests. ADR-022 proposes explicit user-triggered extraction, local-first encrypted confirmed memory, provenance and default-deny sensitive filtering. The backend currently exposes only an authenticated, non-persisting candidate proposal endpoint; Android storage and approval UI are not yet implemented. See `docs/P4_IMPLEMENTATION_REPORT.md`.

## Future local intelligence and personal memory direction

ADR-021 approves a provider-neutral inference boundary, a device-capability-aware Android local model path, structured personal memory independent of cloud vendors, user-controlled automatic learning, and resilient online/offline routing. These are architecture constraints for a dedicated future phase; they do not expand P3 scope. The current Android chat and P3 backend do not yet provide local model inference or persistent personal memory. See `docs/LOCAL_INTELLIGENCE_ROADMAP.md`.
