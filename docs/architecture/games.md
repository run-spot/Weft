# Games

Weft treats a game engine as a capability, not as a dependency. `:weft-core` owns a
provider-neutral game contract, an engine leaf implements it, and an app installs exactly one engine
for its runtime. `:weft-game:unity` was the first implementation and `:weft-game:bevy` is the
second; the contract is written so an Unreal or Godot leaf can follow without changing a single
screen.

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
- **Desktop JVM and Web** run the game's Web export. The browser mounts the Unity WebGL build on a
  DOM `<canvas>`; Desktop hosts the same build in the operating system's web view through
  `:weft-webview`. Both exchange the same records as the native bridges: `ready`, `loading`,
  `error`, and `message` in, `SendMessage` out.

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

### Desktop and Web (Unity WebGL)

`weft-game-unity` compiles and publishes for `jvm` and `wasmJs` so a shared composition root builds
everywhere. Where no native player exists, the app supplies the game's Web export through
`UnityGameConfig.web`:

```kotlin
val weft = Weft {
    install(UnityGame) {
        web.loaderUrl = "https://cdn.example.com/game/Build/game.loader.js"
        web.dataUrl = "https://cdn.example.com/game/Build/game.data"
        web.frameworkUrl = "https://cdn.example.com/game/Build/game.framework.js"
        web.codeUrl = "https://cdn.example.com/game/Build/game.wasm"
    }
}
```

- **Web (`wasmJs`)** creates a DOM `<canvas>` above the Compose canvas and aligned with the game
  surface's bounds, installs the Weft runtime, and calls `createUnityInstance` on it. `Loading`
  progress comes from Unity's own `onProgress`, `Ready` from the resolved instance, and `Error` from
  a rejected boot or a `SendMessage` Unity refuses.
- **Desktop (`jvm`)** generates a page with the same runtime and boots the build in the operating
  system's web view (`WKWebView`, `WebView2`, `WebKitGTK`). The page is loaded with
  `UnityWebConfig.documentBaseUrl()` as its base URL so the build's `fetch` calls share its origin.
  An app that already serves a page sets `web.hostingUrl` instead; that page must either boot through
  the runtime or assign `window.unityInstance`, and the surface reports the exact fix when it does
  neither.
- **Unconfigured** Desktop and Web surfaces report `WeftGameState.Unsupported` naming the first
  missing property (`UnityGameConfig.web.loaderUrl` on a fresh configuration) and draw the
  placeholder. Android and iOS ignore the block because they link their own player.
- **HUD layering**: the game surface is a platform view above Compose on both targets, so a
  `WeftGameView` overlay drawn by Compose stays behind it there. A HUD that must sit above the game
  belongs in the Unity build; on Android and iOS the Compose overlay stays on top as before.

#### The `.jslib` bridge

A WebGL build reports into Weft through one file, `Assets/Plugins/WebGL/WeftUnity.jslib`:

```javascript
mergeInto(LibraryManager.library, {
  WeftUnity_ReportReady: function () {
    if (window.__weftUnity) window.__weftUnity.reportReady();
  },
  WeftUnity_ReportProgress: function (progress) {
    if (window.__weftUnity) window.__weftUnity.reportProgress(progress);
  },
  WeftUnity_ReportError: function (message) {
    if (window.__weftUnity) window.__weftUnity.reportError(UTF8ToString(message));
  },
  WeftUnity_ReportMessage: function (target, method, payload) {
    if (window.__weftUnity) {
      window.__weftUnity.reportMessage(
        UTF8ToString(target), UTF8ToString(method), UTF8ToString(payload));
    }
  }
});
```

C# declares the same entry points and calls them from the first scene:

```csharp
public static class WeftUnityWebBridge {
    [System.Runtime.InteropServices.DllImport("__Internal")]
    private static extern void WeftUnity_ReportReady();
    [System.Runtime.InteropServices.DllImport("__Internal")]
    private static extern void WeftUnity_ReportProgress(float progress);
    [System.Runtime.InteropServices.DllImport("__Internal")]
    private static extern void WeftUnity_ReportError(string message);
    [System.Runtime.InteropServices.DllImport("__Internal")]
    private static extern void WeftUnity_ReportMessage(string target, string method, string payload);

    public static void ReportReady() => WeftUnity_ReportReady();
    public static void ReportProgress(float progress) => WeftUnity_ReportProgress(progress);
    public static void ReportError(string message) => WeftUnity_ReportError(message);
    public static void ReportMessage(string target, string method, string payload) =>
        WeftUnity_ReportMessage(target, method, payload);
}
```

