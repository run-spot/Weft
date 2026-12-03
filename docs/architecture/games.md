# Games

Weft treats a game engine as a capability, not as a dependency. `:weft-core` owns a
provider-neutral game contract, an engine leaf implements it, and an app installs exactly one engine
for its runtime. The first implementation is `:weft-game:unity`; the contract is written so an
Unreal or Godot leaf can follow without changing a single screen.

## The contract in `:weft-core`

Package `run.thespot.weft.core.game`:

| Type | Responsibility |
| --- | --- |
| `WeftGameEngine` | Capability installed under `WeftGameEngine::class`: `id`, `displayName`, `createController()`, and `renderer`. Provider implementations declare this plugin type, so one runtime holds one engine. |
| `WeftGamePlugin<TConfig>` | Base class for an engine plugin: fixes the plugin type and keeps an empty install hook. A leaf supplies its configuration type, name, and `prepare`. |
| `WeftGameController` | The only object a screen talks to. Publishes `state: StateFlow<WeftGameState>`, `messages: Flow<WeftGameMessage>`, and exposes `sendMessage`, `pause`, `resume`, `unload`, `attachBridge`, and `receiveMessage`. |
| `WeftGameState` | `Initializing`, `Loading(progress)`, `Running`, `Paused`, `Error(message)`, `Unsupported(reason)`. |
| `WeftGameMessage` | `target`, `method`, `payload` - the three fields every engine bridge agrees on. |
| `WeftGameBridge` | Platform transport a controller drives: `send`, `pause`, `resume`, `dispose`. |
| `WeftGameView` / `rememberWeftGameController` | Compose entry points: the surface plus an optional HUD overlay, and a controller released when the composable leaves the tree. |

```kotlin
val weft = Weft {
    install(UnityGame) { autoPauseOnBackground = true }
}

WeftApp(weft) {
    val controller = rememberWeftGameController()
    WeftGameView(controller) {
        // HUD: ordinary Compose, above the engine surface.
        WeftButton(text = "Start", onClick = { controller.sendMessage("Session", "start") })
    }
}
```

`WeftGameView` composes the engine renderer first and the overlay second, so the HUD is normal Weft
UI in the same tree: it reads the app's design system, it is previewable, and it never needs a
platform view. Because the engine is resolved from `LocalWeft`, a preview or a UI test provides a
placeholder engine and never starts a player.

### Message flow

- **Outbound** (`WeftGameController.sendMessage`): delivered to the attached bridge immediately. A
  message sent before the player exists is held in a bounded queue and flushed when the bridge
  attaches, because a HUD often restores state before the surface is composed.
- **Inbound** (`WeftGameController.receiveMessage`): published on `messages` with a replay buffer, so
  a HUD that subscribes after the game already spoke still sees the first messages. A report that
  arrives after the screen closed is dropped.

### Lifecycle

`WeftGameController.unload()` is terminal: it releases the engine, drops queued messages, and
returns the controller to `Initializing`. `rememberWeftGameController` calls it from a
`DisposableEffect`, which is what stops a Unity player, its GL context, and its audio thread from
surviving a screen change. Apps do not call `unload` themselves; they call `pause`/`resume` when
they want manual control.

## `:weft-game:unity`

Targets Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM, and `wasmJs`. The artifact links
no Unity binary:

- **Android** reaches the Unity player reflectively from the `unityLibrary` AAR the app exports.
  Unity has moved the player between versions, so `AndroidUnityPlayer` resolves a candidate set
  instead of one exact signature: `UnityPlayerForActivityOrService` (where `UnityPlayer` itself is
  abstract) then `UnityPlayer`; an `(Activity)` then a `(Context)` constructor; the instance itself
  as a `View` then `getFrameLayout()`/`getView()`; and `onResume`/`onPause` then `resume`/`pause`.
  Message delivery stays strict (`UnitySendMessage` must resolve), while lifecycle calls are best
  effort. Confirm the candidate set against the exact Unity version the app exports during consumer
  validation.
- **iOS** renders the `UIView` an app-supplied `UnityFrameworkBridge` returns. `UnityFramework` is a
  per-project framework that an app links itself, so the bridge is the only place that can call
  `UnityFramework.getInstance()`.
- **Desktop JVM and Web** report `WeftGameState.Unsupported` with a reason and render a placeholder.
  A WebGL host would follow the same contract: `postMessage` payloads become `WeftGameMessage`
  values, and outbound messages go back to the canvas.

### Android integration (Unity as a Library)

1. In Unity, enable **Export Project** and build for Android. The export contains `unityLibrary` and
   `launcher`.
