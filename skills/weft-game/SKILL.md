---
name: weft-game
description: "Integrate a game engine into a Weft app through the provider-neutral WeftGameEngine contract, including Unity as a Library on Android, UnityFramework on iOS, Unity WebGL on Desktop and Web, the Bevy Rust runtime on Android, ProGuard and ABI rules, the bidirectional bridge, a Compose HUD, the screens around the engine (stage select, pause, result, touch controls), and where a game's sound goes. Use when an app shows an embedded game."
---

# Weft Game

Use this skill when an app embeds a game engine. Read `docs/architecture/games.md` first: it owns the
contract, the platform behaviour, and the consumer steps this skill routes work through. Read
`docs/architecture/game-screens.md` for the screens around the engine - stage select, pause, result,
touch controls, and the progress state shape - and `docs/architecture/audio.md` for the game's sound.
Read the selected project's `WEFT.md` and the nearest `AGENTS.md` before changing modules, and follow
`docs/architecture/dependency-policy.md` for every dependency you are tempted to add.

## The rule that decides the shape of the work

Weft installs exactly one game engine per runtime, the same way it installs one map provider and one
design system. A game engine is a capability: `WeftGameEngine` from `:weft-core`, installed with
`Weft { install(UnityGame) }` or a `WeftContribution`. Do not add a second engine, a fallback engine,
or engine-specific branches to a screen. A screen reads the capability:

```kotlin
val controller = rememberWeftGameController()
WeftGameView(controller) { /* HUD */ }
```

If a product wants Unreal later, it becomes another leaf implementing `WeftGameEngine`; screens do
not change and still get the duplicate-install failure if two engines meet.

## What you may and may not add

- Add the engine leaf (`run.thespot.weft:weft-game-unity` or `run.thespot.weft:weft-game-bevy`) to
  the app's composition root.
- Add the app's own engine export - the `unityLibrary` AAR/module on Android, the
  `UnityFramework.xcframework` on iOS, or a WebGL build on Web. That export belongs to the app, never
  to a published Weft artifact.
- Do not add the engine SDK as an app library dependency. Android reaches
  `com.unity3d.player.UnityPlayer` through the exported module; iOS reaches `UnityFramework` through
  the app's Swift bridge. A direct `com.unity3d.player:unity-classes` style coordinate is a policy
  violation, not a shortcut.
- Do not add a Compose library for the HUD. The overlay is Weft UI (`WeftButton`, `WeftText`,
  `WeftTheme` tokens) inside the app's design system.
- Fetch real CC0 models, sprites, FX, and sounds with `assetkit` instead of inventing placeholder
  art; [the assetkit skill](../assetkit/SKILL.md) owns that workflow. It is a dev-time CLI, never a
  game or app dependency.

## Android: Unity as a Library

1. Export the Unity project with **Export Project** enabled and the Android build target. The export
   contains `unityLibrary` and `launcher`.
2. Move `unityLibrary` into the app repository and include it as a Gradle project
   (`implementation(project(":unityLibrary"))`), or consume the AAR it produces. Keep the manifest
   entries, `unityStreamingAssets` packaging, and `consumer-rules.pro` that Unity generated.
3. Ship `arm64-v8a`. A 32-bit build only grows the APK when the app does not target 32-bit devices;
   the surface reports an error when the player class exists but no native library matches the
   device ABI.
4. Check the adapter against the exported Unity version. `AndroidUnityPlayer` resolves
   `UnityPlayerForActivityOrService` then `UnityPlayer`, an `(Activity)` then a `(Context)`
   constructor, the instance as a `View` then `getFrameLayout()`/`getView()`, and
   `onResume()`/`onPause()` then `resume()`/`pause()`; it also calls `windowFocusChanged` when the
   player exposes it. Unity starts the player paused, so the surface resumes it on host resume; the
   game still has to call `reportReady` for the HUD to leave `Loading`.
5. Add ProGuard/R8 rules in the **app** module. Reflection hides the reference from R8, so the player
   must be kept explicitly:
   ```proguard
   -keep class com.unity3d.player.** { *; }
   ```
   Keep the rules in the app that exports the player; `weft-game-unity` ships none, because an app
   without Unity must not pay for them.
