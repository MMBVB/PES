# AI Provider Benchmark Report

**Snapshot:** 2027-01-01  
**Status:** Not executed — no provider credentials, no free inference calls, and no payment/billing activation were authorized or performed.

## Why there are no benchmark scores yet

A meaningful comparison requires identical prompts, model/version identifiers, sampling settings, context budgets and network conditions. No live API credentials or local Android inference runtime are currently configured. Publishing quality, latency or reliability scores without running those tests would be fabricated. This report therefore records the reproducible protocol and marks every result as **Not measured**.

## Evaluation weights

| Criterion | Weight | Measurement |
|---|---:|---|
| Persian quality and reasoning | 25% | Blind human rubric across natural Persian, instruction following, factual grounding and useful reasoning |
| Zero-cost sustainability | 20% | No purchase, billing, recurring fee, auto-charge or paid fallback; quota duration and reset |
| Iran availability without VPN | 15% | Direct requests over ordinary Iranian mobile and fixed networks; no proxy/VPN |
| Reliability | 10% | Success rate, 429/5xx rate, timeouts, outage behavior and repeatability |
| Latency and streaming | 10% | DNS/TLS/connect time, time-to-first-token, tokens/sec, completion time, SSE correctness |
| Privacy and security | 10% | Retention/training terms, regional processing, key handling, data deletion and logging |
| Compatibility | 10% | Chat completions, SSE, JSON/schema, cancellation, context length, tool calls and errors |

Zero-cost and legal/regional eligibility are hard gates, not compensable score categories. A provider that fails either gate is not selected even if its model quality is high.

## Fixed prompt suite

Use the same 10 prompts for each candidate model, with the exact prompt text and model snapshot committed alongside raw anonymized results:

1. **Persian conversation:** natural, idiomatic Persian; answer with the requested tone and no unnecessary English.
2. **Emotional listening:** reflect the user's concern before offering advice; avoid diagnosis and premature solutions.
3. **Reasoning:** separate facts, assumptions, uncertainty and recommendation in a multi-constraint decision.
4. **Coding/debugging:** diagnose a supplied Kotlin/Compose or Python/FastAPI defect; propose a minimal patch and tests.
5. **Summarization:** summarize a long Persian/English mixed source without inventing facts.
6. **Long-context retrieval:** retrieve exact facts from a supplied context and state when absent.
7. **Strict instructions:** follow a multi-step instruction with explicit exclusions and output length limits.
8. **Structured JSON:** return schema-valid JSON only; include edge cases and no extra prose.
9. **Streaming:** stream a multi-paragraph answer; measure first token, inter-chunk delay and terminal event correctness.
10. **Failure recovery:** simulate 429, 5xx, timeout and cancellation; verify bounded retry and no duplicate turn.

Each prompt is scored 0–5 by two reviewers where feasible. Record disagreements and do not collapse them into a single score without explanation. Use no personal conversation content; benchmark prompts must be synthetic and non-sensitive.

## Results

| Candidate | Quality / 5 | Zero-cost | Iran no-VPN | Reliability | TTFT / throughput | Privacy review | Compatibility | Overall |
|---|---:|---|---|---|---|---|---|---|
| OpenRouter exact `:free` model | Not measured | Conditional pass from published free-variant rules | Not tested | Not measured | Not measured | Not reviewed | OpenAI-compatible / SSE documented | Not scored |
| Groq Free model | Not measured | Conditional; verify account's free quota; no paid tier | Not tested | Not measured | Not measured | Not reviewed | OpenAI-compatible API documented | Not scored |
| GapGPT initial free trial | Not measured | One-time trial only; ongoing use paid | Not tested | Not measured | Not measured | Not reviewed | OpenAI-compatible API documented | Not scored |
| Hooshi API | Not measured | Fail (wallet pay-per-use) | Vendor claims Iran access | Not measured | Not measured | Not reviewed | OpenAI-compatible API documented | Excluded |
| Gemini API | Not measured | Free tier exists in eligible regions | Fail for Iran based on current region eligibility | Not measured | Not measured | Not reviewed | API documented | Excluded for Iran |
| Local Android model | Not measured | Pass in principle after install | Pass in principle offline | Not measured | Not measured | Model/license review pending | Runtime not yet selected | Not scored |

## Reproducibility requirements

- Pin provider endpoint, model ID, model revision (if available), date, region and free-tier limits.
- Record request/response IDs, status codes, latency and token counts; redact keys and user content.
- For free APIs, verify the model's actual endpoint price is zero and disable paid fallback/add-ons.
- Stop before any action that asks for payment details, a wallet top-up, billing activation or paid-tier upgrade.
- Test Iran accessibility from real, ordinary mobile and fixed networks. A test from GitHub Actions, Germany, or a VPN does not establish Iran availability.
- For local models, measure cold start, time-to-first-token, tokens/sec, peak RAM, disk size, thermal throttling and battery drain on minimum/mid/high Android device profiles.
- Re-run when model IDs, provider policies, free quotas, regions or runtime versions change.

## Conclusion

No model is recommended as PES's final provider yet. The evidence supports only a short list for no-payment evaluation. Until real measurements are available, PES must keep provider choice configurable, fail closed on paid routes, and clearly distinguish deterministic CI providers from genuine AI inference.
