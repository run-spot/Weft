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

## One engine per runtime

`WeftGamePlugin` installs under `WeftGameEngine::class`, so installing a second engine fails with
`DuplicateWeftPluginException` before any plugin hook runs. The same rule that keeps one map provider
and one design system keeps one game engine: a screen resolves the capability, and the app decides
which engine provides it. Adding an Unreal or Godot leaf therefore does not touch a screen - it adds
another implementation of the same type.

## Verification

- `./gradlew :weft-core:jvmTest :weft-game:unity:jvmTest` - controller state machine, message
  routing, plugin registration, the Desktop `Unsupported` runtime, WebGL configuration validation,
  bridge script escaping, the report protocol, and the Desktop page session.
- `./gradlew :weft-game:unity:check` - Android and JVM tests plus publication metadata.
- `./gradlew :weft-game:unity:compileKotlinIosArm64 :weft-game:unity:compileKotlinIosSimulatorArm64` -
  Apple compilation (runs in the `verify-apple` CI job).
- `./gradlew verifyWeftGameLayout verifyWeftBomPublication` - namespace layout and BOM alignment.