6. Wire the reverse channel from a `MonoBehaviour` in the first scene:
   ```csharp
   AndroidJavaClass channel = new AndroidJavaClass("run.thespot.weft.game.unity.UnityGameChannel");
   void Start() => channel.CallStatic("reportReady");
   void OnScore(int score) => channel.CallStatic("reportMessage", "Hud", "score", score.ToString());
   ```
   `reportLoading` and `reportError` cover the remaining states. Without `reportReady` the surface
   stays in `Loading`, which is the honest state: the library cannot see Unity's first frame.
7. Compose `WeftGameView` inside an `Activity`'s `setContent`. The surface needs an `Activity`
   context; with an application context it reports `WeftGameState.Error` and renders a placeholder.

## iOS: UnityFramework

`UnityFramework.framework` is produced per project and linked by the app, so the app owns the Swift
bridge and the library owns everything around it.

1. Add `UnityFramework.xcframework` to the Xcode target as **Embed & Sign**.
2. Implement `UnityFrameworkBridge` in one small Swift type: `load(listener:)` returns
   `UnityFramework.getInstance().appController()?.rootView` after `runEmbedded()`, `send` calls
   `sendMessageToGO(withName:functionName:message:)`, `pause`/`resume` call `pause(true)`/`pause(false)`,
   and `dispose` calls `unloadApplication()`.
3. Register it once at app start: `UnityFrameworkBridgeRegistry.shared.install(bridge: AppUnityBridge())`.
4. Forward Unity's `[DllImport("__Internal")]` callbacks to the listener's `onReady`, `onLoading`,
   `onMessage`, and `onError`. Unity calls them from its render thread; the host hops them to the
   main queue, so the bridge may forward them as they arrive.
5. Keep the linker flags, preprocessor definitions, and Swift/Objective-C settings the Unity export
   writes into the Xcode project.

## Web and Desktop: Unity WebGL

Where no native player exists, the app runs the game's Web export. Set the build on the plugin, and
both targets host it:

```kotlin
install(UnityGame) {
    web.loaderUrl = "https://cdn.example.com/game/Build/game.loader.js"
    web.dataUrl = "https://cdn.example.com/game/Build/game.data"
    web.frameworkUrl = "https://cdn.example.com/game/Build/game.framework.js"
    web.codeUrl = "https://cdn.example.com/game/Build/game.wasm"
}
```

- Export the game with **WebGL** and serve the build over `http`/`https`; a `file://` build cannot
  `fetch` its data file. Keep the four files together and point the four URLs at them.
- The Web surface mounts the build on a DOM `<canvas>` placed over the game surface. The Desktop
  surface generates a page that boots the same build in the operating system's web view and loads it
  with `UnityWebConfig.documentBaseUrl()` as its base, so the build's requests stay same-origin. Set
  `web.webBaseUrl` when the loader and the data files live on different hosts.
- A Desktop app that already serves a page sets `web.hostingUrl` instead. That page must load the
  Weft runtime and call `window.__weftUnity.boot(canvasId, configJson)`, or assign the instance
  `createUnityInstance` resolves to `window.unityInstance`; otherwise the surface reports the exact
  fix after ten seconds.
