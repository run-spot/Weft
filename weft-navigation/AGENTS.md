# `:weft-navigation` Library

## Role

`weft-navigation` publishes Weft's shared Navigation 3 host, route serialization configuration, navigation controller, and default transitions at `run.thespot.weft:weft-navigation`.

## Entry points

- `WeftNavEntry.kt` defines the feature contribution contract; `WeftNavRoute.kt` pairs a route class with its serializer through `weftNavRoute<T>()`.
- `WeftNavHost.kt` aggregates entries and renders `NavDisplay`; app composition roots collect entries with `koin.getAll<WeftNavEntry>()`.
- `WeftNavController.kt` provides injected push, pop, and replacement operations, plus read-only `backStack` and `attached` streams, `publishBackStack`, and `awaitAttached` for callers that need the host's stack shape or readiness. Its interceptor list and `lastRefusal` report what an app's `WeftNavInterceptor` did with a request.
- `WeftNavInterceptor.kt` defines the synchronous veto/rewrite contract: `WeftNavInterceptor`, `WeftNavInterception` (`Allow`/`Redirect`/`Refuse`), `WeftNavOrigin` (`Feature`/`DeepLink`/`Push`/`Host`), and `WeftNavRefusal` (`Refused`/`Redirected`).
- `WeftNavResult.kt` defines results travelling back down the stack: `WeftNavResult` (`Value`/`Cancelled`/`TimedOut`/`Failed`), `WeftNavResultRegistry` (`newToken`/`await`/`deliver`/`cancel`/`cancelAll`), the `WeftNavController.popWithResult` extension, and `rememberWeftNavResult`.
- `WeftHostBackInput.kt` connects embedded host buttons and gesture events through `WeftHostBackEffect`.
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
- Keep a result token in the app's own route (a `@Serializable` field made with `rememberSaveable`), because a library wrapper would not reach the entry provider a feature registered by class. A token is single-shot: the first `await` that receives a value consumes it, a delivered value cannot be overwritten, and `cancel` never overrides a delivered value.
- Keep `newToken`, `deliver`, `cancel`, `cancelAll`, and the collection of `await` on the composition (main) thread: the registry has no locks and `await` mutates it on resume, like `publishBackStack`. Do not call `cancelAll` from `WeftNavHost` dispose — it detaches on every configuration change. Abandoning a request is an explicit `cancel`; `rememberWeftNavResult` does not cancel on dispose unless the caller passes `cancelOnDispose = true`.
- Consume a result in a ViewModel (`viewModelScope`) when it must survive the screen being covered or rotated; a screen-level `rememberWeftNavResult` is enough for a collector that composes again. A child closed with `pop()`, system back, or `replaceAll` cannot be tied to its request — callers that must know use `await(timeoutMillis)` and treat `Cancelled`/`TimedOut` as UI state.
- Keep interceptors synchronous, non-blocking, and non-reentrant: they run on the caller's thread before the stack changes, must not call back into the controller, and must not suspend or wait. The chain runs in list order, the first answer that is not `Allow` decides, and the stack changes once for the final route. Do not intercept `pop()`, and do not add a clear API for `lastRefusal` — every request rewrites it and `detach` clears it.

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
