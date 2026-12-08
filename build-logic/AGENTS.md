# Build Logic

## Role

`build-logic` owns the shared Gradle conventions for Weft's published KMP libraries and Gradle plugin.

## Entry points

- `weft.kmp-library.gradle.kts` sets the KMP targets, toolchain, and publication conventions every library module applies.
- `weft.kmp-desktop.gradle.kts` adds opt-in JVM 17 and Browser/Wasm targets for Desktop and Web-enabled modules.
- `weft.compose.gradle.kts`, `weft.koin.gradle.kts`, `weft.jvm.gradle.kts`, and `weft.maven-publish.gradle.kts` each add one convention; a module build file applies the ones it needs and never repeats their setup.

## Dependencies

- Depends on: the Gradle, Kotlin, Android, and version-catalog baseline only.
- Depended on by: every Gradle project in this build; one convention change reaches all of them at once.

## Milestones

- **M0 — Convention baseline:** pin Kotlin, AGP, and publishing plugin versions; configure Android and Apple targets; centralize Maven POM metadata and signing.
- **M1 — Consumer validation:** add compile and publication checks against a real library API and a separate Gradle consumer.
- **M2 — Release hardening:** review namespace ownership, credentials, signing rotation, and release automation before the first Central deployment.

## Rules

- Keep cross-module defaults here and module-specific API or SDK choices in the owning library.
- Keep the Apple target list aligned with what Compose Multiplatform publishes: `iosArm64` and `iosSimulatorArm64`. `iosX64` is not published by Compose and was removed from the shared convention.
- A module that uses Compose API applies `weft.compose`; a JVM Gradle plugin module applies `weft.jvm`. Do not repeat the compiler or toolchain setup in a module build file.
- A KMP module that declares Koin definitions applies `weft.koin`. Keep the compiler plugin routed through this included build so the Kotlin Gradle Plugin and Koin plugin share their build classloader.
- Koin Compiler Plugin 1.3.0-Beta1 is the first plugin line that supports Kotlin 2.5.0 (1.2.4 and earlier crash on a `@Module` class and mis-report `singleOf`-family definitions); it is a beta, so keep the exact version pinned and re-check it when 1.3.0 goes stable.
- Never put publishing credentials or signing keys in the repository.
- Maven Central uploads are released automatically from a version tag by `.github/workflows/publish.yml`; keep credentials and signing keys out of tracked files, and never reuse a published version because Central coordinates are immutable.
- Record official sources and a review date when changing toolchain versions.

## Verification

- `./gradlew verify`
- `./gradlew :weft-map:tasks`
- `./gradlew :weft-gradle-plugin:check`