- Report from the build through `Assets/Plugins/WebGL/WeftUnity.jslib`; the four functions and the C#
  declarations are in [Game engines](../../docs/architecture/games.md#the-jslib-bridge). Without
  `WeftUnity_ReportReady` the surface stays in `Loading`, which is the honest state.
- Unity WebGL has no portable pause. `controller.pause()`/`resume()` try `SetPause`, then the
  module's pause hook, then the game object named in `web.pauseGameObject`; set one if the game must
  actually stop.
- An empty `web` block keeps `WeftGameState.Unsupported` and the placeholder, naming the property to
  fill in. Android and iOS ignore the block.
- The game surface is a platform view above Compose on Web and Desktop, so a Compose HUD stays behind
  it there. A HUD that must sit above the game belongs in the Unity build on those targets.

## Bridge protocol

`WeftGameMessage(target, method, payload)` mirrors `UnitySendMessage`: one game object, one method,
one string. Keep the protocol small and documented on both sides.

- Outbound: `controller.sendMessage("Session", "start", """{"level":2}""")`. Messages sent before the
  player exists are queued and flushed on attach, so a HUD may restore state early.
- Inbound: collect `controller.messages`, for example with
  `LaunchedEffect(controller) { controller.messages.collect { ... } }`. Inbound messages replay to a
  late collector.
- Serialize structured payloads as JSON with a version field, and keep the schema beside the game
  script that produces it. Never put a token, a player identifier, or a credential in a payload: the
  Unity side logs freely.

## Lifecycle, memory, and battery

- Do not call `unload()` from a screen. `rememberWeftGameController` unloads when the composable
  leaves the tree, which destroys the player, its GL context, and its audio thread.
- Keep `UnityGameConfig.autoPauseOnBackground` enabled unless the app deliberately drives pause and
  resume itself. The Android surface follows the host lifecycle; the iOS surface follows
  application background/foreground notifications.
- Keep one player per composition. A second engine installation fails, and a second surface in the
  same screen needs its own controller and its own player - a case that a game app rarely wants.
- Release the reverse channel with the surface. `UnityGameChannel` detaches on release, so a late
  Unity message is dropped instead of holding a controller or an `Activity` alive.

## Bevy: the Rust engine leaf

`:weft-game:bevy` implements the same contract and runs on Android only. It is the choice when the
game is a Bevy app rather than a Unity export. [The Bevy skill](../weft-game-bevy/SKILL.md) owns the
end-to-end wiring - the plugin, the `libweft_bevy_runtime.so` build, the `SurfaceView` and
`ANativeWindow` path, the bridge, and the `BevyNativeCallback` R8 keep - and this section is the
summary.

- The leaf ships no engine binary. Build `libweft_bevy_runtime.so` from `weft-game/bevy/runtime`
  with `./gradlew :weft-game:bevy:buildBevyRust` (or the script directly), then package
  `weft-game/bevy/build/rust/jniLibs/arm64-v8a` in the app's own `jniLibs`. The script prints `SKIP`
  and exits 0 without Rust, `cargo-ndk`, or an NDK, so a machine that only builds the Kotlin leaf
  keeps working.
- Android is the only target with a runtime: a `SurfaceView` hands its `ANativeWindow` to the
  library, which runs Bevy on its own thread. iOS, Desktop, and Web report
  `WeftGameState.Unsupported`; do not add a fake surface there.
- Talk to the bundled scene with `controller.sendMessage("scene", "setSpeed", "3")`,
  `sendMessage("scene", "setColor", "#40d0a0")`, and `sendMessage("scene", "ping", "1")`. The answers
  arrive on `controller.messages` as `scene`/`speed`, `scene`/`color`, and `scene`/`pong`.
- Read FPS from `BevyRuntime.frameStats` (`StateFlow<BevyFrameStats>`), not from the message channel:
  the loop ticks a few times per second and would otherwise flood a HUD-facing flow. `engineVersion`
  and `loadError` sit beside it for diagnostics.
- Never rename `BevyNative`, its package, or its members, and never make them `internal`: the JNI
  symbols in `runtime/src/ffi.rs` are derived from those JVM names, and the failure appears at
  `System.loadLibrary` time, not at build time.
- Always `clean :androidApp:assembleDebug` after replacing the `.so`. An incremental assemble reuses
  the previous native-library offset and pads the APK with a hole.

## HUD overlay and previews

`WeftGameView(controller, modifier) { ... }` composes the engine surface first and the overlay above
it. Keep the HUD as Weft UI so it follows the app's design system and stays testable.
Preview every UI composable: each concrete `@Composable` in app sources needs `@Preview` coverage
with deterministic sample state, and `verifyWeftPlugins` fails the build without it
(`WEFT_MISSING_COMPOSE_PREVIEW`). A screen that shows a game previews against a placeholder engine,
never a real player: install a fake `WeftGameEngine` whose renderer draws a solid box and whose
controller starts in `Running`. A platform adapter that cannot run in a preview (the Android player
adapter, the iOS framework host) uses a function-level
`@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` with a `// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` line
directly above it. File-level suppression never applies.

## Screens around the engine

`docs/architecture/game-screens.md` owns the screen set, the state shape, and the code for each
pattern in Weft UI tokens. This section is the rule summary a game integration follows:

- **Stage select is a Weft screen, not an engine screen.** A `WeftScaffold` with one `LazyColumn` of
  `WeftCard` rows, a locked row whose `onClick` is null and whose number is drawn in the disabled
  container, a star row drawn as shapes in the theme's colours, and one recommended card on the
  accent container. A feature module under `feature/<capability>` owns it, and `core/game` owns the
  stage definitions and the progress records.
- **Progress is app state.** `Stage`, `StageRecord`, and `GameProgress` (with `withResult`,
  `isUnlocked`, and `recommendedNext`) live in `core/game` behind a `GameProgressStore` that exposes a
  `StateFlow`. Persist one versioned JSON document through `core/storage` expect/actual - no storage
  library, and `withResult` merges (best score, highest stars, attempts) instead of overwriting.
- **The engine reports a result through the bridge.** One JSON document (`{"v":1,"type":"result",
  "stageId","score","stars","completed","durationMillis"}`) arrives on `controller.messages`; the play
  screen decodes it, ignores another stage's or another version's payload, records it, and the stage
  list recomposes from the store. Errors: a malformed payload is dropped, never crashed on.
- **Pause and result are overlays inside `WeftGameView`'s overlay slot**, over a scrim drawn with the
  background token. Pause the engine (`controller.pause()` or the audio engine's `suspend()`) before
  the menu appears, restart through `sendMessage("Session", "restart", "")` rather than by recreating
  the player, and never remove the surface to show a screen: that reloads the scene.
- **Touch controls are zones, not buttons.** Each zone is a `Box` with one `pointerInput` that reads
  every pressed pointer in it (mean horizontal position for steering, distance into the zone for a
  pedal), consumes what it handles, draws its pressed state with a token alpha, sits inside
  `WindowInsets.safeDrawing`, and is icon-only - no text labels on a control. Handedness is one
  `Row` order, not a second control set.
- **Every screen previews.** Stage select in three states (new, mid-progress, cleared), pause, result,
  and the controls each carry `@Preview` with deterministic sample state, against a placeholder
  engine.

## Sound

The game's sound is the audio capability, not a platform player: `WeftAudioEngine` from `:weft-core`,
one engine per runtime, cues and loops in `core/audio`. [The audio skill](../weft-audio/SKILL.md) and
`docs/architecture/audio.md` own it; the game-side summary is a tap on `Ui`, effects and the engine
note on `Sfx`, the soundtrack on `Music`, and a parameterised loop moved through
`handle.update(WeftAudioParameters(gain, rate))` - `rate = rpm / idleRpm` is an engine note. A screen
never learns that `:weft-audio:system` exists, and a target without a runtime fails the handle
instead of the screen.

## Modules and landmarks

Keep every new module together with its hierarchical AGENTS.md landmark: a game screen belongs in a
feature module under `feature/<capability>`, and a new engine leaf keeps a landmark beside its code.
`verifyWeftAgents` fails a module whose document is missing, misnamed, or incomplete, and
`./scripts/verify.sh` applies the same rule to this repository.

## Verification

~~~bash
./scripts/verify.sh
./gradlew :weft-core:jvmTest :weft-game:unity:jvmTest :weft-game:bevy:jvmTest
./gradlew :weft-game:unity:check :weft-game:bevy:check
./gradlew :weft-game:bevy:buildBevyRust   # on a machine with Rust, cargo-ndk, and the NDK
./gradlew verifyWeftGameLayout verifyWeftBomPublication
~~~

A game integration is not done until the exported player runs in a separate Android and iOS
consumer. Compilation, unit tests, and publication metadata never prove that a Unity export was
wired correctly; say so explicitly when reporting status.
