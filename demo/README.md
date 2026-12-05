# Weft Demo

The demo is a Kotlin-only consumer of the Weft capability modules: one Android app, one iOS app,
and a shell that discovers its screens at runtime. It builds from this repository with a Gradle
composite build, so it exercises the library projects directly without publishing snapshots or
changing their Maven coordinates.

## Layout

| Module | What it owns |
| --- | --- |
| `:demo-core` | `WeftDemoEntry` (the demo contract), `DemoSession` (app-level state: installed design system, Kakao key, snackbar), the shared routes (`DemoCatalogRoute`, `DemoDetailRoute`), the shared screen frame (`DemoPage`, `DemoCard`, `DemoPill`), and the preview wrapper. |
| `:feature-designsystem` | Runtime design-system switch between Montage, Material 3 and MIUIX, plus a component showcase (text roles, buttons, input, switch, card, bottom sheet, dialog, snackbar, divider). |
| `:feature-webview` | `WeftWebView` on `https://www.google.com`: history, reload, stop, a local HTML document, JavaScript evaluation, and a live callback log. |
| `:feature-map` | Kakao map provider installation, camera presets (Pangyo, Gangnam, Seoul Station), zoom commands, and a live camera readout. |
| `:feature-navigation` | Navigation 3 through `weft-navigation`: back-stack depth, push, pop and reset. |
| `:feature-sensors` | `weft-gps` location stream and `weft-bluetooth` BLE scan, including the typed permission failures. |
| `:feature-platform` | Login, push, live activity and game engine contract status, plus the game controller and message bridge. |
| `:feature-game-bevy` | The Bevy engine on Android: the engine switch between Unity and Bevy, the native 3D scene, and the SPEED/COLOR/PING HUD with live FPS. |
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

## How the shell discovers the demos

`WeftDemoApp` loads one Koin module per feature, then:

- `koin.getAll<WeftNavEntry>()` feeds `WeftNavHost`. The app has a single `DemoHostNavEntry` with two
  routes: the catalog and `DemoDetailRoute(id)`.
- The catalog lists `getAll<WeftDemoEntry>()` sorted by `order`, and tapping a card pushes
  `DemoDetailRoute(entry.id)`. The detail entry resolves that id from the same injected list and
  calls `entry.Content(onBack = { controller.pop() })`.
- Adding a capability demo means adding one module, one `@Module` class, one
  `@Single(binds = [WeftDemoEntry::class])` class, and one line in the shell's `modules(...)` call.
  No route, list, or icon changes.

## What the runtime installs

`WeftDemoApp` creates one `Weft` runtime:

```kotlin
Weft {
    install(designSystem.plugin)        // Montage (default), Material 3, or MIUIX
    if (kakaoKey.isNotBlank()) install(KakaoMap) { nativeAppKey = kakaoKey }
    install(Gps)
    install(Bluetooth)
    install(UnityGame)
}
```

The runtime is rebuilt when the design system or the Kakao key changes, because a Weft runtime
accepts exactly one design system and one map provider. The navigation host sits in the same
composition across that rebuild, so its saved back stack is usually kept; because a recreated host
would fall back to its start route, the design-system page re-states its own route right after the
switch. Either way the user lands on a themed screen - the same page or the catalog - and every
screen, not only the design-system page, is drawn by the newly installed system.

Login, push and live activity are **not** installed: each needs a credential or a platform provider
(a Supabase project, a Firebase configuration, a `LiveActivityPlatform`) that the demo does not
ship. The platform page reports that honestly instead of pretending the capability works.

The Kakao native app key is held in memory only. No key is committed or written to disk. Add the
demo's Android package ID (`run.thespot.weft.demo.android`) to the Kakao app configuration before
installing the map provider on a device.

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

## Current limits

This demo validates a local composite consumer, not a remotely published Maven consumer. Kotlin's
SwiftPM import integration is Alpha; the iOS build depends on the Kakao SDK pilot described in the
repository's toolchain policy. Treat the iOS simulator build as evidence for this exact local setup,
not as general Kotlin support or a release guarantee. Device packaging and distribution are outside
the demo's current scope.

The demo inherits Kotlin 2.4.21, AGP 9.3.1, Gradle 9.7.0, and Compose Multiplatform 1.12.1 from the
repository. Its Android entry uses `androidx.activity:activity:1.13.0`, the stable version listed in
the AndroidX release notes.