2. Add the exported module to the app build: either copy `unityLibrary` into the app repository as
   `:unityLibrary` and `implementation(project(":unityLibrary"))`, or import the AAR from
   `unityLibrary/libs/unity-classes.jar` plus the AAR under `unityLibrary/libs/`. Keep the module's
   `build.gradle` that Unity generated - it declares the `UnityPlayerActivity` dependency and the
   `unityStreamingAssets` packaging.
3. Set `android:extractNativeLibs="true"` only if the export expects it, and keep `arm64-v8a`
   (see **ABI and ProGuard** below).
4. Add the reverse channel to the game: a `MonoBehaviour` in the first scene calls
   `run.thespot.weft.game.unity.UnityGameChannel.reportReady` when the scene is up, and
   `reportMessage(target, method, payload)` for game-to-app messages. `reportLoading` and
   `reportError` cover the rest of the state machine.
5. Compose `WeftGameView` inside an `Activity` `setContent`. The surface needs an `Activity` context
   and reports an error state instead of a player when it gets an application context.

`UnityPlayer` must be created and driven on the UI thread, which the surface does. Unity starts its
player paused, so the surface resumes the player itself when the host resumes - not only when the
controller reaches `Running`, which the game reports later - and pauses it on
`Lifecycle.Event.ON_PAUSE`/`ON_STOP` unless `UnityGameConfig.autoPauseOnBackground` is false. The
controller's `pause`/`resume` follow as the HUD-facing signal.

### iOS integration (`UnityFramework.xcframework`)

1. In Unity, build for iOS and copy `UnityFramework.xcframework` into the app's Xcode target. Link it
   as **Embed & Sign** and keep `UnityFramework` in the app's Frameworks group.
2. Add one Swift type that conforms to `UnityFrameworkBridge` and forwards to the framework:
   `load(listener:)` calls `UnityFramework.getInstance()`, `runEmbedded()`, and returns
   `appController()?.rootView`; `send` calls `sendMessageToGO(withName:functionName:message:)`;
   `pause`/`resume` call `pause(true)`/`pause(false)`; `dispose` calls `unloadApplication()`.
3. Register it before the first game screen:
   `UnityFrameworkBridgeRegistry.shared.install(bridge: AppUnityBridge())`.
4. Forward Unity-to-app callbacks: a `[DllImport("__Internal")]` function in the Unity project calls
   the listener's `onMessage`, `onReady`, `onLoading`, and `onError`.
5. Keep the `UnityFramework` build settings (`GCC_PREPROCESSOR_DEFINITIONS`, `OTHER_LDFLAGS`) that the
   Unity export writes, and do not strip the framework.

The framework's view is loaded before the controller bridge is attached, so queued HUD messages are
flushed into a player that exists, and a failed load never leaves an attached bridge behind. Unity
reports from its own render thread, so the host hops every report and lifecycle command to the main
queue.

A surface composed before the bridge is registered reports `Unsupported` with the registration step,
so a missing bridge is visible as a message rather than a blank rectangle.

### ABI and ProGuard

- Ship `arm64-v8a` for modern devices. A 32-bit `armeabi-v7a` player only adds size when the app does
  not target 32-bit devices; the surface reports an error when the player class exists but native
  libraries are missing for the device ABI.
- Keep Unity's own `consumer-rules.pro`. Add app rules only for game classes the app itself
  references, and never strip `com.unity3d.player.**`: the library reaches it reflectively, so R8
  cannot see the reference:
  ```proguard
  -keep class com.unity3d.player.** { *; }
  -keep class com.unity3d.player.UnityPlayer { *; }
  ```
- The Weft artifact ships no rules that keep Unity classes, because an app without Unity must not pay
  for them; the app that exports the player owns the rules.

### Desktop and Web

`weft-game-unity` compiles and publishes for `jvm` and `wasmJs` so a shared composition root builds
everywhere. Both targets report `Unsupported`. A WebGL host is future work; the message contract
already fits `postMessage`, and a host must not pretend to run a player it does not have.

## One engine per runtime

`WeftGamePlugin` installs under `WeftGameEngine::class`, so installing a second engine fails with
`DuplicateWeftPluginException` before any plugin hook runs. The same rule that keeps one map provider
and one design system keeps one game engine: a screen resolves the capability, and the app decides
which engine provides it. Adding an Unreal or Godot leaf therefore does not touch a screen - it adds
another implementation of the same type.

## Verification

- `./gradlew :weft-core:jvmTest :weft-game:unity:jvmTest` - controller state machine, message
  routing, plugin registration, and the Desktop `Unsupported` runtime.
- `./gradlew :weft-game:unity:check` - Android and JVM tests plus publication metadata.
- `./gradlew :weft-game:unity:compileKotlinIosArm64 :weft-game:unity:compileKotlinIosSimulatorArm64` -
  Apple compilation (runs in the `verify-apple` CI job).
- `./gradlew verifyWeftGameLayout verifyWeftBomPublication` - namespace layout and BOM alignment.
