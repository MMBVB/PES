# ADR-020: Streaming token usage and cost accounting

- Status: Accepted for P3 source implementation
- Decision: Request streamed usage metadata where supported, persist returned token counts, and calculate cost only from configured per-model prices. The feature can be disabled with `PES_STREAM_USAGE_ENABLED=false` for providers that reject the option.
- Consequences: Missing usage is represented as unavailable. Cost is always labelled an estimate; no counts or prices are fabricated.
