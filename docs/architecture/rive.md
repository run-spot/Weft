# Rive

Weft treats vector animation as a capability, not as a library a screen reaches for. `:weft-rive`
owns one `expect/actual` contract: the Android source set maps it onto `app.rive:rive-android`'s
Compose API, an iOS façade maps it onto `rive-app/rive-ios`, a browser source set drives
`@rive-app/canvas` on its own DOM canvas, and a target with no runtime reports
`WeftRiveState.Unsupported` with a reason instead of drawing an empty box.

The reason is not symmetry. The three Rive distributions differ in exactly the places that leak into
a screen: the Android artifact ships a Compose surface inside the same aar, the iOS runtime's
authored API is Swift-only while the Objective-C headers left in it are the deprecated legacy data
binding, and Desktop JVM has no official runtime at all. An app that installs Rive itself therefore
installs a different integration per target, repeats the same façade and the same file-lifetime
mistake, and ships the same silent blank frame where a runtime is missing. The module is the one
place that knows which target can do what, so a shared composition root keeps compiling everywhere
([Module layout](module-layout.md)).

## The contract in `:weft-rive`

Package `run.thespot.weft.rive`:

| Type | Responsibility |
| --- | --- |
| `rememberWeftRiveState` | Builds the `WeftRiveController` for one source, artboard, and state machine, and releases the platform surface when the composable leaves the tree. The remember key is the source plus the two names plus the autoplay choice. |
| `WeftRiveController` | Owns `state` and `isPlaying`, plays, pauses and resets, writes five kinds of input by path, and reads one back with `numberFlow`. It also carries the source and the two names, so one controller is all a surface needs. |
| `WeftRive` | The surface, with `fit`, `alignment`, `touch`, `overlayDrawsOverCompose`, and an `overlay` slot that composes after the surface. |
| `WeftRiveSource` | Where the bytes come from. This number carries `Bytes(name, data)` only, compared by content so a rebuilt source does not reload the file. |
| `WeftRiveState` | `Initializing`, `Ready`, `Error(message)`, `Unsupported(reason)`. A missing runtime is a configuration outcome and is not an error. |
| `WeftRiveFit`, `WeftRiveAlignment`, `WeftRiveTouch` | The module's own enums, so a screen never imports `app.rive` or `RiveRuntime` to name a fit, an alignment, or a gesture owner. |

```kotlin
val source = WeftRiveSource.Bytes("onboarding", bytes)
val controller = rememberWeftRiveState(source, stateMachine = "Main")

WeftRive(controller, modifier = Modifier.fillMaxSize()) {
    WeftText("Rive: ${controller.state}")
}
```

### The controller owns the state

A screen observes `controller.state` and never infers it from its own effects. `Initializing` means
the surface has not attached yet, and only `detach` returns to it. `Error` carries a message that is
safe to show; `Unsupported` carries the reason a target cannot render, and the module's own
placeholder draws both, so a screen never shows a blank frame where a runtime is missing.

### Commands sent before the surface attaches

A setter that arrives before the platform surface attaches is held in a queue of sixteen entries and
flushed in order on attach, with the last value winning per property. That is what lets a screen
restore its state in the first composition instead of waiting for `Ready`: the controller is
attached only when the runtime can accept a write, which is after the file decoded on Android and in
the browser and after the façade reports `ready` on iOS. A failure folds into
`WeftRiveState.Error(message)`; nothing throws out of the surface.

## The module convention: `weft-rive`

The contract says how an animation is played; an app still decides what animation exists. The module
is one leaf, not a parent with one child: there is no second animation provider for it to group with,
so `:weft-rive` sits beside `:weft-media` and `:weft-webview` and waits for a real second provider
before it grows a namespace ([Module layout](module-layout.md)).

```
:weft-rive                  run.thespot.weft:weft-rive       one leaf, four targets
weft-rive/iosInterop/WeftRiveKit                             the SwiftPM façade iOS needs
```

- **An app adds one coordinate and nothing else.** It arrives through `weft-bom`; the app that already
  consumes the BOM declares no line for it. The library pins `app.rive` as a leaf `implementation`, so
  `app.rive` types never reach app source and `verifyWeftDependencies` sees no new direct dependency
  ([Application dependency policy](dependency-policy.md)).
- **No second runtime beside it.** Lottie, a hand-rolled vector player, or a vendored copy of Rive are
  not app workarounds; a second animation provider is the module's own next number.
- **The wiring is the same six lines every capability leaf uses**: the Gradle include, the `weft-bom`
  constraint, `weftLibraryProjects`, the release publish task, the version catalog entry, and the root
  `Package.swift` product for the façade.
- **A module keeps its landmark.** `weft-rive/AGENTS.md` names the module, its dependencies, its
  rules, and how it is verified, because a module without one fails the repository's landmark check.

## Inputs and data binding

Inputs are addressed by path: one string per input, the same on every target. A data binding path
(`"health"`, `"enemy/hp"`) reaches the artboard's view model instance, and the property type chooses
the writer:

| Write | Read |
| --- | --- |
| `setNumber(path, Float)`, `setBoolean(path, Boolean)`, `setString(path, String)`, `setEnum(path, String)`, `fireTrigger(path)` | `numberFlow(path): Flow<Float>` |

- **A number is read back with `numberFlow`.** It is the only supported way to observe a value the
  artboard owns, and it is what makes an animation follow app state in both directions. The flow is
  published while a surface is attached, and a path asked about before the surface exists is observed
  as soon as the binding attaches.
- **Author the artboard with a view model.** `rive-android` 11.17.2 exposes
  `setNumber`/`setBoolean`/`setString`/`setEnum`/`fireTrigger` on the view model instance only: its
  `StateMachine` has no input setter. A file authored with state-machine inputs alone is
  fire-and-forget playback and cannot be driven from app code. The browser runtime still exposes the
  deprecated state-machine inputs, and this module deliberately does not use them: the contract has
  one address per input, and those calls need two.
- **`WeftRiveTouch` decides who gets a gesture.** `Rive` (default) lets the animation consume it,
  `Shared` lets ancestors see it too on Android, and `Passthrough` makes the surface transparent to
  input, which is the value for a decorative animation over a form. On Web `Shared` and `Rive` are the
  same thing, because the DOM canvas is a separate layer and its events never reach Compose.

## Target routes

| Target | Route in `:weft-rive` | What a different leaf would add |
| --- | --- | --- |
| Android | `app.rive:rive-android:11.17.2` as a leaf `implementation`: `rememberRiveWorker` → `rememberRiveFile(RiveFileSource.Bytes)` → `rememberArtboardResult` → `rememberStateMachineResult` / `rememberViewModelInstanceResult` → `Rive(...)`. The Compose surface is `TextureView`-backed and joins Compose normally. | nothing today: the Compose surface arrives inside the aar. A second renderer would be a separate artifact and a policy change. |
| iOS | the `WeftRiveKit` façade, because `RiveUIView`, `Rive`, and `ViewModelInstance` are Swift types with no `@objc` surface, and the Objective-C headers that remain are the deprecated legacy data binding ([Apple SDK bridges and distribution](apple-interop.md)). | the same façade written per app, or none, which means no data binding and a blank frame. |
| Desktop JVM | none: reports `WeftRiveState.Unsupported` with a reason that names the missing runtime and draws it through the module's placeholder. | a JNI wrapper around the C++ runtime plus a GL or Vulkan backend, which is a module of its own. |
| Web (`wasmJs`) | a `position: fixed` DOM canvas over the Compose viewport, driven by the pinned `@rive-app/canvas` UMD build (`WeftRiveWebRuntime.scriptUrl`), with events drained as a string queue. | an in-canvas renderer, which Compose/Wasm cannot host, or an `ImageBitmap` bridge that loses interactivity. |

Two limits belong to this leaf rather than to the contract. **One worker per screen**:
`rememberRiveWorker` owns a render thread, so a list of animated cells does not get a worker each; the
screen shows one animation. **The file is never closed by the screen**: `rememberRiveFile` owns the
lifetime and returns a `Result`, so a `DisposableEffect { close() }` around it is a double free and
the three `Result` branches are the whole error path. The library floor stays Android 24 and Rive's
own 21 raises nothing.

## The iOS facade: `WeftRiveKit`

The façade is one `UIView` subclass, `@objc(WeftRiveView)`, that owns the `RiveUIView` **and** the
view model instance, and Kotlin reaches it as
`swiftPMImport.run.thespot.weft.weft.rive.WeftRiveView`. There is no `.def` file for it:
`swiftPMDependencies` builds the cinterop klib and the import name is the façade's Gradle path, not
the vendor package name. The façade exposes `load`, `setPaused`, `setInteractionEnabled`, `setFit`,
the four typed setters, `fireTrigger`, `observeNumber`, `dispose`, and an `onState` callback; the
selector names are fixed with `@objc(...)` only where the Swift default import name would otherwise
leak into Kotlin. The fit and alignment mapping lives in a UIKit-free file so the package's tests run
on a macOS host without a simulator.

Interaction rules, from `RiveUIView`'s own code. Read them before touching the façade, because every
one of them is a defect that shows up only on a device:

| # | Rule |
| --- | --- |
| T1 | Never raise `isOpaque`. `RiveUIView` already sets a clear `MTLClearColor` and `isOpaque = false`; turning it on fills the frame black behind Compose. |
| T2 | Switch input off with `isUserInteractionEnabled = false`. A transparent `MTKView` still hit-tests, so an animation over a button swallows every tap. |
| T3 | Placement is two modes with two jobs: the plain interop view when Compose draws above the animation, and `placedAsOverlay` only when the character itself draws over Compose UI. Using the overlay by habit covers the screen, which is why `overlayDrawsOverCompose` defaults to false. |
| T4 | Pair T2 with the interop `interactionMode`. Input off alone means "the animation ignores touches"; a `.riv` with its own buttons needs Compose's hit area emptied instead. |
| T5 | Let UIKit own the scale. Kotlin creates the view with a zero frame and never assigns `contentsScale`: the view re-derives it from the screen when it moves to a window, and a second calculation draws Retina content at half size. |
| T6 | Clip in the native layer. `layer.cornerRadius` (times the contents scale) and `masksToBounds`, because a Compose `Modifier.clip` does not cut an interop layer and a rounded card leaks a square animation. |
| T7 | Tie `isPaused` to the screen's lifecycle. The display link keeps drawing off screen; pause on background and on leaving the composition, and leave `frameRate` at its default. |

