# demo - the Weft capability consumer

Read the repository map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`demo` build only.

## Role

`demo` is a local Gradle composite consumer of the published-shaped Weft modules. It is not part of
the root build and publishes nothing. Its purpose is to prove, per capability, that the library
works from a Kotlin-only app: one Android app, one iOS app, and a shell that discovers the demo
screens at runtime instead of naming them. Demo UI lives only here, which is why the library
artifacts under `weft-*` stay free of demo code.

## Structure

`demo-core` holds the `WeftDemoEntry` contract, the app-level `DemoSession`, the shared routes, and
the shared screen frame. Each `feature-*` module owns one capability tour and registers it with Koin.
`composeApp` collects the registrations with `getAll<WeftDemoEntry>()` and renders the catalog, the
detail route, and the Weft runtime. `androidApp` and `iosApp` are the platform entry points; they
also carry the process-wide configuration the ad, billing, biometric and media surfaces need (the
AdMob application ID, the Play Billing and biometric Activity wiring on Android, and
`GADApplicationIdentifier`, `NSCameraUsageDescription` and `NSFaceIDUsageDescription` on iOS).
`MainActivity` is a `FragmentActivity` because `BiometricPrompt` accepts no other host. Read the
`AGENTS.md` of the module you are changing next to this file.

## Rules

- A feature module never names another feature module, and never imports an underlying UI library:
  screens use the `Weft*` components and `WeftTheme` tokens from `weft-core`.
- Each demo binds `@Single(binds = [WeftDemoEntry::class])` on its own concrete class, so Koin keeps
  one distinct primary key per feature and the Weft DI analyzer's shared-binding rule is satisfied.
- New capability demo: one module, one `@Module @ComponentScan @Configuration` class, one entry
  class, one line in `composeApp`'s `modules(...)` list. No route and no catalog edit.
- The app installs exactly one design system and exactly one game engine at a time and rebuilds the
  runtime on a switch. The
  host is not wrapped in `key(weft)`, and no screen resets the back stack: a switch either keeps the
  current screen (the theme did not change) or, when the new theme recreates the host, lands on the
  catalog - both leave the catalog as a route the top bar's Back can reach.
- A screen that reads an installed capability uses `LocalWeft.current.getOrNull<…>()` and treats
  the missing plugin as a normal state, because a `@Preview` runtime installs only a design system.
- Every UI composable carries an `@Preview` that renders through `DemoPreview` (a Montage runtime
  with no Koin graph), and every screen sits in `DemoPage`'s frame: text-only screens scroll whole,
  a screen with a native surface passes it to `DemoPage`'s `viewport` slot so the surface keeps
  its height while the panel beside it scrolls, and a screen whose main action the user starts there
  passes that action to `DemoPage`'s `bottomBar` slot so it stays out of the scrolling panel.
- A screen composes the shared controls in `:demo-core` instead of drawing its own: `DemoOptionRow`
  for a choice, `DemoSwatchRow` for a colour, `DemoTextField` for a labelled field, `DemoSwitchRow`
  for a setting, `DemoEmptyState` for an empty list, and `DemoDestructiveDialog` before a step that
  cannot be undone.
- An empty state offers its action only when the screen has no fixed action bar: a page whose main
  action already sits in `bottomBar` passes the text-only `DemoEmptyState`, so one command never has
  two buttons.
- A card states one sentence and folds the rest: `DemoCard`'s `caption` is what the card is, and
  `details` holds the part only a reader who asks for it needs, behind `Show details`.
- A screen whose surface carries the page (the map, the game scene) passes a larger `viewportShare`
  to `DemoPage`, so the surface reads as the page and the controls as the sheet under it.

## Verification

From the repository root:

```sh
./gradlew -p demo :composeApp:check
./gradlew -p demo :androidApp:assembleDebug
```

The demo is a separate build, so the root `./gradlew verify` and `./scripts/verify.sh` do not compile
it; run the two commands above before opening a change. iOS packaging
(`./gradlew -p demo :iosApp:packageIosSimulatorApp`) needs a macOS host with Xcode.
