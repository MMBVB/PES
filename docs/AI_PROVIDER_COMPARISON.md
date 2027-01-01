# PES AI Provider Comparison

**Research snapshot:** 2027-01-01  
**Policy:** absolute zero-cost. No API credit purchase, billing account, paid trial, subscription, payment method, or paid fallback may be used.  
**Status:** desk research only. No provider has been activated and no external inference request has been sent.

## Decision categories

- **A — Fully free hosted API:** no billing setup, no paid conversion, and a documented free inference allowance.
- **B — Free quota / free plan:** API inference has a free allowance, but it is rate-limited, model-limited, account-limited, or region-dependent.
- **C — Paid API / research only:** API requires prepaid balance or per-token payment, or zero-cost API terms could not be verified.
- **D — Chat-only free access:** free web/app chat does not grant free API inference.
- **E — Local/self-hosted:** inference can run on user-owned hardware without per-request provider charges; hardware, storage, energy, and model-license obligations remain.

## Findings

| Provider / runtime | Class | Verified facts | Iran without VPN | PES decision |
|---|---|---|---|---|
| OpenRouter free variants | B | Free plan lists 25+ free models and API access. Variants ending in :free do not require a credit purchase; free requests are capped at 20/minute and 50/day. Free variants must be pinned explicitly; no paid fallback or non-free endpoint is allowed. | Not verified. Must be tested from an ordinary Iranian connection before selection. | Eligible for a controlled optional experiment only after regional reachability, terms, provider logging and model endpoint checks. Never default or silently fall back. |
| Groq Free plan | B | Official docs expose a Free plan and model-specific rate limits; exact limits are account/model-dependent and should be read from the live limits page. Developer tier requires a payment method and is outside policy. | Not verified. | Keep as a candidate only if the Free plan works without payment details and direct no-VPN access is confirmed. Never upgrade to Developer tier. |
| Google Gemini API Free Tier | B | Google documents a Free Tier for eligible models; paid tier requires Cloud Billing. Quotas are model/project-specific and can change. | **Not eligible:** Google's supported-region list does not include Iran. | Exclude for the target no-VPN Iran requirement, regardless of free quota. |
| Hooshi API | C | Official docs state that API requests are charged from a separate API wallet by actual usage. Its free web-app plan is separate and does not pay for API calls. Docs advertise an OpenAI-compatible endpoint and access from Iran without a VPN. | Provider advertises Iran/no-VPN access. | Technically relevant, but **not allowed** under zero-cost policy. Do not create a key, fund a wallet, or send requests. |
| GapGPT (gapgpt.ir) | C / unverified | Public GapGPT announcements state that an API is available and the service moved to gapgpt.ir. A current official developer specification, free API quota, and no-billing terms were not independently verified in this snapshot. | Website is positioned for Iranian users; API reachability without VPN is not verified. | Research only. Do not infer that free web chat means free API. Do not issue requests until official API pricing, free quota, data handling, and regional availability are documented. |
| DeepSeek API | C | Official API pricing is per token; the pricing page lists non-zero input/output prices. | No no-VPN guarantee verified. | Exclude from implementation under current zero-cost rule. Open-weight local deployment is a separate E option subject to license and hardware review. |
| LiteRT-LM on Android | E | Open-source Android/JVM Kotlin runtime with CPU/GPU/NPU acceleration and support for Gemma, Llama, Phi, Qwen and other model families. Model files are downloaded separately; model license and hardware requirements must be checked per model. | Works offline after model/runtime installation. | **Preferred architecture for a dependable offline path.** Select model size dynamically after measuring RAM, storage, thermal behavior and actual device performance. |
| llama.cpp on Android | E | Official project documents Android NDK cross-compilation, arm64-v8a support and optional Arm CPU/OpenCL acceleration. | Works offline after model/runtime installation. | Strong fallback/runtime alternative. Requires native build and device-specific integration/benchmarking. |
| Free web chat plans | D | A provider's free consumer chat allowance is not evidence of a free API allowance. Hooshi explicitly separates its chat subscription from its API wallet. | Varies by service. | Never connect chat subscription plans to PES API configuration. |

## Weighted evaluation framework

The requested weights are preserved. Scores are intentionally left **unrated** where no reproducible test or verifiable regional evidence exists.

| Dimension | Weight | Evidence required |
|---|---:|---|
| Quality | 25 | Same fixed Persian/English task set, blind human review and objective task checks |
| Zero-cost eligibility | 20 | Official no-billing terms, quota, no automatic paid conversion, no paid fallback |
| Iran / no-VPN access | 15 | Successful endpoint and streaming test from an ordinary Iranian connection |
| Reliability | 10 | Repeated availability, error rate, throttling and recovery observations |
| Latency / streaming | 10 | Time-to-first-token, tokens/second, interruption and cancellation behavior |
| Security / privacy | 10 | Retention, training, logging, region, transport, key handling and deletion terms |
| Compatibility | 10 | OpenAI-compatible payloads, SSE, tool calling, structured output and model metadata |

No weighted total is published yet: assigning numerical scores without live tests would be misleading.

## Preliminary recommendation

1. Keep the provider-independent registry and explicit zero-cost allow-list.
2. Build LiteRT-LM as the dependable offline path; do not assume one model fits every Android device.
3. Treat OpenRouter free variants and Groq Free as experimental candidates only. Their access from Iran without VPN is not established.
4. Exclude Gemini API for the Iran no-VPN target because Iran is absent from Google's supported-region list.
5. Exclude Hooshi API and DeepSeek API from activation because they charge for API inference.
6. Keep GapGPT unverified until its official API contract and free-quota policy can be checked.
7. No paid fallback, no payment method, no credit purchase, and no automatic provider switch to a billable model.

## Primary sources checked

- OpenRouter pricing and free-plan limits: https://openrouter.ai/pricing/
- OpenRouter free variant rules: https://openrouter.ai/docs/guides/routing/model-variants/free
- Groq rate limits: https://console.groq.com/docs/rate-limits
- Groq billing FAQ: https://console.groq.com/docs/billing-faqs
- Google Gemini supported regions: https://ai.google.dev/gemini-api/docs/available-regions
- Google Gemini getting started / paid-tier billing: https://ai.google.dev/gemini-api/docs/get-started
- Hooshi API quickstart: https://hooshi.ai/docs
- Hooshi API wallet billing: https://hooshi.ai/docs/billing
- GapGPT official destination: https://gapgpt.ir/
- DeepSeek API pricing: https://api-docs.deepseek.com/quick_start/pricing/
- LiteRT-LM Android Kotlin guide: https://developers.google.com/edge/litert-lm/android
- LiteRT-LM overview: https://developers.google.com/edge/litert-lm/overview
- llama.cpp Android guide: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md

*Research is a snapshot, not a guarantee of future quota, availability or price. Recheck official terms immediately before any optional experiment.*
