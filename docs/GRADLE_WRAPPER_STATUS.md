# Gradle bootstrap and wrapper status

- Pinned distribution: Gradle **8.14.9 binary** at the official `services.gradle.org` distribution URL.
- Official binary ZIP SHA-256: `a74b0d619ee5e00f660528209c00d653b176ff2bdd98f449573c5817c74cb8ff`.
- Official Gradle 8.14.9 wrapper JAR SHA-256: `ad16bca46cb71bb5887c546860d93992aeee35c1fdaf4a242b0a612375d937e0`.
- Added `distributionSha256Sum` and `gradle-wrapper.jar.sha256`. The custom Unix and Windows bootstrap scripts now verify the downloaded distribution ZIP before extraction and cache it only with the matching checksum stamp.

## Important limitation

This project still does **not** contain `gradle/wrapper/gradle-wrapper.jar`. The current `gradlew` and `gradlew.bat` are custom bootstrap scripts that download and invoke the pinned Gradle distribution; they are not the standard Gradle Wrapper scripts and do not use `GradleWrapperMain`.

The authoring environment has no installed Gradle, and attempting to reach `services.gradle.org` failed DNS resolution. Therefore the official wrapper JAR could not be generated through Gradle's `wrapper` task or fetched and verified here. Do not describe the standard wrapper as fixed or the Android build as verified.

When a machine with Gradle 8.14.9 and network access is available, generate the standard wrapper with:

```bash
gradle wrapper --gradle-version 8.14.9 --distribution-type bin
```

Then verify the generated `gradle-wrapper.jar` against the official checksum above, retain `distributionSha256Sum`, and run `./gradlew --version` plus the Android build/test tasks. The official checksum reference is the [Gradle release checksum page](https://gradle.org/release-checksums/).

## Retry result — 2026-12-31

The project bootstrap was executed again with `./gradlew :app:assembleDebug --no-daemon`. It correctly attempted to download the pinned distribution, but DNS resolution for `services.gradle.org` failed on every retry. `apt-get update` also failed to resolve Debian repositories, so installing Gradle from apt is not possible in this environment. No Android SDK, `sdkmanager`, `adb`, or cached Gradle distribution is present. The Android build remains blocked and unverified.
