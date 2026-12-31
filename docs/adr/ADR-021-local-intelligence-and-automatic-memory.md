# ADR-021: Local intelligence, automatic memory learning, and resilient online/offline operation

- **Status:** Accepted as a product and architecture direction; implementation deferred to a dedicated phase after P3.
- **Date:** 2026-12-31
- **Scope:** Android local inference, device capability selection, provider-neutral personal memory, user-controlled learning, and automatic online/offline routing.
- **Does not authorize:** adding a model/runtime dependency to P3, shipping an unreviewed model, silently uploading local memories, or claiming on-device training.

## Context

PES is intended to remain useful when the network, backend, or cloud model provider is unavailable. It must eventually provide real on-device language-model inference rather than a scripted or canned fallback. Personalization must survive provider changes and be based primarily on structured memory extraction, validation, retrieval and context construction—not on an unsupported claim that the model trains itself from every conversation.

Android devices differ substantially in RAM, free storage, CPU instruction support, GPU/NPU availability, thermal limits and battery state. A single fixed model/runtime cannot safely be assumed to provide the best experience on every supported device.

## Decisions

### 1. Provider-neutral inference boundary

Introduce a domain-level `InferenceEngine` contract in the dedicated local-intelligence phase. It will accept normalized prompt/context and generation options and return normalized completion/stream events, cancellation, capability metadata and structured failures. Cloud and local implementations must satisfy the same orchestration-facing contract. Provider-specific SDK types must not leak into domain, memory or UI modules.

The local engine will be selected through a runtime adapter/registry. Candidate runtimes (for example llama.cpp, LiteRT/LiteRT-LM, MLC or a future Android-supported runtime) are candidates for an evidence-based spike, not approved dependencies. The final choice must consider Android ABI coverage, model licensing, maintenance, security posture, CPU/GPU/NPU paths, quantization support, streaming, cancellation, memory mapping, packaging size and reproducible builds.

### 2. Device-aware model selection

At first use and after material device/storage changes, collect only the technical signals needed for a local capability profile: Android/API/ABI, available RAM class and current memory headroom, free app storage, supported acceleration backends, thermal/battery constraints and measured inference throughput. Do not infer personal attributes from these signals.

A model is eligible only if its license and integrity are approved, its artifact fits the storage budget, and its measured peak memory fits a conservative device budget. Select the highest-quality model that passes those constraints and a benchmark suite; do not select by parameter count alone. Prefer quantized variants when required by memory, latency or battery. Keep a safe CPU path where practical, and use GPU/NPU only after runtime capability checks and correctness/performance tests. Never assume that a vendor NPU is accessible to a chosen runtime.

Benchmark cold start, time-to-first-token, tokens/second, peak resident memory, thermal throttling and battery cost across representative devices. A model upgrade is staged and rollbackable; retain the previous known-good model until integrity and smoke checks pass. Model manifests include model ID/version, artifact digest, license/source, quantization, tokenizer/template compatibility, supported runtime versions and minimum device profile.

### 3. Shared structured memory, independent of inference provider

Memory is a domain/data capability, not a feature owned by a cloud or local model. Cloud and local inference consume the same authorized memory through a provider-neutral `ContextBuilder` and retrieval interface. The memory subsystem is split into:

1. `ConversationArchive` — ordered conversation/message records and provenance.
2. `MemoryExtraction` — proposes candidate facts from selected conversation turns.
3. `MemoryValidation` — deduplicates, resolves conflicts, assigns confidence and sensitivity, and applies retention policy.
4. `StructuredPersonalMemory` — durable user-scoped facts, preferences, goals, decisions, projects, experiences and proven helpful strategies.
5. `SemanticRetrieval` — keyword/metadata retrieval first; optional embeddings/vector index behind an interface, with local/offline capability and rebuild support.
6. `ContextBuilder` — budget-aware selection and formatting for either local or cloud inference.
7. `MemoryManagement` — inspect, correct, delete, pause/resume learning, inspect provenance and export where authorized.

A memory record should minimally support: stable ID, category, normalized content, source conversation/message IDs, created/updated/last-confirmed timestamps, confidence, sensitivity classification, user-confirmed vs inferred status, lifecycle state, optional expiry/review date, and links to superseded/conflicting records. Provenance is retained so the user can inspect why a memory exists. Repeated mentions may raise confidence only when they are meaningfully independent; repetition copied from one source must not be treated as independent confirmation.

### 4. Automatic extraction is not automatic truth

