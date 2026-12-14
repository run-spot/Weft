---
name: weft-rive
description: "Play a Rive animation in a Weft app through :weft-rive: WeftRiveSource.Bytes and rememberWeftRiveState, the data-binding writes and numberFlow, fit/alignment/touch, the overlay slot, the per-target routes (rive-android, the WeftRiveKit Swift facade, the @rive-app/canvas DOM canvas, Desktop Unsupported), and the rules that keep a blank frame, a swallowed tap, or a double free out of a release. Use when a screen shows a .riv animation."
---

# Weft Rive

Use this skill when a screen shows a Rive animation: an onboarding hero, an empty-state droplet, a
progress character, a celebration. Read `docs/architecture/rive.md` first - it owns the contract, the
per-target routes, and the iOS interaction rules this skill routes work through. Read the selected
project's `WEFT.md` and the nearest `AGENTS.md` before changing modules, and follow
`docs/architecture/dependency-policy.md` for every dependency you are tempted to add: `app.rive` is a
leaf `implementation` dependency of `:weft-rive`, so an app adds no coordinate for it.

## The shape of the work

A Rive screen is three things and nothing else: bytes, a controller, and the surface.

```kotlin
val source = remember { WeftRiveSource.Bytes("onboarding", onboardingBytes) }
val rive = rememberWeftRiveState(source = source, stateMachine = "Flow")

WeftRive(
    controller = rive,
    modifier = Modifier.fillMaxSize(),
    fit = WeftRiveFit.Contain,
) {
    // Compose content over the animation, in the same tree.
    WeftButton(text = "Continue", onClick = { rive.fireTrigger("Continue") })
}
```

- The controller owns `state` (`Initializing`, `Ready`, `Error`, `Unsupported`) and `isPlaying`.
  Draw from those; never infer readiness from your own effects, and never call a setter "after it is
  surely loaded" - the controller holds writes made before the surface attached.
- The surface draws the artboard and then your `overlay`. On Web the overlay draws *under* the DOM
  canvas; keep a Web HUD inside the artboard.
- `Unsupported` is not an error. On Desktop the surface draws the reason instead of the animation, so
  a shared screen keeps its layout and its tests.

## Driving the artboard

Author the `.riv` with a **view model** in the Rive editor. This module addresses every input by one
path and writes it with the property's own type:

| Call | Use for |
| --- | --- |
| `setNumber("progress", 0.4f)` | a bar, a load level, a percentage |
| `setBoolean("isLoading", true)` | a toggle, a state the artboard reacts to |
| `setString("title", text)` | text bound into the artboard |
| `setEnum("mood", "Calm")` | a data enum, by the value name the editor spells |
| `fireTrigger("celebrate")` | a one-shot transition |
| `numberFlow("progress")` | reading a value the artboard owns |

- A file authored with **state-machine inputs only** cannot be driven from app code: `rive-android`
  has no input setter on its state machine. Re-author the artboard with data binding.
- `numberFlow` is the only read-back. Collect it in a `LaunchedEffect` or through
  `collectAsState`; it reports the current value on subscription and never completes.
- Enum values are strings, matched exactly. A typo silently leaves the property at its old value; the
  editor's value names are the source of truth.

## Who gets a touch

| `WeftRiveTouch` | Meaning |
| --- | --- |
| `Rive` (default) | the artboard consumes the gestures it understands |
| `Shared` | the artboard handles them without consuming, so a parent gesture also runs (Android) |
| `Passthrough` | the artboard receives none; the Compose content behind it gets every tap |

Use `Passthrough` for a decorative animation drawn over a form. This is not cosmetic: a transparent
artboard still hit-tests on iOS and in the browser, and it will swallow the taps of the buttons under
it.

## Rules that keep a release clean

- **One animation per screen.** `rememberRiveWorker` on Android owns a render thread and the iOS
  display link keeps drawing off screen. A list of animated cells is a design change, not a loop of
  surfaces.
- **Never close the file yourself.** `rememberRiveFile` owns the lifetime; a `DisposableEffect {
  close() }` around it is a double free. The surface releases everything when the composable leaves.
- **Never set `isOpaque` and never assign `contentsScale`** in the iOS façade: `RiveUIView` already
  renders transparent and re-derives the scale from the screen.
- **Write the bytes once.** `WeftRiveSource.Bytes` compares by content and `rememberWeftRiveState`
  keys on it, so rebuild the array on every recomposition and the file reloads on every frame.
- **Keep the file small.** A big `.riv` costs the app bundle on every target and, on Web, crosses an
  extra base64 hop before the runtime decodes it.
- **Say the iOS cost out loud.** The upstream `RiveRuntime` binary is 148.2 MiB before dead stripping;
  it is not a small dependency, and the app bundle is where a reader will notice it.

## Setting it up

1. Add the leaf (a project that consumes `weft-bom` already has it aligned, and adds no version):

   ```kotlin
   implementation("run.thespot.weft:weft-rive")
   ```

2. Put the `.riv` in the app's own resources and read it into bytes where the screen builds:

   ```kotlin
   val bytes = remember { RiveAssets.onboarding() }   // your resource story, not the library's
   ```

3. Build the controller and the surface as in the first example. Do not add an engine, a second
   renderer, or a platform branch to the screen: a target the leaf cannot render reports
   `Unsupported` on its own.

4. On Web, either accept the pinned runtime URL or serve it yourself before the first surface
   composes:

   ```kotlin
   WeftRiveWebRuntime.scriptUrl = "/rive.js"   // serve rive.js and rive.wasm from the same directory
   ```

## Verifying

```bash
./gradlew :weft-rive:check
./gradlew verifyWeftDependencies
```

A green build proves the wiring, not the animation. Before calling it done, play the real `.riv` on
an Android device, on an iOS device or simulator, and in a browser; call a setter before the surface
attaches and check it lands; and confirm Desktop draws the reason instead of a blank box. Then check
the thrown-away case: an artboard with a property path typo must leave the old value rather than
throw into the frame.
