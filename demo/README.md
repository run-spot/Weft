# Weft Demo

The demo is a Kotlin-only consumer of the Weft capability modules: one Android app, one iOS app,
and a shell that discovers its screens at runtime. It resolves the released libraries from Maven
Central - `:demo-core` pins them through `weft-bom` - and substitutes nothing from the checkout next
door, so it exercises the artifacts a real consumer receives.

## Layout

| Module | What it owns |
| --- | --- |
| `:demo-core` | `WeftDemoEntry` (the demo contract), `DemoSession` (app-level state: installed design system, engine and map provider with its key, snackbar), the shared routes (`DemoCatalogRoute`, `DemoDetailRoute`), the shared screen frame (`DemoPage` with its optional fixed viewport and action bar, `DemoCard`, `DemoPill`), the shared controls (`DemoChipRow`, `DemoSwatchRow`, `DemoTextField`, `DemoSwitchRow`, `DemoEmptyState`, `DemoDestructiveDialog`), and the preview wrapper. |
| `:feature-designsystem` | Runtime design-system switch between Montage, Material 3 and MIUIX, plus a component tour: the type scale and colour tokens, the button variants including the floating `WeftButtonVariant.Glass` control, a text field and a switch, a card for `WeftSegmentedControl` (the slider card arrives with 0.9.0), overlays (bottom sheet, slot dialog, action sheet, alert, confirm alert, snackbar), a `WeftListItem` row set, `WeftChip`s, `WeftSkeleton` and `WeftStateView`, the `WeftTextRole.Amount` figure and its annotated string, a `WeftBottomNavigation` with a badged destination, and a `WeftPersistentSheet` beside a glass control. Its top bar carries the bar's overflow menu, so the one screen shows every component the Liquid Glass round added. |
| `:feature-webview` | `WeftWebView` on `https://www.google.com` in the page's fixed viewport: history, reload, stop, a local HTML document, JavaScript evaluation, and a live callback log in the scrolling panel. |
| `:feature-map` | Kakao Maps or NAVER Maps installation, camera presets (Pangyo, Gangnam, Seoul Station), zoom commands, and a live camera readout; a `WeftButtonVariant.Glass` Recenter control floats over the map and an action sheet changes or removes the provider. The map keeps the viewport while the controls scroll. |
| `:feature-navigation` | Navigation 3 through `weft-navigation`: the published back stack and attach state, the routes it holds, and push, pop and reset. |
| `:feature-sensors` | `weft-gps` location stream and `weft-bluetooth` BLE scan, the runtime permission requests the two need, and the typed permission failures. |
| `:feature-platform` | Login, push, live activity and game engine contract status, plus the game controller and message bridge. |
| `:feature-game-bevy` | The Bevy engine on Android: the engine switch between Unity and Bevy, the native 3D scene with its fps/state badge, and the SPEED/COLOR/PING controls in the panel beside it. |
| `:feature-ads` | `weft-ads` banner (three sizes), interstitial and rewarded placements filled with Google's published test ad units, plus the library's load state, phases and event log. |
| `:feature-billing` | `weft-billing` over a mock store and the platform store: a sample catalog, one purchase button per product, restore and completion. |
| `:feature-media` | `weft-media` system photo picker and camera with a configurable selection count, longest side, quality and format, the state each launcher reports, the returned images with their metadata, the app-state handoff, and the export that writes the kept bytes into the app's own directory. |
| `:feature-biometrics` | `weft-biometrics` capability readout, the platform prompt with app-supplied copy, the platform secure store key by key, and an app-owned vault only a confirmed match unlocks. |
| `:composeApp` | The shell: Koin module list, Weft runtime, scaffold, navigation host, catalog list. |
| `:androidApp`, `:iosApp` | The two platform entry points. |

Each `:feature-*` module registers its screen with Koin and contributes nothing else to the app:

```kotlin
@Module
@ComponentScan
@Configuration
class WebViewDemoKoinModule

@Single(binds = [WeftDemoEntry::class])
class WebViewDemoEntry(private val session: DemoSession) : WeftDemoEntry {
    override val id = "webview"
    override val title = "Web view"
    override val subtitle = "Load google.com in the platform engine, drive history, and evaluate JavaScript."
    override val badge = "WEB"
    override val order = 20

    @Composable
    override fun Content(onBack: () -> Unit) = WebViewDemoScreen(session, onBack)
}
```

