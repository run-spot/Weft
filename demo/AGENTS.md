# demo - the Weft capability consumer

Read the repository map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`demo` build only.

## Role

`demo` is a consumer of the released Maven Central artifacts: `:demo-core` pins every
`run.thespot.weft:*` module through `weft-bom`, and nothing in this build is substituted from the
checkout next door. It is not part of
the root build and publishes nothing. Its purpose is to prove, per capability, that the library
works from a Kotlin-only app: one Android app, one iOS app, one browser (Wasm) build, and a shell
that discovers the demo screens at runtime instead of naming them. Demo UI lives only here, which is why the library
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
  with no Koin graph), and every screen sits in one of two frames. A text-only screen scrolls whole
  in `DemoPage`, and a screen whose main action the user starts there passes that action to
  `DemoPage`'s `bottomBar` slot so it stays out of the scrolling panel. A screen whose surface
  carries the page - the map, the game scene - is `DemoSurfacePage`: the surface fills the body under
  the top bar and the controls are a `WeftPersistentSheet` over its bottom edge, with no scrim and no
  back interception.
- A screen builds its list, its choices and its states from the components in `:weft-core` instead
  of drawing them: rows are `WeftListItem`, a choice is a labelled row of `WeftChip`s
  (`DemoChipRow`), a colour is `DemoSwatchRow`, a field is `DemoTextField`, a setting is
  `DemoSwitchRow`, an empty or loading state is `WeftStateView` / `WeftSkeleton`, and a step that
  cannot be undone asks through `DemoDestructiveDialog` first. An amount is
  `WeftTextRole.Amount`, never a hand-set tabular `TextStyle`.
- An empty state offers its action only when the screen has no fixed action bar: a page whose main
  action already sits in `bottomBar` passes the text-only `DemoEmptyState`, so one command never has
  two buttons.
- A card states one sentence and folds the rest: `DemoCard`'s `caption` is what the card is, and
  `details` holds the part only a reader who asks for it needs, behind `Show details`.
- A list is not a card: `WeftListItem` rows sit directly on the page surface (the catalog puts them
  straight into its `LazyColumn`), because the row already carries its own 20 dp content inset and
  its separator and a card's 16 dp padding would stack on both. A card holds a form or one
  explanation; a list is a section of its own, under a `DemoSection` caption where the page uses
  the design system's edge-to-edge blocks.
- The sheet of a `DemoSurfacePage` collapses to its **last** block: v1 measures the sheet's content
  and slides it down by its own height minus `peekHeight`, so the one line a reader should see
  before dragging (a provider and a zoom, a scene and its frames) is written last, and `peekHeight`
  includes the navigation-bar inset the sheet draws. A control that needs the keyboard or a page of
  its own is a modal `WeftBottomSheet` (the map's provider chooser), so the keyboard never decides
  the sheet's height.

## Verification

From the repository root:

```sh
./gradlew -p demo :composeApp:check
./gradlew -p demo :androidApp:assembleDebug
```

The demo is a separate build, so the root `./gradlew verify` and `./scripts/verify.sh` do not compile
it; run the two commands above before opening a change. iOS packaging
(`./gradlew -p demo :iosApp:packageIosSimulatorApp`) needs a macOS host with Xcode.
