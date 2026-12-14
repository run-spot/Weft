---
name: weft-game-bevy
description: "Put a Bevy (Rust) game inside a Weft Compose screen on Android or iOS: install BevyGame as the one WeftGameEngine, build and package libweft_bevy_runtime.so and weft_bevy_runtime.xcframework, drive the SurfaceView ANativeWindow JNI surface through BevyNative and BevyNativeCallback, drive the MTKView C surface through BevyIosNative and BevyIosReports, read BevyRuntime frame statistics, and keep the callback methods against R8."
---

# Weft Bevy Game

`:weft-game:bevy` runs a normal Bevy app inside a Compose screen without winit and without a
`GameActivity`. The Kotlin half owns the surface - a `SurfaceView` on Android, an `MTKView` on iOS -
hands the native window (`ANativeWindow` or `UIView`) to the Rust crate, and translates the surface
lifecycle into the native ABI; the Rust half builds the world, runs the render loop on its own
thread, and calls back into Kotlin for readiness, frame statistics, game messages, and errors.

Use this skill when an app chooses Bevy as its game engine, when a Bevy surface stays in `Loading`,
when the `.so` cannot load, or when someone asks whether the game needs a second Android activity
(it does not). Read [the game architecture](../../docs/architecture/games.md) first - it owns the
contract, the platform behaviour, and the limits - then [the general game skill](../weft-game/SKILL.md)
for the engine choice, and [the R8 skill](../weft-r8/SKILL.md) before shipping a minified build. This
skill adds no dependency: every coordinate below is either `run.thespot.weft:weft-game-bevy` or
something the app already owns, so [the dependency policy](../../docs/architecture/dependency-policy.md)
does not change.

## The rule that decides the shape of the work

Three parts, in this order, and each one has an owner:

1. **The engine is a capability.** Install exactly one game engine through the app's contribution.
   `BevyGame` implements `WeftGameEngine` from `:weft-core`, and a screen resolves the capability with
   `rememberWeftGameController()` and `WeftGameView`. A screen never touches `BevyNative`, a
   `SurfaceView`, or a Bevy type; when a product later swaps the engine, the screen does not change.
2. **The binary belongs to the app.** The published leaf ships Kotlin only. The app cross-compiles
   `libweft_bevy_runtime.so` from the crate in `weft-game/bevy/runtime/` and packages it in its own
   `jniLibs`, exactly like a Unity export. A machine without Rust still compiles, tests, and publishes
   the leaf; the app then reports the missing library at runtime instead of failing its build.
3. **The surface is one contract.** Kotlin owns the view, the lifecycle, and the controller state;
   Rust owns the frame loop and the scene. Neither side re-implements the other: the Kotlin adapter
   must not draw a fake scene, and the runtime must not create its own Android activity or window.

Two habits break this. Adding `winit`, `GameActivity`, or an `android-activity` backend with
`ANativeActivity_onCreate` to the app fights the runtime's own loop; the crate deliberately compiles
Bevy with `default-features = false`. Checking a built `.so`, an APK, or `target/` into the repository
turns a build artifact into source and makes the app's ABI a mystery; `buildBevyRust` writes to
`build/`, which is generated and ignored.

## Install the engine

Configuration flows through the app's `WeftContribution`, the same shape every capability uses:

```kotlin
@Single
class AppGameContribution : WeftContribution {
    override fun install(config: WeftConfig) {
        config.install(BevyGame) {
            autoPauseOnBackground = true
            initialSpeed = 1f
            initialColor = "#ff7a1a"
        }
    }
}
```

`BevyGameWeftContribution` (package `run.thespot.weft.game.bevy.koin`) installs `BevyGame` with its
defaults, so an app whose scene needs no configuration can collect it instead. Either way the app
holds exactly one `WeftGameEngine`: a second install fails with `DuplicateWeftPluginException` before
any plugin hook runs. Do not add a second engine for a "fallback" or a per-screen variant.

