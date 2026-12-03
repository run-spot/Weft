# `:weft-game:unity` Library

## Role

`weft-game-unity` is the Unity implementation of the shared `WeftGameEngine` capability defined in
`:weft-core`. It publishes as `run.thespot.weft:weft-game-unity` and is version-aligned by
`:weft-bom`. It targets Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (`jvm`), and the
browser (`wasmJs`).

The artifact links no Unity binary. A Unity Android export ships its own `unityLibrary` AAR with
`com.unity3d.player.UnityPlayer`, and an iOS export ships `UnityFramework.framework`; both are
produced per project and linked into the consuming app. This module therefore reaches the Android
player through reflection, hosts the `UIView` an app-supplied `UnityFrameworkBridge` returns on iOS,
and reports `WeftGameState.Unsupported` on Desktop and Web, so every target compiles, tests, and
publishes without a player.

## Entry points

- `UnityGame.kt` exposes the `UnityGame` plugin, its `UnityGameConfig`, and the engine that creates
  controllers and renders `UnityGamePlatformSurface`.
- `UnityGamePlatform.kt` is the common boundary: `expect` surface and `expect` initial state, with
  Android, iOS, JVM, and Wasm actuals beside it.
- `AndroidUnityPlayer.kt` reflects `UnityPlayer` (constructor, `UnitySendMessage`, `pause`,
  `resume`, `destroy`) and `UnityGameChannel.kt` is the static reverse channel a Unity C# script
  calls to report readiness, progress, errors, and messages.
- `UnityFrameworkBridge.kt` (iOS) declares the app-supplied `UnityFrameworkBridge` and
  `UnityFrameworkListener` pair plus `UnityFrameworkBridgeRegistry`; `IosUnityGameHost.kt` hosts the
  framework view and follows application lifecycle notifications.
- `koin/UnityGameWeftContribution.kt` installs the engine for apps that collect `WeftContribution`.

## Dependencies

- Depends on: `:weft-core` for `WeftGameEngine`, the controller, state, message, and bridge
  contracts; Koin annotations for the contribution; `lifecycle-runtime-compose` on Android for
  `LocalLifecycleOwner`.
- Depended on by: applications that select Unity as their game engine. Never depend on another
  engine leaf or on an app's Unity export.
- Hierarchy: this leaf sits under [the game namespace guide](../AGENTS.md) and the
  [repository guide](../../AGENTS.md).

## Rules

- One engine per runtime: the plugin installs under `WeftGameEngine::class`, so a second engine fails
  with `DuplicateWeftPluginException`. Do not add a fallback that silently replaces it.
- Keep `com.unity3d.player`, `UnityFramework`, `UIView`, and `Activity` types in the platform source
  sets. `commonMain` may name only `:weft-core` contracts.
- Treat player reflection as best effort for lifecycle calls and strict for message delivery: a Unity
  version without `pause()` keeps running, while a missing `UnitySendMessage` surfaces as
  `WeftGameState.Error` with the wiring step the app must fix.
- Destroy the player exactly once. `AndroidUnityPlayer.dispose()` and
  `IosUnityFrameworkGameBridge.dispose()` are idempotent because both the surface release and the
  controller unload reach them.
- Never hold an `Activity` or a `UIView` after the surface is released, and keep the reverse channel
  detached so a late Unity message is dropped instead of crashing the engine thread.
- Ship no credential, app key, or Unity license value. The engine needs none; an app that adds one
  keeps it in its own build configuration.
- Report `Unsupported` honestly on Desktop and Web. Do not pretend to load a player that does not
  exist for the target.

## Verification

- `./gradlew :weft-game:unity:check`
- `./gradlew :weft-game:unity:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-game:unity:checkPomFileForJvmPublication`
- `./gradlew :weft-game:unity:checkPomFileForWasmJsPublication`
- `./gradlew :weft-game:unity:compileKotlinIosArm64 :weft-game:unity:compileKotlinIosSimulatorArm64`
- `./gradlew verifyWeftGameLayout`

See [`docs/architecture/games.md`](../../docs/architecture/games.md) for the engine contract, the
platform bridges, and the consumer integration steps.
