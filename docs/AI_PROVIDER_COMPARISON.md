# AI Provider Comparison — Zero-Cost Gate

**Research snapshot:** 2027-01-01  
**Policy:** No paid requests, credit purchases, billing activation, subscriptions, trials that require payment details, or hidden paid fallback.  
**Status:** Desk research only. No provider account was created, no API key was requested, and no inference request was sent.

## Decision rule

Only providers in class A, B, or E may be considered for a zero-cost implementation. Class C is research-only. Class D is not an API integration. Regional availability is a hard gate: an API that is free but unavailable to users in Iran without VPN/proxy is not an acceptable production choice. No VPN/proxy workaround is proposed.

| Provider | Class | API evidence and cost model | Iran / operational assessment | PES disposition |
|---|---|---|---|---|
| OpenRouter exact `:free` variants | B | Current official docs say exact `:free` variants cost $0 and do not require a credit purchase when every reachable endpoint is free and no paid add-ons/fallbacks are enabled. Current Free allowance is 20 RPM / 50 RPD; buying $10 of credits raises the daily cap, which is expressly disallowed by PES. Failed attempts count against the daily cap. Other catalog entries advertised at $0 may still require a funded account. | No official confirmation of Iran availability found; must be tested on ordinary Iran networks. Inventory/provider availability can change. The dynamic `openrouter/free` router can change the served model; use exact pinned `:free` IDs for reproducible PES routing. | Candidate for controlled evaluation only. Exact `:free` IDs, zero-priced endpoint only, no paid fallbacks/add-ons, no credit purchase/payment method. |
| Groq Free tier | B (conditional) | Official docs distinguish a Free tier from a paid Developer tier. Upgrading requires a valid payment method and incurs usage billing. Free-tier limits are account/model-specific and must be read from the Free Plan Limits view; do not infer Developer limits as free limits. | Iran access not established from official documentation or direct test. | Candidate only after confirming current free-plan quotas and regional eligibility. Never upgrade to Developer tier or attach payment. |
| GapGPT (gapgpt.ir) | B (one-time trial only) / C for ongoing use | Official API page documents OpenAI-compatible `https://api.gapgpt.ir/v1`, says a limited initial free test credit is available, then explains API use is charged per token and the wallet must be topped up. No evidence of a recurring, no-purchase quota. | Iran-oriented service and local domain; current service availability appears intended for Iran, but no direct endpoint test was performed. | May be evaluated only if its initial free test credit is explicitly usable without payment details and no paid top-up; not a sustainable free provider. No use in production under zero-cost policy. |
| Hooshi (hooshi.ai) | C | Official API docs show a unified OpenAI-compatible endpoint, but require a separate API wallet funded in IRR; chat subscriptions do not pay for API usage. | Vendor advertises access from Iran without VPN and IRR payment. | Research-only; excluded from zero-cost runtime. |
| Google Gemini API | B in supported regions; ineligible for Iran | Google AI Studio/API offers a free tier subject to quota; paid tier requires Cloud Billing. | Iran is not listed among supported Gemini API regions in Google's availability material. VPN/proxy access is not an acceptable workaround. | Exclude for Iran-targeted PES API. Revisit only if official regional support changes. |
| Hugging Face Inference Providers | C for Free accounts | Current official pricing page states Free users receive no monthly Inference Provider credits; API use requires purchased credits or an eligible paid plan. Older indexed pages may show a temporary/promotional $0.10 allowance, but the current pricing page is the controlling reference and no such credit is assumed. | Regional and billing suitability not established. | Exclude from zero-cost runtime unless official current Free-account credits return without payment details or billing. |
| Local on-device open-weight model | E | No provider inference bill, API key, or network dependency once model/runtime is installed. Device storage, RAM, thermal and battery costs remain. | Best route for reliable offline availability, including Iran, once a compatible Android runtime/model is proven on target devices. | Strategic zero-cost fallback and long-term candidate; not yet implemented or benchmarked in PES. |

## Runtime enforcement in PES

The backend now defaults to a closed model policy outside isolated test mode: a configured API key alone is insufficient. Every production/development model must be explicitly listed in PES_FREE_MODELS, and that list must be a subset of PES_ALLOWED_MODELS. The models endpoint hides non-allow-listed models; chat and memory extraction return a configuration error before making an upstream request when a model is not approved. Provider routing remains explicit and there is no automatic paid fallback. The free-model list is intentionally empty in the checked-in environment template.

## Important controls for any future cloud candidate

1. Never route to a paid model implicitly. The model ID, endpoint and provider must be explicitly allow-listed.
2. Fail closed if a free model is removed, repriced, unavailable or would route to a paid endpoint.
3. Disable paid fallback, paid web search, paid parsing, moderation or other add-ons unless separately approved.
4. Do not configure billing or a payment method. A hard zero budget must exist in the application policy, not only in a provider dashboard.
5. Keep provider credentials on the backend; never place them in the Android APK.
6. Display provider/model identity and quota exhaustion honestly. Do not silently switch to a paid service.
7. Do not send sensitive memory or personal conversation content to a provider without explicit consent and a documented data-processing review.

## Preliminary recommendation

No cloud provider currently passes every hard gate because Iran VPN-free API reachability has not been tested. OpenRouter `:free` and Groq Free are the most promising candidates for a controlled, no-payment evaluation; GapGPT's initial test credit is one-time and cannot support an ongoing free product. Hooshi and normal GapGPT API use are paid-per-use and therefore excluded. A local model is the only candidate that can structurally avoid recurring inference charges and network-region dependence, but device feasibility must be measured before selecting it.

## Official references

- OpenRouter free variants: https://openrouter.ai/docs/guides/routing/model-variants/free
- OpenRouter free model limits and failed-attempt counting: https://openrouter.ai/collections/free-models/
- OpenRouter pricing / Free plan: https://openrouter.ai/pricing
- OpenRouter dynamic free router (model inventory may change): https://openrouter.ai/openrouter/free
- Groq rate limits / free-plan selector: https://console.groq.com/docs/rate-limits
- Groq billing FAQ: https://console.groq.com/docs/billing-faqs
- Groq API quickstart: https://console.groq.com/docs/quickstart
- GapGPT API and initial test credit: https://gapgpt.ir/ai-api
- Hooshi API quickstart: https://hooshi.ai/docs
- Hooshi API billing: https://hooshi.ai/docs/billing
- Google Gemini API getting started: https://ai.google.dev/gemini-api/docs/get-started
- Google Gemini API supported regions: https://ai.google.dev/gemini-api/docs/available-regions
- Hugging Face Inference Providers pricing: https://huggingface.co/docs/inference-providers/pricing