| Setting | Default | Effect |
| --- | --- | --- |
| `autoPauseOnBackground` | `true` | Follows the host lifecycle: `ON_STOP` pauses the loop, `ON_START` resumes it, and the world stays alive. Set `false` only when the app drives `WeftGameController.pause()`/`resume()` itself. |
| `initialSpeed` | `1f` | Turn speed of the bundled cube, clamped to `0f..20f`; a non-finite value becomes `1f`. |
| `initialColor` | `#ff7a1a` | Cube colour as `#rrggbb` or three `0..1` channels as `r,g,b`; anything else falls back to the default. |

The three values are serialized once per surface by `buildSceneConfigJson` and parsed by
`runtime/src/scene.rs`. A HUD changes the running scene through the message channel, not through the
config: `controller.sendMessage("scene", "setSpeed", "3")`.

## Build and package the runtime

The build machine needs Rust with the `aarch64-linux-android` target, `cargo-ndk`, an Android NDK,
JDK 17, and the Gradle wrapper. Bevy 0.20.1 is pinned by the crate; do not bump it in an app change.

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked

./gradlew :weft-game:bevy:buildBevyRust                                  # debug
./gradlew :weft-game:bevy:buildBevyRust -PweftBevyRustRelease=true       # stripped release
```

- The task runs `runtime/scripts/build-android.sh`, writes
  `weft-game/bevy/build/rust/jniLibs/arm64-v8a/libweft_bevy_runtime.so`, and strips the debug library
  with `llvm-strip --strip-unneeded`. It sets `CARGO_BUILD_JOBS=3` and
  `CARGO_TARGET_DIR=~/.cache/weft-bevy-target` unless the environment already does.
- When `cargo`, `cargo-ndk`, or the NDK is missing it prints a `SKIP` line and exits 0. That is
  intentional: a Kotlin-only machine keeps working, and the app reports the missing `.so` at load
  time.
- The task is never part of the leaf's `check`, `build`, or publication. A consuming app wires it into
  its own build, which is where the artifact belongs:

  ```kotlin
  val bevyJniLibs = file("../../weft-game/bevy/build/rust/jniLibs")
  val buildBevyRuntime = tasks.register<Exec>("buildBevyRuntime") {
      workingDir = file("../../weft-game/bevy/runtime")
      commandLine("bash", "scripts/build-android.sh", bevyJniLibs.absolutePath)
  }
  tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(buildBevyRuntime) }

  android {
      defaultConfig { ndk { abiFilters += "arm64-v8a" } }
      sourceSets["main"].jniLibs.srcDir(bevyJniLibs)
      packaging { jniLibs { useLegacyPackaging = false } }
  }
  ```

- Ship `arm64-v8a` only. The crate targets that ABI, and an x86 emulator or a 32-bit device has no
  library to load; the surface reports the load failure instead of starting.
- After replacing the `.so`, always rebuild cleanly (`./gradlew clean :androidApp:assembleDebug`). An
  incremental assemble reuses the previous native-library offset and pads the APK with a hole the
  size of the old library. The same rule applies to a release APK that is installed over a debug one.
- A debug `.so` is roughly 75 MB after stripping. The release build (`-PweftBevyRustRelease=true`)
  is the shipping choice. The crate does not need `libc++_shared.so`; its dynamic dependencies are
  `libdl`, `liblog`, `libandroid`, `libm`, and `libc`.

## Compose the screen

A screen reads only the contract:

```kotlin
@Composable
fun BevyGameScreen(modifier: Modifier = Modifier) {
    val controller = rememberWeftGameController()
    val stats by BevyRuntime.frameStats.collectAsState()
    val messages = remember { mutableStateListOf<WeftGameMessage>() }

    LaunchedEffect(controller) {
        controller.messages.collect { message -> messages.add(0, message) }
    }

    WeftGameView(controller, modifier.fillMaxSize()) {
        WeftText("${stats.framesPerSecond} fps")
        WeftButton(
            text = "Ping",
            onClick = { controller.sendMessage("scene", "ping", "1") },
        )
    }
}
```

- `rememberWeftGameController()` resolves the installed `WeftGameEngine` and calls `unload()` when the
  composable leaves the tree. Do not create a controller by hand, keep one across screens, or call
  `unload()` from a button.
- `WeftGameView(controller, modifier) { ... }` composes the engine surface first and the HUD above it.
  The overlay is ordinary Weft UI, so it follows the app's design system and can hold `WeftButton`,
  `WeftText`, and `WeftSurface`.
- Messages sent before the platform player exists are held in a bounded queue and flushed when the
  bridge attaches, so a HUD may restore state in its first composition. Inbound messages replay to a
  late collector.
- Frame statistics are not controller messages: collect `BevyRuntime.frameStats` (a
  `StateFlow<BevyFrameStats>`) where the numbers are shown. `BevyRuntime.engineVersion` and
  `BevyRuntime.loadError` sit beside it for a diagnostics row.
- A composable that calls `rememberWeftGameController()` outside `WeftApp` fails during composition,
  which is the intended signal. A screen with no engine installed reports
  `MissingWeftPluginException`; that is an app wiring bug, not a Bevy state.

Preview every UI composable: each concrete `@Composable` in app sources needs `@Preview` coverage with
deterministic sample state, and `verifyWeftPlugins` fails the build without it
(`WEFT_MISSING_COMPOSE_PREVIEW`). A preview cannot start a real player, so install a placeholder
`WeftGameEngine` whose renderer draws a solid box and whose controller starts in `Running` - the
pattern in `weft-core`'s `WeftGamePreview.kt` - or preview the branch that renders without an engine.
The Android platform surface itself is an adapter that cannot run in a preview; suppress it on that
one function with `@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")` and a
`// WEFT_MISSING_COMPOSE_PREVIEW: <reason>` line directly above it. File-level suppression never
applies.

