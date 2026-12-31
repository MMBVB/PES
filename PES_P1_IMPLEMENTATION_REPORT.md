# PES — P1 Implementation Report

**Version:** 1.0  
**Scope:** Foundation & Design System  
**Status:** Source implementation prepared; build/test sign-off blocked by isolated environment limitations.

## 1. Executive summary

A clean Android project has been created from zero. It has no dependency on the previous PES source. The implementation includes the Android application shell, multi-module boundaries, Compose design system, Persian RTL Home and Settings screens, Navigation Compose, one persistent user preference, test sources, security notes, and architecture decision records.

The project is not represented as build-verified: the authoring container has JDK 21 but no Android SDK, adb, installed Gradle, or outbound DNS. The pinned Gradle bootstrap was attempted and failed because `services.gradle.org` could not be resolved. No APK was produced.

## 2. Implemented packages

### P1.1 — Project Bootstrap

- Root Gradle Kotlin DSL project and Version Catalog.
- Modules: `:app`, `:core:designsystem`, `:feature:home`, `:feature:settings`.
- Application ID: `com.pes.evolution`.
- Namespace: `com.pes.app`.
- Build types: debug and release; release enables R8 and resource shrinking.
- minSdk 26, compileSdk 36, targetSdk 36 (ADR-012 records these as proposed baseline values pending director confirmation).
- `.gitignore`, `gradle.properties`, pinned Gradle distribution metadata, Linux/Windows bootstrap scripts.

**Wrapper caveat:** the standard `gradle-wrapper.jar` could not be downloaded in this isolated environment. The included `gradlew` and `gradlew.bat` are self-bootstrapping scripts that download and execute the pinned Gradle 8.14.9 distribution. If the technical director requires the official wrapper JAR, generate it with `gradle wrapper` on a connected machine and replace these scripts before merge.

### P1.2 — Architecture Foundation

- `PESApplication` and `MainActivity`.
- Navigation composition root in `PESNavHost`.
- Home and Settings state managed by ViewModels and `StateFlow`.
- Immutable UI state data classes.
- Manual dependency construction; Hilt intentionally excluded because one repository and two ViewModels do not justify generated DI infrastructure at P1 scale.
- Settings read/write errors are represented in UI state; cancellation is rethrown.

### P1.3 — Design System & RTL

- PES palette tokens: Midnight Navy, Soft Teal, Warm Sand, Soft White, and supporting surface/text tokens.
- Typography, shapes, spacing, theme, shared card and section-title components.
- Noto Sans Arabic UI Regular/Bold bundled in the design-system module, with its copyright/license notice.
- Persian-first RTL layout direction, explicit LTR styling for brand/package identifiers, and Persian/Latin clock digits.

### P1.4 — Navigation & Initial Experience

- Real Home and Settings destinations using Navigation Compose.
- Home includes branded header, greeting, Tehran-local weekday/time, a clearly marked sample focus item, honest empty progress state, future feature placeholders, and future companion area.
- No fake user metrics or inferred personal data are displayed.
- Settings includes a real persisted Persian-digit preference, language/RTL information, and product version information.
- Preferences DataStore stores only the non-sensitive `use_persian_digits` setting.

### P1.5 — Quality & Delivery

- Unit test sources for route uniqueness, Home state, and Settings ViewModel behavior.
- Instrumented test sources for navigation/back behavior and real DataStore persistence.
- Architecture, security, dependencies, test report, and ADR documents.
- Static XML/TOML/Gradle shell checks completed (see below).

## 3. Module structure

```text
PES/
├── app/
├── core/
│   └── designsystem/
├── feature/
│   ├── home/
│   └── settings/
├── gradle/
├── docs/
│   ├── adr/
│   └── licenses/
├── PES_P1_IMPLEMENTATION_REPORT.md
├── README.md
├── settings.gradle.kts
└── build.gradle.kts
```

