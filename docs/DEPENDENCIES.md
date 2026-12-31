# Dependencies and Toolchain

All dependency versions are centralized in `gradle/libs.versions.toml`.

| Dependency | Pinned version | Use |
|---|---:|---|
| Android Gradle Plugin | 8.13.2 | Android build |
| Gradle | 8.14.9 | Build runtime |
| Kotlin + Compose compiler plugin | 2.5.0 | Language and Compose compiler |
| Compose BOM | 2026.12.00 | Compose UI, Material 3, icons |
| Activity Compose | 1.13.0 | Activity integration |
| Navigation Compose | 2.10.2 | App navigation |
| Lifecycle | 2.11.0 | ViewModel and lifecycle-aware collection |
| DataStore Preferences | 1.3.0 | Local settings and profile storage |
| Coroutines | 1.10.2 | Async and Flow |
| JUnit | 4.13.2 | Local unit tests |
| AndroidX Test JUnit | 1.3.0 | Instrumentation tests |
| AndroidX Test Core | 1.7.0 | Instrumentation context |
| Espresso | 3.7.0 | Android UI test runtime |

No third-party calendar library was added. Persian date conversion is in `:core:time`. No Hilt, Room, WorkManager, networking, analytics, or image-loading library is added because P1/P2 do not require them.

The Gradle wrapper JAR could not be downloaded in the isolated environment. The included bootstrap scripts download the exact Gradle distribution configured in `gradle/wrapper/gradle-wrapper.properties`.