## The Android surface and the bridge

`weft-game/bevy/src/androidMain/.../BevyGamePlatform.android.kt` owns the whole native boundary; the
[demo screen](../../demo/feature-game-bevy/src/commonMain/kotlin/run/thespot/weft/demo/feature/gamebevy/GameBevyDemoScreen.kt)
shows the contract in use. The order matters:

1. **Load once.** `BevyNative.load()` calls `System.loadLibrary("weft_bevy_runtime")` and returns
   `null` or the reason. On failure the surface publishes `BevyRuntime.reportLoadError(reason)` and
   `WeftGameState.Error(reason)`, where the reason names `buildBevyRust` and the `jniLibs` path. It
   never draws a black rectangle.
2. **Prepare assets.** `BevyNative.nativePrepare(context.applicationContext.assets)` installs the
   `AAssetManager` the runtime's `AndroidAssetReader` reads `assets/…` through. `nativeVersion()`
   supplies the diagnostics string.
3. **Create the view.** `SurfaceView(context)` with a `SurfaceHolder.Callback`, then
   `controller.attachBridge(BevyGameBridge())`. The bridge is what makes `sendMessage`, `pause`,
   `resume`, and `unload` reach the running loop.

The three holder transitions are the ABI:

| Transition | Kotlin call | Native effect |
| --- | --- | --- |
| `surfaceCreated`, or `surfaceChanged` before the loop started | `nativeCreate(holder.surface, width, height, density, configJson, callback)` | `ANativeWindow_fromSurface`, world built from `configJson`, loop thread started. Returns `0` when it refused. |
| `surfaceChanged` after the loop started | `nativeSurfaceChanged(width, height)` | Queues a resolution change the loop applies on its next frame. |
| `surfaceDestroyed` | `nativeSurfaceDestroyed()` | Stops the loop, joins the thread, and releases the `ANativeWindow`; the next surface builds a fresh world. |

