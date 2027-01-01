# PES Architecture

**Snapshot:** 2027-01-01. This document describes implemented source and explicitly labels unverified runtime behavior.

## Product boundary

PES is an Android-first personal evolution system. P1 establishes the foundation, P2 the first usable experience, P3 the secure AI gateway/chat transport, P4 Memory v1, and P5 Life OS & Tasks. A phase is not accepted merely because its source code exists; see PROJECT_STATE.md and the phase reports for commit-specific test evidence.

## Modules

```text
:app
  ├── :core:designsystem
  ├── :core:time
  ├── :core:memory
  ├── :feature:home
  ├── :feature:settings
  ├── :feature:chat
  ├── :feature:profile
  └── :feature:life
```

- :app: application composition, OIDC session lifecycle, Navigation Compose host, account-scoped memory store construction and top-level integration.
- :core:designsystem: PES palette, typography, theme, spacing and reusable components.
- :core:time: Persian calendar conversion and Tehran time/date types.
- :core:memory: structured memory domain, lifecycle rules and encrypted Android local store.
- :feature:home: dashboard UI and Tehran clock/date ViewModel.
- :feature:settings: Persian-digit preference and settings information.
- :feature:chat: backend-agnostic chat UI/ViewModel, HTTP/SSE transport, cancellation/retry, history/deletion, and provider-neutral memory extraction/context contracts.
- :feature:profile: user-authored profile UI, ViewModel, repository contract and DataStore implementation.
- :feature:life: current informational Life and Progress destinations; P5 Life OS CRUD is not implemented yet.

## State and UI

Screens use unidirectional data flow. ViewModels expose immutable UI state via StateFlow. Composables receive state and callbacks; they do not own network or domain persistence logic. Navigation and dependency composition are owned by the app module.

## Persistence and ownership

- Settings and non-sensitive profile fields use Preferences DataStore.
- Chat history is stored by the backend in owner-scoped SQLite for the current development deployment; Android restores history after authenticated login. This is not a production multi-instance database design.
- Memory candidates and confirmed memory are stored locally in app-private encrypted storage. AES-GCM protects the serialized document with an AndroidKeyStore-backed key. Account-specific namespace/key aliases separate local accounts.
- Memory candidate extraction is explicit and user-triggered. The backend returns proposals only; it does not persist or confirm memory. The user must approve a candidate before it becomes retrievable.
- Memory retrieval is bounded and local. Sending relevant confirmed memories with chat requests is an explicit opt-in and defaults to off.
- The current memory schema is versioned and fails closed on unknown versions; migration/rollback is not yet implemented.

## Time

Date-only values use LocalDate and PersianDate; real moments use Instant. Display conversion uses Asia/Tehran. The Home ViewModel refreshes periodically so the displayed date rolls over shortly after local midnight.

## Chat and AI boundary

ChatViewModel depends on the ChatBackendClient interface; HttpChatBackendClient owns HTTP/SSE transport and receives an injected OIDC session token provider. The Android session uses AppAuth Authorization Code + PKCE and encrypted AndroidKeyStore-backed state. The backend verifies OIDC access-token signatures and claims using configured JWKS. The verified subject is the backend owner identifier.

The backend provider interface and allow-listed model registry isolate vendor-specific APIs. Provider credentials remain backend-only environment/secret configuration. No real external AI provider is configured or benchmarked in the current snapshot; CI uses a deterministic provider for protocol tests only. No paid fallback is permitted by the zero-cost project directive.

## Memory extraction and retrieval

The backend memory endpoint reads only the authenticated owner's persisted conversation history, bounds the selected transcript, treats it as untrusted input, validates model output and returns candidate proposals with requires_user_approval=true and stored=false. Android validates and stores those proposals locally as candidates. Confirmed memory is encrypted locally and only a bounded relevant subset may be added to chat context when the user explicitly enables it.

## Dependency injection

Manual construction at the app composition root remains sufficient for the current graph. Hilt is not introduced. Revisit only when graph complexity, scoped bindings or test setup materially justify it.

## Future phases

- P5: Life OS & Tasks — life areas, goals, tasks, events, habits and check-ins, full CRUD and dashboard integration. It must not begin until P4 passes its exit gate.
- P6: Adaptive planner and discipline. Focus sessions, UsageStats/Accessibility and related controls are not P5.
- LI-0 onward: local inference and automatic online/offline routing remain separate future work under ADR-021 and LOCAL_INTELLIGENCE_ROADMAP.md.

## Verification boundary

Source architecture is not equivalent to runtime acceptance. Emulator instrumentation, real provider requests, production deployment, physical-device UX and ordinary Iranian network reachability must be recorded separately in TEST_REPORT.md and the relevant phase reports.