`:feature:settings` is an intentional addition to the initial skeleton because Settings is an independently navigable P1 feature with its own ViewModel and persisted preference. No empty future modules were created.

## 4. Dependency and toolchain baseline

| Component | Version |
|---|---:|
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.14.9 |
| Kotlin + Compose compiler plugin | 2.5.0 |
| Compose BOM | 2026.12.00 |
| Navigation Compose | 2.10.2 |
| Lifecycle | 2.11.0 |
| Activity Compose | 1.13.0 |
| Preferences DataStore | 1.3.0 |
| kotlinx-coroutines | 1.10.2 |
| JDK runtime | 17 minimum; 21 suitable |
| JVM bytecode target | 17 |
| Android SDK | compile/target 36; min 26 |

Kotlin 2.5.0's documented Gradle/AGP compatibility range overlaps with AGP 8.13.2 and Gradle 8.14.9. AGP 8.13 requires Gradle 8.13 or newer. Sources are linked in `docs/DEPENDENCIES.md`.

## 5. Architecture decisions

- **DI:** no Hilt in P1; manual wiring is sufficient at current scale.
- **Navigation:** Navigation Compose with centralized string routes; no argument-bearing routes currently justify serialization-based typed routes.
- **Room:** excluded; there is no real relational domain data in P1.
- **DataStore:** included for the one real display preference.
- **Time:** `Asia/Tehran`; runtime uses `java.time`; future instants must be stored as UTC `Instant`; date-only values remain separate.
- **Persian calendar:** Jalali conversion/UI deferred to P2.
- **Security:** no network permission, secrets, sensitive data, analytics, or background worker; backup disabled.
- **Font:** Noto Sans Arabic UI Regular/Bold, OFL-1.1 notice included.

See `docs/adr/` for the decision records.

## 6. Static checks actually performed

| Check | Result |
|---|---|
| All project XML parsed with Python XML parser | PASS |
| Version Catalog parsed with Python TOML parser | PASS |
| Every included Gradle module has a build script | PASS |
| App manifest contains no INTERNET permission | PASS |
| Backup disabled in app manifest | PASS |
| No TODO/FIXME markers in Kotlin/Gradle source | PASS |
| POSIX bootstrap script syntax (`sh -n`) | PASS |
| Gradle bootstrap attempt | BLOCKED: DNS failure resolving `services.gradle.org` |

The standalone Kotlin CLI in the environment is 1.9.0 and lacks Android/Compose dependencies; it is not suitable for compiling this Kotlin 2.5.0 Android project. No Kotlin compile, Gradle Sync, Android build, JVM test, instrumentation test, device run, or APK generation is claimed as successful.

## 7. Required technical director review

1. Confirm `applicationId = com.pes.evolution`.
2. Confirm proposed SDK baseline: minSdk 26, compileSdk/targetSdk 36.
3. Confirm acceptance of the extra `:feature:settings` module.
4. Confirm acceptance of Noto Sans Arabic UI as the initial Persian UI font.
5. Confirm the self-bootstrapping Gradle scripts are acceptable for this handoff, or require the official Gradle wrapper JAR to be generated on a connected machine.

## 8. Required developer-machine verification

Run the following on a connected Android development machine with Android SDK Platform 36 installed:

```bash
./gradlew --version
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest
```

Then install and visually inspect `app/build/outputs/apk/debug/app-debug.apk`, especially RTL, mixed Persian/Latin text, small-screen layout, system Back, and persistence after process restart.

## 9. Delivery status

- Source project: prepared.
- README: included.
- Architecture report: included.
- Dependency/version inventory: included.
- Security report: included.
- ADRs: included.
- Test report: included, with blocked/unrun tests explicitly marked.
- ZIP: generated separately as `PES_Android_P1_v1.zip`.
- APK: not generated because Android SDK/build tools and network access were unavailable.

**This is a source handoff for technical review, not a build-verified release candidate.**