- Width and height come from `holder.surfaceFrame` and are coerced to at least `1`; density is
  `resources.displayMetrics.density` with `1f` as the floor. A zero-sized surface is a real state on
  Android, not a reason to skip creation.
- The Kotlin side drives `nativePause()` on `ON_STOP` and `nativeResume()` on `ON_START` when
  `autoPauseOnBackground` is on. A paused loop keeps its world and window and stops consuming frames.
- Releasing the screen removes the holder callback, resets `BevyRuntime` frame statistics, and calls
  `BevyGameBridge.dispose()`, which runs `nativeDestroy()`: the loop stops and the callback reference
  is dropped. `WeftGameController.unload()` disposes the bridge on its own, so a second release is
  harmless.
- `BevyGameBridge` implements `WeftGameBridge` - `send`, `pause`, `resume`, `dispose` - over
  `nativeSend`, `nativePause`, `nativeResume`, and `nativeDestroy`. The names are the contract; a
  custom bridge is a new engine leaf, not an app change.

## The iOS surface and the C ABI

`weft-game/bevy/src/iosMain/.../BevyIosHost.kt` owns the iOS boundary, and it mirrors the Android
order with two differences: there is no library to load (the app links it) and the reverse channel is
a C function pointer instead of an object.

1. **Create the view.** `MTKView(frame, device = MTLCreateSystemDefaultDevice())` with `paused`,
   `enableSetNeedsDisplay = false`, and `autoResizeDrawable = true`. It must be an `MTKView`: wgpu's
   Metal backend reads the view's backing layer and needs a `CAMetalLayer`, which is exactly what
   `MTKView` is. Bevy presents into that layer, so the view's own draw loop stays off.
2. **Wait for a size.** `UIKitView` reports the size through `Modifier.onGloballyPositioned`, and the
   first non-zero size calls `weft_bevy_ios_create(view, width, height, scale, configJson, callback)`
   with physical pixels and the screen scale factor. A later size calls `weft_bevy_ios_resize`.
3. **Report back.** `staticCFunction` built the callback once, so it cannot capture the surface:
   `BevyIosReports` holds the current host, copies the C strings, and delivers on the main queue.
   Event kinds are `0` ready, `1` frame, `2` message, `3` error; their numbers live in
   `BevyIosNative` and in `runtime/include/weft_bevy_ios.h`.
4. **Release in order.** `weft_bevy_ios_destroy` stops the loop and joins its thread, and only then
   may UIKit drop the view - `BevyGameBridge.ios.kt` `dispose` is that call, and `BevyIosHost.detach`
   runs it before Compose takes the view away.

The bindings come from `runtime/weft_bevy_ios.def` over `runtime/include/weft_bevy_ios.h`, so a
signature change is a compile error at `compileKotlinIosArm64`. They sit behind the `BevyIosBindings`
`expect` object with one actual per iOS target (`src/iosArm64Main`, `src/iosSimulatorArm64Main`),
because a cinterop klib is per target and the metadata compilation of `iosMain` cannot see it; the
two actuals are identical, and a third iOS target copies one of them. The def carries no `staticLibraries`:
the leaf publishes Kotlin only, `buildBevyRustIos` writes the xcframework, and the app links it. An
app that links nothing fails at its own link step (`_weft_bevy_ios_create`), which is the iOS
counterpart of an Android app that shipped no `.so`.

The JNI entry points are exactly these, and `runtime/src/ffi.rs` exports them under
`Java_run_thespot_weft_game_bevy_BevyNative_<method>`:

| Entry point | Thread | Contract |
| --- | --- | --- |
| `nativePrepare(AssetManager): Boolean` | main | Caches the JVM and `AAssetManager`; idempotent. |
| `nativeCreate(Surface, Int, Int, Float, String, BevyNativeCallback): Long` | main | Tears down a previous session, then starts this one; `0` on refusal. |
| `nativeSurfaceChanged(Int, Int)` | main | Queues a physical size for the next frame. |
| `nativeSurfaceDestroyed()` | main | Stops and joins the loop, releasing the window. |
| `nativePause()` / `nativeResume()` | main | Flips the loop gate; the world is kept. |
| `nativeSend(String, String, String)` | main | Queues one message; the schedule drains it once per frame. |
| `nativeDestroy()` | main | `nativeSurfaceDestroyed` plus dropping the Kotlin callback. Safe twice. |
| `nativeIsRunning()` / `nativeVersion()` | any | Diagnostics. |

Never rename `BevyNative`, move it out of `run.thespot.weft.game.bevy`, or make its members
`internal`: the JVM names in `ffi.rs` are derived from those names, and a mismatch appears at
`System.loadLibrary` time, not at build time. `BevyNativeCallback` is public for the same reason.

## Threading and state

The Bevy loop runs on its own Rust thread. `BevyNativeCallback` posts every report to the main looper
before it touches a controller or Compose, which is the threading rule the game contract sets for
platform adapters. The mapping is fixed:

| Callback | Signature | Kotlin effect |
| --- | --- | --- |
| `onReady()` | `()V` | `WeftGameState.Running`; the runtime sends it after the second completed frame. |
| `onFrame(fps, frameCount)` | `(FJ)V` | `BevyRuntime.reportFrame(BevyFrameStats(...))`, a few times per second rather than every frame. |
| `onMessage(target, method, payload)` | `(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)V` | `controller.receiveMessage(...)`, replayed to a late collector. |
| `onError(message)` | `(Ljava/lang/String;)V` | `WeftGameState.Error(message)`; an operator-facing sentence with no credential, token, or player data. |

Kotlin to Rust never blocks the render path: `nativeSend` pushes onto a `Mutex<Vec<Command>>` that the
schedule drains once per frame. Rust to Kotlin swallows a JNI failure (`let _ = env.call_method(...)`),
which is why a missing R8 keep or a renamed method does not crash: the surface stays in `Loading` or
the HUD never sees a frame.

## The scene contract

The bundled scene is a lit cube on a ground plane and answers the same three-field messages the game
contract defines. Payloads are strings; structured data is JSON with a version field.

| Message | Payload | Scene answer |
| --- | --- | --- |
| `scene` / `setSpeed` | turns per second, `"0".."20"` | Sets the rotation speed, clamped, and replies `scene`/`speed`. |
| `scene` / `setColor` | `#rrggbb` or `r,g,b` | Sets the cube material and replies `scene`/`color`. |
| `scene` / `ping` | any string | Replies `scene`/`pong` with the same payload. |
| anything else | any | Replies `scene`/`unknown`. |

`BevyGameConfig.initialSpeed` and `initialColor` use the same validation in Kotlin before the native
parser sees them, so an invalid constant starts the default scene instead of failing a parse. Never put
a token, a player identifier, or a credential in a payload: the native side logs freely.

## Keep it against R8

The Rust loop calls four methods on the `BevyNativeCallback` object it was handed, by name and
signature. R8 cannot see those calls and the runtime swallows the failure, so an obfuscated build does
not crash: the surface stays in `Loading`, or the HUD never receives a frame. The app that turns on
minification carries the keep in its own `proguard-rules.pro`:

```proguard
# Called by name from libweft_bevy_runtime.so; JNI cannot see the rename.
-keepclassmembers class run.thespot.weft.game.bevy.BevyNativeCallback {
    public void onReady();
    public void onFrame(float, long);
    public void onMessage(java.lang.String, java.lang.String, java.lang.String);
    public void onError(java.lang.String);
}
```

- `BevyNative` itself needs no rule: AGP's default `proguard-common.txt` keeps the names of classes
  that declare a `native` method, and every JNI entry point is one. It still must not be moved,
  renamed, or made `internal`.