When learning is enabled, extraction may run after a conversation turn or in a deferred local job. Extractors produce proposals, not authoritative facts. Validation must reject malformed, low-confidence, transient or unsafe candidates; merge duplicates; preserve contradictions rather than silently overwrite; and allow user correction. User-authored corrections take precedence over inferred values. The system must not claim fine-tuning or model-weight updates. Fine-tuning is out of scope unless a later ADR proves it necessary, secure and feasible on supported devices.

### 5. Privacy and user control

Learning is controlled by an explicit persisted setting and can be paused/resumed. The user can list/search memories, inspect source provenance, edit content/category, mark a fact as incorrect, delete one memory or a topic's memories, and clear all personal memory. A delete operation must remove the record from the primary store and derived indexes/caches, invalidate pending extraction jobs, and remove or cryptographically invalidate relevant local copies. Backups and exports must be considered in the deletion contract; UI hiding alone is not deletion. Where physical overwrite cannot be guaranteed on flash storage, use per-user/per-record encryption with key destruction where technically appropriate and document residual backup/retention limits.

Sensitive categories (including health, precise location, credentials, financial secrets, and other highly personal data) are excluded from persistent learning by default unless a separately approved purpose, explicit user control and appropriate protection exist. Credentials, access tokens, passwords and authentication secrets are never memory candidates. Do not place raw conversation text into a memory record merely because it was available to the extractor. Minimize retained source excerpts; store stable source identifiers and only the minimum excerpt needed for user-visible provenance.

Local memory is encrypted at rest using keys protected by Android Keystore. Do not place memory or conversation content in logs, analytics, crash reports, notifications or unencrypted backups. Cloud synchronization of memory is not implied by this ADR and requires a separate explicit-consent and threat-model decision. The default local-memory design must work offline.

### 6. Automatic online/offline mode selection

Introduce a `Connectivity/AvailabilityMonitor` and `InferenceRouter` in the later phase. Routing order is policy-driven: use the configured online route when available and authorized; switch to a compatible local model when the backend/provider is unavailable, times out, is rate-limited/quota-exhausted, or otherwise returns a classified temporary/service availability failure. Local inference must not depend on VPN, backend or provider access after the model and required assets are installed.

Do not treat every HTTP error as a network outage. Invalid user authentication, malformed requests, policy/safety blocks and permanent configuration errors must be surfaced distinctly. Provider quota/credit errors and service unavailability may select local fallback. Do not repeatedly hammer a failing backend: use bounded probes/backoff and a recovery hysteresis window. When online service returns, switch back only at a safe request boundary or with explicit user-visible handling; never silently discard or splice a partial answer from one engine into another. Preserve the user message, conversation ID, mode, context snapshot and idempotency identity across route changes. A failed/partial cloud response must be marked incomplete before a local retry; avoid duplicate assistant messages.

The UI must clearly identify Online vs Offline/local mode, the selected model class where safe, and meaningful limitations (quality, context length, tool/multimodal availability). A local fallback is not to be presented as equivalent to the cloud model.

### 7. P3 boundary

P3 continues without being blocked by this decision. P3 remains the secure cloud gateway, OIDC, provider routing and streaming work already in progress. This ADR records future interfaces and constraints only. Do not add a local runtime, model downloads, persistent memory extraction or automatic failover implementation to P3. A dedicated phase must design, benchmark, threat-model and test those features.

## Consequences

- Positive: local operation remains possible without cloud access; memory survives provider changes; device constraints and privacy become first-class design inputs.
- Costs: additional storage/database/index lifecycle, model artifact distribution, device benchmarking, thermal/battery QA, encryption/deletion engineering and more complex request routing.
- Risks: model/runtime fragmentation, license obligations, prompt/context leakage, stale or incorrect memories, partial-response duplication and model artifact supply-chain attacks.
- Required gates: license/security review, signed/hash-verified artifacts, device benchmark matrix, memory deletion tests, offline acceptance suite, and no fabricated quality/availability claims.

## Acceptance criteria for the future implementation phase

1. At least one approved local model performs genuine free-form generation on supported Android devices with airplane mode enabled.
2. Device capability selection refuses models that exceed conservative RAM/storage budgets and records reproducible benchmark results.
3. CPU inference works on the declared baseline; acceleration is used only when detected and validated.
4. Quantized model variants and rollback/upgrade behavior are tested.
5. A single conversation can continue through online failure into local inference without losing the user turn, context or idempotency guarantees.
6. Online recovery is bounded and does not create duplicate assistant messages.
7. Memory extraction is structured, provenance-aware, deduplicating and conflict-aware; it does not claim model training.
8. User pause, inspect, correct, source inspection and deletion operate on primary and derived stores, with tests for caches/indexes/pending jobs.
9. Sensitive-data exclusion, encryption, backup policy and logging redaction pass a documented security review.
10. Local and cloud models consume the same provider-neutral memory/context contract.