The runtime queues each report as one JSON record and Kotlin polls that queue:

| Record | Effect |
| --- | --- |
| `{"type":"ready"}` | `WeftGameState.Running`; messages held by the bridge are delivered. |
| `{"type":"loading","progress":0.4}` | `WeftGameState.Loading(0.4f)`; a missing or non-finite value becomes `Loading(null)`. |
| `{"type":"error","message":"…"}` | `WeftGameState.Error(message)`. |
| `{"type":"message","target":"Hud","method":"score","payload":"7"}` | One `WeftGameMessage` on `WeftGameController.messages`; an empty target or method is dropped. |

Outbound messages go the other way through `unityInstance.SendMessage(target, method, payload)`,
with every field quoted by `UnityWebRuntime.jsStringLiteral`, so a payload containing quotes,
backslashes, newlines, or `</script>` cannot become code in the page.

Unity WebGL has no portable pause call. `WeftGameController.pause()`/`resume()` are best effort:
the runtime tries `SetPause`, then the module's own pause hook, then a game object named in
`UnityWebConfig.pauseGameObject`. A build without any of them keeps rendering while the HUD reads
`Paused`, which the configuration documented on `pauseGameObject` states plainly.

The artifact still ships no build, and a surface must never pretend to run a build it does not
have: an empty `web` block reports `Unsupported` with the missing property.

## `:weft-game:bevy`

Bevy is the second engine leaf and the first one whose runtime is Rust. It targets Android, iOS
(`iosArm64`, `iosSimulatorArm64`), Desktop JVM, and `wasmJs`, and the two mobile targets have a
runtime:

| Target | Behaviour |
| --- | --- |
| Android | A `SurfaceView` hands its `ANativeWindow` to `libweft_bevy_runtime.so`, which runs a normal Bevy app on its own thread with `ScheduleRunnerPlugin` and wgpu (`Vulkan`) presenting into that window. |
| iOS | An `MTKView` hands its `UIView` to `weft_bevy_runtime.xcframework`, which runs the same app on its own thread with wgpu (`Metal`) presenting into the view's `CAMetalLayer`. |
| Desktop, Web | `WeftGameState.Unsupported` with a reason naming the platform; `WeftGameView` draws the placeholder. |

```kotlin
val weft = Weft {
    install(BevyGame) {
        autoPauseOnBackground = true
        initialSpeed = 1f
        initialColor = "#ff7a1a"
    }
}
```

The leaf ships no engine binary. The crate in `weft-game/bevy/runtime/` is cross-compiled by the app,
not by the published artifact:

```sh
./gradlew :weft-game:bevy:buildBevyRust                 # debug, build/rust/jniLibs/arm64-v8a
./gradlew :weft-game:bevy:buildBevyRust -PweftBevyRustRelease=true
./gradlew :weft-game:bevy:buildBevyRustIos              # debug, build/rust/ios/weft_bevy_runtime.xcframework
```

`runtime/scripts/build-android.sh` resolves `cargo`, `cargo-ndk`, and the NDK, prints a `SKIP` line
and exits 0 when any of them is missing, and strips the `.so` afterwards. The consuming app adds the
output to its own `jniLibs` (the demo asks for `weft-game/bevy/build/rust/jniLibs`) and packages
`arm64-v8a`. A machine that only builds and publishes the Kotlin leaf therefore never needs Rust, and
`check`, the POM checks, and the non-mobile targets run without it.

`runtime/scripts/build-ios.sh` builds the device and Apple Silicon simulator slices and packs both
into one `.xcframework` (they share `arm64` but not a platform, so one `lipo` cannot hold them). It
exits 0 with a `SKIP` line off macOS or without the two `aarch64-apple-ios*` Rust targets or Xcode.
The app links that xcframework into the target that hosts the surface:

```kotlin
// In the app's own build, not in this leaf: the path is wherever buildBevyRustIos wrote it. The
// static library carries no link directives of its own, so the frameworks wgpu's Metal backend uses
// are listed here too.
iosArm64 {
    binaries.framework {
        linkerOpts(
            "<repo>/weft-game/bevy/build/rust/ios/weft_bevy_runtime.xcframework/ios-arm64/libweft_bevy_runtime.a",
            "-framework", "Metal",
            "-framework", "MetalKit",
            "-framework", "QuartzCore",
            "-framework", "CoreGraphics",
            "-framework", "UIKit",
            "-framework", "Foundation",
        )
    }
}
```

Because `runtime/weft_bevy_ios.def` declares no `staticLibraries`, the klib carries the bindings and
no absolute path, and compiling or publishing this leaf never needs Rust. The cost is that an app
which links no runtime fails at its own link step (`Undefined symbol: _weft_bevy_ios_create`) instead
of drawing a surface; that is the iOS counterpart of the `.so` load error and it is deliberate.

Replacing the `.so` in an installed app needs a clean assemble: an incremental `assembleDebug`
reuses the previous native-library offset and pads the APK with a hole of the old size. Load failures
whose message names the missing library, a JNI symbol mismatch, or a device without Vulkan reach the
HUD as `WeftGameState.Error` instead of a black rectangle.

### The JNI ABI

`BevyNative` (Android) declares the entry points; `runtime/src/ffi.rs` exports them under the JVM
names the class produces (`Java_run_thespot_weft_game_bevy_BevyNative_<method>`). Renaming the class,
the package, or making them `internal` changes those names, and `System.loadLibrary` then fails at
runtime rather than at build time.

| Entry point | Effect |
| --- | --- |
| `nativePrepare(AssetManager)` | Installs the `AAssetManager` the scene reads packaged assets through. |
| `nativeCreate(surface, width, height, density, configJson, callback)` | Takes `ANativeWindow_fromSurface`, builds the world from `configJson`, and starts the loop thread. |
| `nativeSurfaceChanged(width, height)` | Queues a resolution change the loop applies on its next frame. |
| `nativeSurfaceDestroyed()` | Stops the loop and releases the `ANativeWindow`; the next surface builds a fresh world. |
| `nativePause()` / `nativeResume()` | Stops and continues frame consumption while keeping the world. |
| `nativeSend(target, method, payload)` | Queues one outbound message; the schedule drains the queue once per frame. |
| `nativeDestroy()` | Stops the loop and drops the callback reference. |
| `nativeIsRunning()` / `nativeVersion()` | Diagnostics. |

The reverse channel is `BevyNativeCallback`, which hops to the main looper before it touches the
controller: `onReady` → `WeftGameState.Running`, `onFrame` → `BevyRuntime.frameStats`,
`onMessage` → `WeftGameController.receiveMessage`, `onError` → `WeftGameState.Error`.

### The C ABI (iOS)

`runtime/include/weft_bevy_ios.h` declares the same surface as C, and `runtime/weft_bevy_ios.def`
binds it into `run.thespot.weft.game.bevy.runtime`, which `BevyIosBindings` calls. iOS has no JVM, so
the reverse channel is a function pointer instead of an object: one
`WeftBevyIosEventCallback(kind, fps, frames, a, b, c)` carries every report, and Kotlin builds it
with `staticCFunction`, which is why `BevyIosReports` exists - a static function cannot capture the
surface. `BevyIosReports` copies the strings and hops to the main queue before the controller is
touched, so the threading rule is the same on both hosts.

`BevyIosBindings` is an `expect` object with one actual per iOS target, because a cinterop klib
belongs to a single target compilation and the metadata compilation of a shared source set cannot see
it. The two actuals are identical on purpose: the header is the only source of truth, and a changed
signature breaks both.

| Entry point | Effect |
| --- | --- |
| `weft_bevy_ios_create(ui_view, width, height, scale, config_json, callback)` | Takes the `MTKView`'s `UIView`, builds the world from `config_json`, and starts the loop thread. |
| `weft_bevy_ios_resize(width, height)` | Queues a resolution change the loop applies on its next frame. |
| `weft_bevy_ios_pause()` / `weft_bevy_ios_resume()` | Stops and continues frame consumption while keeping the world. |
| `weft_bevy_ios_send(target, method, payload)` | Queues one outbound message. |
| `weft_bevy_ios_destroy()` | Stops the loop and joins its thread, so UIKit may release the layer afterwards. |
| `weft_bevy_ios_is_running()` / `weft_bevy_ios_version()` / `weft_bevy_ios_abi_version()` | Diagnostics. |

