# ADR-011: Build toolchain

- **Status:** Accepted implementation baseline; verify on developer machine
- **Decision:** AGP 8.13.2, Gradle 8.14.9, Kotlin/Compose compiler plugin 2.5.0, JDK 17+ (JVM bytecode target 17), compile/target 36, min 26.
- **Compatibility basis:** Kotlin 2.5.0 is documented as fully supporting Gradle 8.14–9.8.1 and AGP 8.8.2–9.4.1. AGP 8.13 requires Gradle 8.13 or newer. The selected AGP/Kotlin/Gradle versions therefore overlap in the documented compatibility ranges.
- **Reason:** Use the latest stable Kotlin line while avoiding the AGP 9 built-in Kotlin migration path; retain a stable AGP 8.x Android DSL.
- **Consequence:** Verify Gradle Sync and Android Studio compatibility before merging. Revisit versions together, not independently.