- Do not widen this to `-keep class ** { *; }` or `-keep class run.thespot.** { *; }`, and do not
  reach for `-dontobfuscate`: those hide the one member that needed a name. [The R8 skill](../weft-r8/SKILL.md)
  owns the rest of the release configuration, including the serialization rules that need no help and
  the `mapping.txt` check.
- Verify in a release build: `grep BevyNativeCallback mapping.txt` shows the same class name on both
  sides of `->`, and the installed app leaves `Loading` and shows a frame count. A build that only
  assembled is reported as compiled, not verified.

## Assets

The scene is procedural, so an app needs no asset file to see it run. To load real models, textures,
or sprites in a Bevy app, fetch CC0 files with `assetkit` (see [the assetkit skill](../assetkit/SKILL.md))
and place them where the runtime reads: the APK's `assets/` directory, which is
`androidApp/src/main/assets/` in a scaffolded app. `nativePrepare` installs the `AAssetManager`, and
`AndroidAssetReader` resolves paths relative to that root - `assets/models/car.glb` in the project is
`models/car.glb` to the Rust side. Keep a model's referenced textures in their relative folders.
`jniLibs`, `assets`, and WebView content are outside R8's resource shrinking, so a kept asset survives
a release build.

## Limits recorded here

- Android and iOS only. Desktop JVM and Web start at `WeftGameState.Unsupported` with a reason naming
  the platform; `WeftGameView` draws the placeholder. Do not add a fake surface to pretend otherwise.
- iOS hosts an `MTKView` and links `weft_bevy_runtime.xcframework` into the app target
  (`buildBevyRustIos`); the leaf ships no binary, so an app that links nothing fails at its own link
  step, named `weft_bevy_ios_create`. The iOS path is proven by compiling, not by a device run.
- `arm64-v8a` only, and the device needs Vulkan. A device without it fails render initialization and
  reports `Error`.
- The bundled runtime has no winit, no `GameActivity`, no audio plugin, and no text rendering. Adding
  one is a crate change with its own ABI and policy review, not an app setting.
- Surface loss rebuilds the world. Keeping the world across a surface re-attach is future work; do not
  document it as supported.
- A debug `.so` is about 75 MB. Use the release build for distribution.

## Verification

~~~bash
./scripts/verify.sh                                            # in the Weft repository
./gradlew :weft-game:bevy:check                                # leaf, Android and JVM tests
./gradlew :weft-game:bevy:buildBevyRust                        # the .so, on a machine with Rust
./gradlew :weft-game:bevy:buildBevyRustIos                     # the xcframework, on macOS with Xcode
./gradlew :weft-game:bevy:compileKotlinIosArm64                # header and bindings agree
./gradlew :androidApp:assembleRelease                          # in the app
adb install -r androidApp/build/outputs/apk/release/*.apk
adb logcat -s Bevy weft_bevy_runtime
~~~

What each proof covers: `:weft-game:bevy:check` proves the Kotlin contract, the scene configuration,
and the frame statistics, not that a `.so` exists; `buildBevyRust` proves the crate compiles for
`arm64-v8a`; the installed app is the only proof that `System.loadLibrary` resolved the JNI names, the
loop presented a frame, a HUD message reached the scene, and the screen released the window. Run that
pass on a device with Vulkan, and report a build that compiled but was not exercised as compiled.

## Modules and landmarks

The engine leaf already exists; an app adds a screen, not a module. A game screen belongs in a feature
module under `feature/<capability>` and keeps a hierarchical AGENTS.md landmark beside it: the project
root maps the modules, and each module directory states its role, entry points, dependencies, rules,
and verification commands. `verifyWeftAgents` fails a build whose module document is missing,
misnamed, or a placeholder, and `./scripts/verify.sh` applies the same rule to this repository. See the
[Bevy leaf guide](../../weft-game/bevy/AGENTS.md) for the module's own contract and the
[game contract](../../weft-core/src/commonMain/kotlin/run/thespot/weft/core/game/WeftGame.kt) for the
types a screen may name.