The view must be an `MTKView`, not a plain `UIView`: wgpu's Metal backend reads the view's backing
layer and needs it to be a `CAMetalLayer`, and `MTKView` is the SDK's own view that guarantees it.
Its draw loop stays off (`paused`, `enableSetNeedsDisplay = false`) because Bevy presents into the
layer itself, while `autoResizeDrawable` keeps the drawable the size of the view.

### The scene contract

The bundled scene is a lit cube on a ground plane, and it answers the same three-field messages the
engine contract defines:

| Message | Scene answer |
| --- | --- |
| `scene` / `setSpeed` / `"3"` | Sets the turns per second, clamped to `0..20`, and replies `scene`/`speed`. |
| `scene` / `setColor` / `"#40d0a0"` | Sets the cube material to `#rrggbb` or `r,g,b`, and replies `scene`/`color`. |
| `scene` / `ping` / any payload | Replies `scene`/`pong` with the same payload. |
| anything else | Replies `scene`/`unknown`. |

`BevyGameConfig.initialSpeed` and `initialColor` are validated by the same rules in Kotlin
(`buildSceneConfigJson`) before the native side ever sees them, so an invalid constant starts the
default scene instead of failing a parse.

### Frame statistics

The loop reports FPS and a frame counter a few times per second. They are not controller messages:
`BevyRuntime.frameStats` is a `StateFlow<BevyFrameStats>` a HUD collects, which keeps a
contract flow that replays the last 16 messages free of one record per half second. `BevyRuntime`
also exposes `engineVersion` and `loadError` for the same diagnostics purpose.

### Limits recorded here

- `arm64-v8a` only. A 32-bit or x86 device has no `.so` in the app, and the surface reports the load
  failure instead of starting.
- The runtime needs Vulkan; a device or emulator without it fails in the render initialization and
  reports `Error`.
- A debug `.so` is roughly 75 MB stripped. A release build (`strip = "symbols"`, thin LTO) is the
  shipping choice.
- Bevy's Android glue references `android_main` even though this host is a plain `Activity`;
  `runtime/src/lib.rs` therefore defines an empty `android_main`, and the comment there explains why
  removing it breaks `System.loadLibrary`.
- The iOS path is verified by compiling it, not by running it: `cargo build --target
  aarch64-apple-ios` and the Apple CI legs prove the header, the bindings, and the Rust compile,
  while a device or simulator run of the Metal surface has no automation here yet. A render
  regression that only a GPU shows therefore reaches a person first.
- The iOS runtime needs Metal; a simulator on a Mac without a Metal device fails in render
  initialization and reports `Error` through the callback.

## One engine per runtime

`WeftGamePlugin` installs under `WeftGameEngine::class`, so installing a second engine fails with
`DuplicateWeftPluginException` before any plugin hook runs. The same rule that keeps one map provider
and one design system keeps one game engine: a screen resolves the capability, and the app decides
which engine provides it. Adding an Unreal or Godot leaf therefore does not touch a screen - it adds
another implementation of the same type.

## Verification

- `./gradlew :weft-core:jvmTest :weft-game:unity:jvmTest :weft-game:bevy:jvmTest` - controller state
  machine, message routing, plugin registration, the Desktop `Unsupported` runtimes, WebGL
  configuration validation, bridge script escaping, the report protocol, the Desktop page session,
  the Bevy scene configuration, and the Bevy frame statistics.
- `./gradlew :weft-game:unity:check :weft-game:bevy:check` - Android and JVM tests plus publication
  metadata.
- `./gradlew :weft-game:unity:compileKotlinIosArm64 :weft-game:unity:compileKotlinIosSimulatorArm64`
  and the same two tasks for `:weft-game:bevy` - Apple compilation (runs in the `verify-apple` CI
  job).
- `./gradlew :weft-game:bevy:buildBevyRust` - the native library, on a machine with Rust,
  `cargo-ndk`, and the Android NDK.
- `./gradlew :weft-game:bevy:buildBevyRustIos` - the iOS xcframework, on macOS with Xcode and the
  two `aarch64-apple-ios*` Rust targets.
- `./gradlew verifyWeftGameLayout verifyWeftBomPublication` - namespace layout and BOM alignment.
