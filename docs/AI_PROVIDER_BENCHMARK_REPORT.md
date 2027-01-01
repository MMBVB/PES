# PES AI Provider Benchmark Report

**Snapshot:** 2027-01-01  
**Status:** NOT RUN — no external provider request has been made.  
**Cost incurred:** $0 / 0 IRR.  
**Reason:** no hosted API has yet been verified as simultaneously free of billing, usable from Iran without VPN, and contractually suitable for PES. Paid APIs and paid fallback are prohibited.

## What has been verified

- Backend's deterministic test provider is confined to CI/test mode; it is not a production AI provider.
- The provider registry has an explicit free-model allow-list and rejects unapproved paid routes.
- No production provider is activated by this report.
- LiteRT-LM provides a Kotlin Android runtime with CPU/GPU/NPU paths; model performance is hardware-dependent.
- llama.cpp documents Android NDK builds and arm64 support.

## Benchmark candidates

| Candidate | Artifact / model size evidence | Current status |
|---|---|---|
| LiteRT-LM + Qwen3-0.6B | Google AI Edge Android skill lists a roughly 0.6 GB .litertlm model as a small starting point | Candidate only; not downloaded or tested on PES device |
| LiteRT-LM + Gemma E2B | Google AI Edge Android skill lists a roughly 2.6 GB model | Candidate only; may exceed practical RAM/storage budget on some devices |
| llama.cpp + GGUF model | Android NDK and arm64 documented; choose model/quantization after device inventory | Candidate only |
| OpenRouter :free | 50 requests/day, 20/minute according to current pricing/variant documentation | Not called; Iran reachability and provider-side data policy need verification |
| Groq Free | Free plan documented; per-model limits vary | Not called; Iran reachability and exact account quota need verification |

## Required device inventory before model selection

Collect on the target Android device:
- Android version, ABI, SoC and CPU feature set.
- Total RAM and available RAM under normal PES workload.
- Free internal storage and safe model-download budget.
- GPU / NPU availability and supported backend.
- Thermal state and battery policy.
- Whether the model can be memory-mapped and loaded without killing the app.

Do not pick a model solely from parameter count. Use measured peak resident memory, cold-load time, time-to-first-token, decode speed, sustained throughput, battery draw and thermal throttling.

## Reproducible benchmark protocol

1. Pin exact model file, SHA-256, license, quantization, runtime version, Android build and device profile.
2. Use a fixed, non-sensitive Persian/English test set covering conversation, summarization, planning, reasoning, Kotlin/Python coding, JSON/schema adherence, tool-call selection, refusal and factual uncertainty.
3. Run at least 3 warm and 3 cold trials per task; report median and p95.
4. Record cold-load time, TTFT, output tokens/second, prompt processing rate, peak memory, battery delta, thermal state, crashes and truncations.
5. Score quality with task-specific expected checks plus blind human review; do not use model self-grading as the only quality metric.
6. Verify offline operation with network disabled; verify no telemetry or external request is needed for inference.
7. Confirm license obligations for each model file before redistribution or bundling.
8. Keep external API tests disabled unless a provider's no-billing quota and Iran no-VPN access are independently verified. Do not add a card, enable billing, buy credits, or allow paid fallback.

## Scoring weights

- Quality: 25
- Zero-cost eligibility: 20
- Iran/no-VPN access: 15
- Reliability: 10
- Latency/streaming: 10
- Security/privacy: 10
- Compatibility: 10

All numerical scores and aggregate rankings remain N/A until actual measurements exist.

## Sources

- LiteRT-LM Android Kotlin API: https://developers.google.com/edge/litert-lm/android
- LiteRT-LM overview: https://developers.google.com/edge/litert-lm/overview
- Android local-model integration guide: https://developer.android.com/studio/gemini/use-a-local-model
- llama.cpp Android build guide: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- OpenRouter free model rules and limits: https://openrouter.ai/docs/guides/routing/model-variants/free
- Groq rate limits: https://console.groq.com/docs/rate-limits

*No benchmark result is claimed by this document.*
