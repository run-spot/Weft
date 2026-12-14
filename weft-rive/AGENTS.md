# `:weft-rive` Library

## Role

`weft-rive` gives a Weft app one Compose contract for a Rive animation. It is published as
`run.thespot.weft:weft-rive` and folds three official runtimes behind one `expect`/`actual`
boundary: `app.rive:rive-android` on Android, `rive-app/rive-ios` through the checked-in `WeftRiveKit`
Swift façade on iOS, and `@rive-app/canvas` in the browser. Desktop JVM has no official Rive
runtime, so that target reports `WeftRiveState.Unsupported` and draws the reason instead of shipping
an empty box.

The module owns the lifecycle and the data binding, not the editor. A `.riv` document arrives as
bytes, the caller names the artboard and the state machine, and the surface writes booleans, numbers,
strings, enums, and triggers by property path. The same screen code therefore animates an onboarding
hero, a progress droplet, or a celebration on every target the module covers.

The module contributes no `WeftPlugin`: a Rive surface is screen-scoped, exactly as `:weft-media`
owns a launcher and `:weft-ads` owns a banner without a plugin.

## Entry points

- `WeftRive.kt` — `rememberWeftRiveState` and `WeftRive`, the two calls a screen makes.
- `WeftRiveController.kt` — `state`, `isPlaying`, `play`/`pause`/`reset`, the five property writers,
  `numberFlow`, and the bounded queue that holds a write made before the surface exists.
- `WeftRiveState.kt` — `Initializing`, `Ready`, `Error`, and `Unsupported`, the last one kept apart
  from `Error` because a missing runtime is a configuration outcome, not a failure.
- `WeftRiveSource.kt` — `WeftRiveSource.Bytes`, the document with content equality so a rebuilt
  source does not reload the file.
- `WeftRiveOptions.kt` — `WeftRiveFit`, `WeftRiveAlignment`, and `WeftRiveTouch`.
- `WeftRivePlatform.kt` — the internal `WeftRiveBinding` a platform surface implements and the two
  `expect` declarations every target fills in.
- `androidMain` — `WeftRivePlatform.android.kt`: `rememberRiveWorkerOrNull`, `rememberRiveFile`,
  `rememberArtboardResult`, `rememberStateMachineResult`, `rememberViewModelInstanceResult`, and the
  runtime's own `Rive` composable over a `TextureView`.
- `iosMain` — `WeftRivePlatform.ios.kt`: a `UIKitView` over `WeftRiveView` from `WeftRiveKit`.
- `wasmJsMain` — `WeftRivePlatform.wasmJs.kt` and `RiveWebDom.wasmJs.kt`: a fixed-position DOM
  `<canvas>` driven through `window.rive`, with events arriving as a drained string queue.
- `jvmMain` — `WeftRivePlatform.jvm.kt`: the unsupported surface and its reason.
- `iosInterop/WeftRiveKit` — the Swift package: `WeftRiveView` (UIKit) and `WeftRiveLayout` (the
  fit and alignment mapping, UIKit-free so the package's tests run on a macOS host).

## Dependencies and hierarchy

This leaf depends on `:weft-core` for the Compose dependencies it already exposes, and adds Compose
runtime, ui, and foundation plus `kotlinx-coroutines-core`, all as `api` because a screen passes a
`BoxScope.() -> Unit` overlay and observes `StateFlow`s through them. Android adds
`app.rive:rive-android` as an `implementation` dependency: the public surface names no `app.rive`
type, so the dependency policy needs no allowlist entry for it and an app never compiles against the
vendor API. iOS adds nothing to Kotlin - the vendor runtime is reached by `WeftRiveKit`'s own
`Package.swift`, which pins `rive-app/rive-ios` to an exact version, so the Kotlin module names one
Swift package. Web adds no npm dependency: the surface loads the pinned UMD build at
`WeftRiveWebRuntime.scriptUrl`. No other Weft leaf depends on this module. It sits under
[the repository guide](../AGENTS.md) and is aligned by `:weft-bom` in the coordinated release.

## Platform boundaries

- `commonMain` — the controller, its state, the source, the option enums, and the unsupported
  surface. No `app.rive`, `RiveRuntime`, `UIKit`, or DOM type appears here.
- `androidMain` — the runtime owns the file, artboard, state machine, and view model instance
  lifetimes: `rememberRiveFile` closes its file when the surface leaves the composition, so the leaf
  must not call `close()` itself. The surface is a transparent layer
  (`backgroundColor = 0x00000000`) so the screen behind it shows through, and playback follows
  `controller.isPlaying` through the `playing` parameter rather than a separate call.
- `iosMain` — `RiveUIView` already renders into a transparent `MTKView` (clear colour alpha 0,
  `isOpaque` false), so transparency is never switched on. What it does not do is let touches
  through: a transparent Metal view still hit-tests, so `WeftRiveTouch.Passthrough` disables user
  interaction on the view. The surface stays behind the Compose canvas unless the caller draws over
  it (`overlayDrawsOverCompose`), because a UIKit view placed as an overlay covers the content and
  stops refracting the screen behind it.
- `wasmJsMain` — Compose for Web paints one canvas, so the artboard gets its own fixed-position DOM
  canvas kept over the surface's layout bounds, and an `overlay` passed to `WeftRive` draws *under*
  it. `resizeDrawingSurfaceToCanvas` is the only place the device pixel ratio is applied; the caller
  must not write `canvas.width`/`canvas.height`. The runtime script is a `<script>` element rather
  than a bundled import, so a missing runtime degrades to `Unsupported` instead of failing the
  bundle of every app that links the module.
- `jvmMain` — no runtime, so the surface reports `Unsupported` with a reason that names what a
  Desktop implementation would need.

## Rules

- Keep `app.rive`, `RiveRuntime`, `UIKit`, and DOM types out of `commonMain`; only a platform source
  set may name them. The public surface is Weft types, Compose types, and `kotlinx.coroutines` types.
- Never set `isOpaque = true` on the iOS surface and never enable `discoveredClangModulesImplicitly`:
  the façade imports the vendor package itself, so the Kotlin build sees one Swift package.
- A write that arrives before the surface exists is held, not dropped, and a repeated write to one
  property keeps only its newest value. A failure inside a platform step becomes
  `WeftRiveState.Error`, never an exception thrown into a frame.
- `Unsupported` and `Error` stay separate: a screen that draws a design-system state for one must be
  able to tell which it got.
- The runtime is released by the surface that created it. The leaf closes no `RiveFile` on Android
  and cancels no observer the runtime owns; `WeftRiveView.dispose` on iOS and `cleanup()` in the
  browser are the only releases, and both are called when the composition leaves.
- Rive is MIT-licensed on all three targets; a document's own licence travels with the `.riv` file
  and is the app's to carry.

## Verification

```bash
./gradlew :weft-rive:compileKotlinJvm :weft-rive:compileKotlinWasmJs
./gradlew :weft-rive:compileDebugKotlinAndroid
./gradlew :weft-rive:compileKotlinIosSimulatorArm64 :weft-rive:compileKotlinIosArm64
./gradlew :weft-rive:check
./gradlew verify   # root verification, including the BOM and publication metadata
swift build --package-path weft-rive/iosInterop/WeftRiveKit   # the façade, no simulator
```

`check` compiles every target, runs the shared tests, and checks the publication metadata. The
common tests cover the controller's queue, content equality of a source, and the state rules; the
Swift package's tests cover the fit and alignment names Kotlin sends. A live artboard needs a device,
an emulator, or a browser with the runtime script reachable, so no CI job claims one.