The concrete class is the Koin primary key and `WeftDemoEntry` is a secondary binding, so several
features can bind the same contract without overwriting each other - the same shape
`WeftDiAnalyzer`'s `SHARED_BINDING_OVERWRITE` rule requires for `WeftNavEntry` and
`WeftContribution`.

## Where the Liquid Glass surfaces are shown

Montage presents part of this catalog with UIKit's own Liquid Glass on iOS 26 and newer, so the demo
is where each trade is visible rather than only described. The design-system tour is the screen to
start from; the map screen is the one that floats a control over live content.

| Surface | Where to look | What iOS 26 draws instead | Needs a pin of |
| --- | --- | --- | --- |
| data top bar | every screen — `DemoPage` builds its bar from `WeftTopBarItem` values | the whole bar, its 44 pt controls and template icons, on the system material under a Compose scroll-edge gradient | 0.6.0 |
| bottom sheet | Design systems — `Open bottom sheet` | a `UISheetPresentationController` page sheet with the system grabber and no tap-outside dismissal | 0.6.0 |
| `WeftButtonVariant.Glass` | Design systems — the `Recenter` control in `Sheet and bar`; the map screen | `UIButton.Configuration.glass()` in the box the label reserves | 0.7.0 |
| action sheet | Design systems — `Open action sheet` | a popover pointing at the button that opened it, with no cancel row (a tap outside is the cancel) | 0.7.0 |
| alert and confirm alert | Design systems — `Alerts`, both triggers | `UIAlertController` in `.alert`, with the text field, the Return key on the preferred action and no outside dismissal | 0.7.0 |
| bottom-navigation capsule | Design systems — the bar under `Sheet and bar` | the system's floating capsule: a 62 pt pill, centred 21 pt above the window edge | 0.7.0 |
| bar menu | Design systems — the overflow in the top bar | a `UIMenu` of the control that opened it, with the rows' icons and destructive colour | 0.8.0 |
| navigation badge | Design systems — the `My` destination in that bar | the bar's own pill on the destination's icon, announced with the label | 0.8.0 |
| segmented control | Design systems — `Segmented control` | the system's `UISegmentedControl` in its glass shape | 0.8.0 |
| slider | Design systems — `Slider` (the card arrives with 0.9.0) | the system's `UISlider`, whose knob turns to glass under the finger | 0.9.0 |

The last column is the release whose `weft-bom` first carries the API a row calls, under the plan
that tags the main line as 0.7.0 and the three contract additions — the bar menu, the navigation
badge and the segmented control — as 0.8.0, with the slider a release later in 0.9.0. Roll the
releases into one and every row moves up; what does not change is the rule below.

That column decides whether the catalog builds at all: the demo resolves the published artifacts
through `:demo-core`'s BOM pin and substitutes nothing from the checkout, so a section written
against an API above the pin does not compile. The pin must therefore move with the release that
ships the row, not after it — and the catalog already needs a pin above 0.6.0, because the action
sheet, the Glass variant and the alerts it shows have shipped since 0.7.0.

## How the shell discovers the demos

`WeftDemoApp` loads one Koin module per feature, then:

- `koin.getAll<WeftNavEntry>()` feeds `WeftNavHost`. The app has a single `DemoHostNavEntry` with two
  routes: the catalog and `DemoDetailRoute(id)`.
- The catalog lists `getAll<WeftDemoEntry>()` in a status strip and five clusters read from `order`
  (`Interface` below 30, `Map and navigation` 30-49, `Platform` 50-69, `Commerce` 70-79, and `Media
  and security` 80 and up), and tapping a card pushes `DemoDetailRoute(entry.id)`. The detail entry
  resolves that id from the same injected list and calls `entry.Content(onBack = { controller.pop() })`.
- Adding a capability demo means adding one module, one `@Module` class, one
  `@Single(binds = [WeftDemoEntry::class])` class, and one line in the shell's `modules(...)` call.
  No route, list, or icon changes.

## What the runtime installs

`WeftDemoApp` creates one `Weft` runtime:

```kotlin
Weft {
    install(designSystem.plugin)        // Montage (default), Material 3, or MIUIX
    if (mapProvider != null) mapProvider.installer(this, mapKey)   // Kakao Maps or NAVER Maps
    install(Gps)
    install(Bluetooth)
    install(Biometrics) { secureStoreName = "weft-demo-vault" }
    install(gameEngine)                 // Unity (default) or Bevy
}
```

The runtime is rebuilt when the design system, the game engine, the map provider, or the provider's
key changes, because a Weft runtime accepts exactly one of each. The navigation host is not wrapped
in `key(weft)`: a rebuild that keeps the theme in place - an engine or map-provider switch - keeps
the saved back stack and the current screen. A design-system switch may recreate the host, which
starts again at the catalog, so the design-system page re-seeds the stack as catalog -> page instead
of replacing it; the top bar's Back and the system back gesture therefore always return to the
catalog.

Every screen that hosts a native surface - map, web view, Bevy scene - passes it to `DemoPage`'s
`viewport` slot. The viewport keeps 42% of the page height by default - a screen whose surface is
the page passes more through `viewportShare` - and does not scroll; the control panel beside it
keeps the rest and scrolls. That is what stops a drag on the map from scrolling the
controls away, and stops the controls from scrolling the native surface out of view. A screen whose
main action the user starts there passes it to `DemoPage`'s `bottomBar` slot, which keeps the action
out of the panel; with a viewport, the panel drops 8 points of weight so the bar's height comes out
of the panel and the surface keeps the height it had.

Login, push and live activity are **not** installed: each needs a credential or a platform provider
(a Supabase project, a Firebase configuration, a `LiveActivityPlatform`) that the demo does not
ship. The platform page reports that honestly instead of pretending the capability works.

The biometric runtime is initialized by `MainActivity`, which is a `FragmentActivity` because
`BiometricPrompt` takes one. It is the only Activity in the demo, so the photo picker's and the
camera's activity-result contracts run on the same host.

The map provider key is held in memory only. No key is committed or written to disk. Register the
demo's Android package ID (`run.thespot.weft.demo.android`) with the Kakao app configuration or the
NAVER Cloud Platform key before installing that provider on a device.

## Building

From the repository root:

```sh
./gradlew -p demo :androidApp:assembleDebug
./gradlew -p demo :composeApp:check
```

The Android app needs a connected device or emulator for `:androidApp:installDebug`.

The iOS app is Kotlin only - there is no Swift source or Xcode project. Package it for the
simulator:

```sh
./gradlew -p demo :iosApp:packageIosSimulatorApp
```

The bundle is written to `demo/iosApp/build/app/iosSimulatorArm64/WeftDemo.app`; install it with
`xcrun simctl install <device-udid> <app-path>` and launch it with `xcrun simctl launch <device-udid>
run.thespot.weft.demo.ios`.

The browser build renders the same shell through `ComposeViewport`:

```sh
./gradlew -p demo :composeApp:wasmJsBrowserDistribution
```

The site is written to `demo/composeApp/build/dist/wasmJs/productionExecutable`; serve it over HTTP
(not `file://`) to try it, for example
`python3 -m http.server -d demo/composeApp/build/dist/wasmJs/productionExecutable`.
Nothing in this repository publishes that folder to GitHub Pages yet: a deployment workflow is a
separate change, and the folder is uploaded by hand until one lands. Because the browser environment
is what creates the distribution task, `demo/settings.gradle.kts` declares the Node.js, Yarn, and
Binaryen downloads the Kotlin/Wasm toolchain needs instead of the stricter
`FAIL_ON_PROJECT_REPOS` mode the library build uses.

## Current limits

This demo validates the remotely published Maven consumer: it resolves `run.thespot.weft:*` through
the `weft-bom` that `:demo-core` declares and substitutes nothing from this checkout. Kotlin's SwiftPM
import integration is Alpha; the iOS build depends on the Kakao SDK pilot described in the
repository's toolchain policy. Treat the iOS simulator build as evidence for this exact setup, not
as general Kotlin support or a release guarantee. Device packaging and distribution are outside the
demo's current scope.

The demo inherits Kotlin 2.5.0, AGP 9.3.1, Gradle 9.7.0, and Compose Multiplatform 1.12.1 from the
repository. Its Android entry uses `androidx.activity:activity:1.13.0`, the stable version listed in
the AndroidX release notes.
