# PES Local Intelligence & Automatic Memory — Roadmap

**Status:** Approved direction; not part of P3 delivery. See [ADR-021](adr/ADR-021-local-intelligence-and-automatic-memory.md).

## Phase LI-0 — Architecture and threat model

- Define inference, runtime, model catalogue, memory and routing interfaces.
- Threat-model local model artifacts, prompt injection, memory poisoning, sensitive-data extraction, device compromise, backups and deletion.
- Define the supported-device baseline and representative benchmark matrix.
- Establish model-license, provenance, integrity and update policy.
- Deliver ADRs for storage/encryption, model distribution/runtime choice, and online/offline routing before implementation.

**Exit gate:** reviewed interfaces, threat model, model acceptance checklist and device matrix. No runtime is selected by assumption.

## Phase LI-1 — Local inference feasibility spike

- Evaluate candidate Android runtimes using the same small benchmark prompt set and normalized adapter contract.
- Test CPU first; separately measure supported GPU/NPU acceleration paths.
- Compare model sizes and quantization levels on low-, mid- and high-capability devices.
- Measure cold start, first-token latency, throughput, peak RAM, disk footprint, thermal behavior and battery drain.
- Verify model license, redistribution rights, tokenizer/chat template, runtime maintenance and artifact integrity.
- Choose one initial model/runtime combination only after the results support it.

**Exit gate:** at least one approved model genuinely generates text offline on the minimum declared device profile; unsupported devices fail gracefully.

## Phase LI-2 — Local chat engine and resilient routing

- Implement the local `InferenceEngine` adapter and model lifecycle manager.
- Add capability-based model selection, quantized variants, download/import validation, storage checks and rollback.
- Add availability classification, bounded retry/backoff, offline fallback and online recovery.
- Preserve conversation IDs, turn IDs, mode and context through interruptions; prevent duplicate or mixed partial answers.
- Add clear Online/Offline UI state and explain local model limitations.

**Exit gate:** airplane-mode conversation and backend/provider outage recovery pass automated and device tests.

## Phase LI-3 — Local conversation archive and structured memory

- Introduce local conversation archive and encrypted structured memory storage.
- Implement candidate extraction, validation, deduplication, conflict tracking and provenance.
- Implement keyword/metadata retrieval and context budgeting; evaluate embeddings only if they measurably improve retrieval and can run privately/offline.
- Keep cloud and local inference on the same memory/context interfaces.

**Exit gate:** repeatable memory extraction/retrieval tests, no false claim of model training, and memory correctness review.

## Phase LI-4 — User control, deletion and hardening

- Build memory list/detail/source views and edit/correct/delete flows.
- Add learning pause/resume, per-topic deletion and clear-all.
- Verify deletion across primary records, search indexes, embeddings, caches, pending jobs and backup/export surfaces.
- Enforce sensitive-data exclusions, Keystore-backed encryption and log redaction.
- Add model artifact signature/hash verification, rollback, migration and storage cleanup.

**Exit gate:** privacy/security review and deletion tests pass on real devices.

## Device capability policy

Do not hardcode a model-to-RAM table as a universal truth. Maintain a conservative eligibility profile based on measured peak memory for each runtime/model/quantization combination, Android version and ABI. Reserve headroom for the OS and PES UI. Check free storage before installation and during upgrades. Prefer the best benchmarked quality/latency/energy trade-off that fits, not the largest parameter count. If GPU/NPU acceleration is unstable or unsupported, fall back to CPU or a smaller approved model. Respect low-battery and thermal conditions by reducing generation limits or deferring model work.

## Memory record lifecycle

`Conversation turn → extraction proposal → validation/classification → deduplication/conflict check → accepted structured memory → retrieval/context → user correction/deletion`

Every accepted memory has provenance and lifecycle metadata. Inferred facts remain distinguishable from user-confirmed facts. Corrections supersede old values while retaining only the minimum audit/provenance needed by the user's selected privacy policy. Deletion propagates to derived data and invalidates queued extraction work.

## Not in scope for the initial local phase

- Fine-tuning or training model weights on personal conversations.
- Silent cloud synchronization of local memories.
- Unrestricted tool execution or shell access by a local model.
- Claiming feature parity between cloud and local models.
- Shipping a model whose license, integrity or security posture has not been reviewed.
