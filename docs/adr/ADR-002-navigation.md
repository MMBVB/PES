# ADR-002: Navigation

- **Status:** Accepted for P1
- **Decision:** Navigation Compose 2.10.2 with a centralized `PESRoutes` object and string destinations.
- **Reason:** Two simple destinations and no route arguments do not justify adding serialization-based route definitions.
- **Consequence:** route identifiers remain centralized; typed routes can be introduced when arguments/deep links become real requirements.
