# ADR-014 — Persian Calendar Conversion

- Status: Accepted for P2
- Date: 2026-12-31

## Context
The app needs deterministic Solar Hijri date display and Gregorian conversion on Android API 26+, with unit-testable behavior independent of Android UI.

## Decision
Use a small pure-Kotlin implementation of the Jalaali break-year conversion algorithm in `:core:time`. The API uses `LocalDate` for date-only values and `Instant` plus `ZoneId.of("Asia/Tehran")` for actual instants. The UI obtains the local date from the Tehran zone before converting it.

## Validation
A standalone Kotlin/JVM check was run over 73,414 dates from 1900-01-01 through 2100-12-31, checking Gregorian → Persian → Gregorian round trips, plus Nowruz boundary cases, leap-year behavior, and a Tehran midnight boundary.

## Consequences
- No third-party calendar dependency is added.
- The implementation is deterministic and JVM-testable.
- The supported practical range is bounded by the algorithm's published break-year table; expand only with additional reference fixtures and tests.
