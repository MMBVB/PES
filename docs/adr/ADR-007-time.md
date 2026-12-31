# ADR-007: Time policy

- **Status:** Accepted
- **Decision:** `Asia/Tehran` is the product display zone. Use `java.time.Clock`/`ZonedDateTime` for runtime clock values; store future instants as UTC `Instant`; model date-only values separately.
- **Consequence:** Jalali date conversion is not implemented in P1. The Home screen shows weekday and time only.
