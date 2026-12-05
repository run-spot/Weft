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
and runs the game's Web export where no native player exists: the browser mounts a Unity WebGL build
on a DOM canvas, and Desktop hosts the same build in the operating system's web view from
`:weft-webview`. A Desktop or Web surface whose `UnityGameConfig.web` names no build reports
`WeftGameState.Unsupported`, so every target compiles, tests, and publishes without a player.

## Entry points

- `UnityGame.kt` exposes the `UnityGame` plugin, its `UnityGameConfig`, and the engine that creates
  controllers and renders `UnityGamePlatformSurface`.
- `UnityGameConfig.kt` holds platform-neutral settings: `autoPauseOnBackground` and the
  `web: UnityWebConfig` block a Web or Desktop target boots from.
- `UnityWebConfig.kt` carries the WebGL export: `loaderUrl`, `dataUrl`, `frameworkUrl`, `codeUrl`,
  an optional `streamingAssetsUrl`, product metadata, the `hostingUrl` page a Desktop app already
  serves, and the game object a build exposes for pause and resume. `missingBuildSetting()`,
  `isConfigured()`, and `documentBaseUrl()` are the pure functions a surface and a test read.
- `UnityWebRuntime.kt` is the shared JavaScript: the `window.__weftUnity` runtime, the generated
  Desktop page, the boot/adopt/send/pause/quit scripts, and `jsStringLiteral`. It is plain strings
  in `commonMain`, so no DOM type crosses into the shared source set.
- `UnityWebProtocol.kt` is the wire format: newline-delimited JSON records (`ready`, `loading`,
  `error`, `message`) decoded into `UnityBridgeEvent`, with unroutable records dropped.
- `UnityWebBridge.kt` holds `UnityWebBridgeSession`, which applies reports to the controller, and
  `QueuedUnityBridge`, the bridge that holds messages until a build reports readiness.
- `UnityGamePlatform.kt` is the common boundary: `expect` surface and `expect` initial state, with
  Android, iOS, JVM, and Wasm actuals beside it.
- `AndroidUnityPlayer.kt` reflects `UnityPlayer` (constructor, `UnitySendMessage`, `pause`,
  `resume`, `destroy`) and `UnityGameChannel.kt` is the static reverse channel a Unity C# script
  calls to report readiness, progress, errors, and messages.
- `UnityFrameworkBridge.kt` (iOS) declares the app-supplied `UnityFrameworkBridge` and
  `UnityFrameworkListener` pair plus `UnityFrameworkBridgeRegistry`; `IosUnityGameHost.kt` hosts the
  framework view and follows application lifecycle notifications.
- `UnityGamePlatform.wasmJs.kt` and `UnityWebDom.wasmJs.kt` place the DOM canvas over Compose's
  bounds and poll the runtime; `UnityGamePlatform.jvm.kt`, `DesktopUnityWebSurface.kt`,
  `DesktopUnityPageSession.kt`, and `DesktopUnityHost.kt` host the build in the Desktop web view.
  `DesktopUnityHost` is the seam a future native offscreen-texture player (`.app`, `.exe`) plugs into.
- `koin/UnityGameWeftContribution.kt` installs the engine for apps that collect `WeftContribution`.

## Dependencies

- Depends on: `:weft-core` for `WeftGameEngine`, the controller, state, message, and bridge
  contracts; Koin annotations for the contribution; `lifecycle-runtime-compose` on Android for
  `LocalLifecycleOwner`; `kotlinx-serialization-json` for the WebGL configuration and the bridge
  records; `:weft-webview` on Desktop for the operating system's own web view.
- Depended on by: applications that select Unity as their game engine. Never depend on another
  engine leaf or on an app's Unity export.
- Hierarchy: this leaf sits under [the game namespace guide](../AGENTS.md) and the
  [repository guide](../../AGENTS.md).

## Rules

- One engine per runtime: the plugin installs under `WeftGameEngine::class`, so a second engine fails
  with `DuplicateWeftPluginException`. Do not add a fallback that silently replaces it.
- Keep `com.unity3d.player`, `UnityFramework`, `UIView`, `Activity`, `WKWebView`, and DOM types in
  the platform source sets. `commonMain` may name only `:weft-core` contracts and plain strings; the
  JavaScript runtime and its scripts are text, not browser bindings.
- Treat player reflection as best effort for lifecycle calls and strict for message delivery: a Unity
  version without `pause()` keeps running, while a missing `UnitySendMessage` - like a WebGL build
  that rejects a `SendMessage` - surfaces as `WeftGameState.Error` with the wiring step the app must
  fix.
- Destroy the player exactly once. `AndroidUnityPlayer.dispose()`,
  `IosUnityFrameworkGameBridge.dispose()`, and `QueuedUnityBridge.dispose()` are idempotent because
  both the surface release and the controller unload reach them, and `__weftUnity.quit()` is
  likewise a no-op after the first call.
- Never hold an `Activity`, a `UIView`, or a `WeftWebViewController` after the surface is released,
  and keep the reverse channel detached so a late Unity message is dropped instead of crashing the
  engine thread.
- Ship no credential, app key, or Unity license value. The engine needs none; an app that adds one
  keeps it in its own build configuration. A build URL is not a secret, but a signed one that grants
  time-limited access belongs in the app's own configuration.
- Report `Unsupported` honestly when a Desktop or Web surface names no WebGL build, and name the
  property that is missing. Do not pretend to load a player or a build that does not exist, and do
  not swap in a placeholder that hides the missing configuration.
- Keep the WebGL message contract in one place: the runtime in `UnityWebRuntime.source`, the record
  shape in `UnityWebProtocol`, and the `.jslib` functions documented in
  [`docs/architecture/games.md`](../../docs/architecture/games.md). A change to one without the
  other silently stops the game from talking to the HUD.

## Verification

- `./gradlew :weft-game:unity:check`
- `./gradlew :weft-game:unity:checkPomFileForKotlinMultiplatformPublication`
- `./gradlew :weft-game:unity:checkPomFileForJvmPublication`
- `./gradlew :weft-game:unity:checkPomFileForWasmJsPublication`
- `./gradlew :weft-game:unity:compileKotlinIosArm64 :weft-game:unity:compileKotlinIosSimulatorArm64`
- `./gradlew verifyWeftGameLayout`

See [`docs/architecture/games.md`](../../docs/architecture/games.md) for the engine contract, the
platform bridges, the WebGL integration steps, and the consumer integration steps.