The iOS deployment floor stays Weft's 16.1: `rive-ios` asks 14.0, so the module moves nothing. The
upstream binary is 148.2 MiB and dead-strips per architecture at link time, but it still lands in the
app bundle and in the SwiftPM checkout, so say that before promising a small iOS download.

## The Web route

Compose for Web paints the whole app onto one `<canvas>`, so an artboard cannot be drawn "inside" a
composable. The surface creates its own `position: fixed` canvas above the Compose viewport, keeps it
over the surface's layout bounds from `onGloballyPositioned`, and lets `@rive-app/canvas` render into
it. Three consequences a Web screen should know:

- **An `overlay` passed to `WeftRive` draws under the artboard.** The DOM canvas is a separate layer
  above the Compose canvas. A HUD that must sit above a Rive animation belongs in the artboard, or in
  a future in-canvas renderer.
- **The canvas follows the surface, not the page.** Bounds are measured in window coordinates, so a
  scrolling Compose container keeps the artboard aligned; a host page that scrolls the document
  instead needs its offset added, which this number does not do.
- **The runtime arrives as a `<script>` element, not as a bundled import.** A library cannot assume
  its own `npm` dependency reached the app's install, and an unresolvable `@JsModule` or `import()`
  fails the *bundle* of every app that links the module. `WeftRiveWebRuntime.scriptUrl` defaults to
  the pinned UMD build and `rive.wasm` is resolved beside it, so a host behind a strict CSP serves
  both files itself and assigns its own URL before the first surface composes.

`resizeDrawingSurfaceToCanvas` is the only place the device pixel ratio is applied: the caller must
not write `canvas.width`/`canvas.height`, and must place the canvas before asking for a resize.

## Assets

- A `.riv` file is app data, not module data: the module carries bytes and never a path or a bundle.
  The app keeps the file where its own resource story puts it and hands the bytes to
  `WeftRiveSource.Bytes`.
- Fetch or record a file with `assetkit` and keep its licence beside it. A Rive file is authored
  artwork; the licence line travels with the bytes, the same way the audio capability keeps one
  recording per loop.
- Keep the file small and the work in the artboard. A large binary costs the app bundle on every
  target, and a per-frame write from Compose into a bound number costs the main thread. On Web the
  bytes cross one extra hop as base64 before the runtime decodes them.

## Lifecycle and ownership

- **One animation per screen.** `rememberWeftRiveState` releases the surface when the composable
  leaves the tree, so a controller never lives in a singleton and never serves two `WeftRive` calls.
- **A paged or scrolling screen pauses what it does not show** instead of keeping several display
  links alive.
- **Returning to a screen restores state early**, in the first composition, because the queue of
  sixteen entries survives the attach.

## Previewing and testing

A preview runs on Desktop JVM, where this module reports `Unsupported`, so a preview draws the reason
instead of the animation. Preview the screen's text, controls, and layout around the surface, and
never treat a preview as proof that an animation plays. A Rive screen previews like any other
composable, and its preview state is a deterministic sample, not a recorded file.

## The demo showcase

The demo carries one Rive screen, registered like every other capability: a `:feature-rive` module
with the demo catalog's entry point, a `.riv` in its resources, and play, pause, reset, a number
slider bound to a value, a trigger button, and the three touch modes in its sheet. It lands with the
release whose BOM first carries `weft-rive`, because the demo resolves published artifacts and
substitutes nothing from the checkout next door - which is why this module's pull request ships no
demo module and documents the screen for the release that follows it.

## Verification

~~~bash
./gradlew :weft-rive:check :weft-bom:check
./gradlew verifyWeftDependencies                # no app-level addition for app.rive
./gradlew :weft-rive:compileKotlinIosSimulatorArm64   # the facade's cinterop import exists
swift build --package-path weft-rive/iosInterop/WeftRiveKit
python3 scripts/weft.py verify
~~~

Compilation and a green `check` prove none of what this capability is for. An integration is not done
until a real `.riv` plays on an Android device, on an iOS device or simulator, and in a browser, a
setter called before the surface attached still lands, a data-bound number drives app state in both
directions, and Desktop draws the reason instead of a blank box. The rules in the order a screen
meets them are in [`skills/weft-rive/SKILL.md`](../../skills/weft-rive/SKILL.md); the audio capability
is the same shape of leaf ([Audio](audio.md)).
