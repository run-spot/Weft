# `:weft-bom` Publication

## Role

`:weft-bom` publishes the `run.thespot.weft:weft-bom` Java Platform on a calendar version (`BOM_VERSION_NAME`, e.g. `2026.12.0`) while it aligns the semantic-versioned libraries (`VERSION_NAME`, e.g. `0.4.0`), the split Compose uses for `compose-bom`. It aligns `weft-core`, `weft-kakaomap`, `weft-navermap`, `weft-gps`, `weft-game-unity`, `weft-game-bevy`, `weft-audio-system`, `weft-login`, `weft-push`, `weft-bluetooth`, `weft-navigation`, `weft-webview`, `weft-billing`, `weft-ads`, `weft-media`, `weft-biometrics`, `weft-share`, and `weft-analytics`, plus `weft-live` while `weftLiveReleaseEnabled=true` (enabled in the checked-in release configuration). Map coordinates are configured by `:weft-map:kakaomap` and `:weft-map:navermap`; `:weft-map`, `:weft-sensor`, `:weft-game`, and `:weft-audio` are namespace projects. The Gradle plugin is excluded because plugin markers resolve through `pluginManagement` or the buildscript classpath, not the application library dependency graph.

## Entry points

- `build.gradle.kts` declares the `java-platform` and the `constraints` block that aligns every published leaf.
- `verifyWeftBomPublication` in the root build checks the generated BOM coordinates and the constrained artifact set.

## Dependencies

- Depends on: every constrained library project for its version; it has no runtime code of its own.
- Depended on by: applications that import `run.thespot.weft:weft-bom`; capability leaves never depend on it.

## Milestones

- **M0 — Build and publication skeleton:** active. The Java Platform declares constraints on the seven core/provider KMP library projects and `:weft-live`, and publishes a Maven BOM with shared metadata and signing.
- **M1 — Consumer validation:** import the published BOM in a separate Gradle consumer and confirm that all eight artifacts resolve without explicit versions.
- **M2 — Release hardening:** verify the `run.thespot` namespace, ensure all constrained artifacts are available at the BOM version, and review staged publication before the first release.

## Rules

- Keep this module metadata-only; do not add Kotlin, Java, or provider implementation sources.
- Keep the platform's own version on `BOM_VERSION_NAME` and the constraints on the release's `VERSION_NAME`; the POM check fails if either half drifts.
- Release the BOM and its constrained artifacts together.
- Do not stage or publish artifacts as part of verification.

## Verification

- `./gradlew :weft-bom:check`
- `./gradlew :weft-bom:generatePomFileForMavenPublication`
- `./gradlew verify` (also checks generated BOM coordinates and the eight current constraints)
