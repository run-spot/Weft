# `:weft-navigation` Library

## Role

`weft-navigation` publishes Weft's shared Navigation 3 host, route serialization configuration, navigation controller, and default transitions at `run.thespot.weft:weft-navigation`.

## Entry points

- `WeftNavEntry.kt` defines the feature contribution contract; `WeftNavRoute.kt` pairs a route class with its serializer through `weftNavRoute<T>()`.
- `WeftNavHost.kt` aggregates entries and renders `NavDisplay`; app composition roots collect entries with `koin.getAll<WeftNavEntry>()`.
- `WeftNavController.kt` provides injected push, pop, and replacement operations, plus read-only `backStack` and `attached` streams, `publishBackStack`, and `awaitAttached` for callers that need the host's stack shape or readiness.
- `WeftNavTransitions.kt` defines the default transitions and platform predictive-pop contract.

## Dependencies

- Depends on: JetBrains Navigation 3, Compose, SavedState, and Kotlin Serialization.
- Depended on by: app navigation hosts and feature modules that implement `WeftNavEntry`.
- This library is Koin-free. Feature modules use Koin annotations, while the app aggregates their entries with `koin.getAll<WeftNavEntry>()`.
- Hierarchy: this leaf sits beside `:weft-core` and the capability leaves under [the repository guide](../AGENTS.md).

## Rules

- Keep route keys in their feature modules and contribute each route through `WeftNavEntry.routes` (`weftNavRoute<T>()`) and `WeftNavEntry.install`.
- Keep entry implementations in feature modules; each may use Koin `@Factory` and constructor injection for its dependencies.
- Keep the polymorphic `NavKey` serializer module derived from the collected entry contributions.
- Preserve the RunTheSpot-style 5% push/pop transitions and the platform-specific predictive-pop behavior.
- Keep Koin and app-specific dependencies out of this artifact.
- Treat `backStack` as a snapshot: publish a copy on attach, detach, and every mutation, and let a custom host call `publishBackStack` with its actual stack. `currentRoute` stays Compose state (`mutableStateOf`), because screen tracking reads it with `snapshotFlow`; do not replace it with a `StateFlow` delegate.

## Verification

- `./gradlew :weft-navigation:check`
- `./gradlew :weft-navigation:jvmTest`
- `./gradlew :weft-navigation:compileKotlinIosArm64`
- `./gradlew :weft-navigation:compileKotlinJvm`
- `./gradlew :weft-navigation:compileKotlinWasmJs`
- `./gradlew :weft-navigation:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-navigation:checkPomFileForAndroidPublication`
- `./gradlew :weft-navigation:checkPomFileForJvmPublication`
- `./gradlew :weft-navigation:checkPomFileForWasmJsPublication`
- `./gradlew verify` checks the navigation artifact in the coordinated BOM.
