# `:weft-designsystem:montage` Library

## Role

`weft-designsystem-montage` is the Montage KMP implementation of the shared `WeftDesignSystem`
capability. It publishes as `run.thespot.weft:weft-designsystem-montage` and is version-aligned by
`:weft-bom`. It maps Montage's `WantedColorScheme`, `WantedTypography`, and shape tokens onto Weft's
semantic tokens (`WeftColors`, `WeftTypography`, `WeftSpacing`, `WeftShapes`) and draws the shared
components with Montage's buttons and text field plus Compose foundation for the primitives Montage
0.0.13 does not publish. Montage types stay inside this module; the public contract is
`:weft-core`'s `WeftDesignSystem`.

On iOS 26 and newer the bottom navigation and the data top bar are drawn as the system's own glass
material instead of a Compose strip, through the checked-in `WeftGlassKit` Swift package under
`iosInterop/`. Those are the only platform-native components in this leaf, and every other platform
and every earlier iOS version keeps the Compose component.

## Entry points

- `MontageDesignSystem.kt` exposes the `MontageDesignSystem` plugin object, its
  `WeftDesignSystemConfig` (`darkTheme`), and the private implementation that renders plain and
  annotated text, buttons, text fields, switches, cards, top bars, dividers, surfaces, list rows
  (`WantedListCell`), chips (`WantedChip`), skeletons (`WantedSkeletonRectangle`), the empty-state
  view (`WantedFallbackView`), the bottom navigation (a 56 dp strip over
  `WantedBottomAppBarDefaults.windowInsets`, icons drawn with `rememberVectorPainter`, or the iOS
  glass bar), the scaffold, the bottom sheet, the dialog, and the snackbar.
- The scaffold keeps the window safe area on its own container and hands the content each filled
  bar's measured height as padding on that side, so a top bar sits on the window's top edge over the
  status bar and a bottom bar on its bottom edge over the gesture bar, and content can run behind
  either. A side whose bar slot is empty keeps that side's inset on the container instead.
- The top bar spans the window's top edge and carries the status-bar inset inside its own material
  (`WantedTopAppBarDefaults.windowInsets`), the way the bottom bar carries the gesture-bar inset.
  Both top-bar paths share `MontageTopBarRow`, so the slot version and the data version differ only
  in where the controls come from.
- `WeftGlassBar.kt` (`commonMain`) declares the `WeftGlassBottomBar` hook, which answers `true` when
  the platform drew the bar and `false` when the Compose bar must draw it. `WeftGlassBar.android.kt`,
  `.jvm.kt`, and `.wasmJs.kt` answer `false`; `WeftGlassBar.ios.kt` asks the `WeftGlassKit` façade.
- `WeftGlassTopBar.kt` (`commonMain`) declares the same kind of hook for the data `topBar`. Every
  non-Apple actual answers `false`; the iOS actual asks the façade and keeps the Compose row when the
  system has no glass to draw.
- `iosInterop/WeftGlassKit` is the Objective-C-visible Swift façade. `WeftGlassBar` owns the
  `UIGlassEffect` material, the destination views, their taps, and their accessibility elements, and
  exposes `hasGlass`, `resetItems`, `appendItemWithLabel:icon:isEnabled:`, and
  `updateSelectionWithIndex:tintColor:selectedTintColor:disabledTintColor:fontSize:bottomInset:`.
  `WeftGlassTopBarView` owns the same material for the data top bar and exposes `hasGlass`,
  `updateTextWithTitle:fontSize:topInset:titleColor:`, `updateLeadingWithIcon:label:isEnabled:`,
  `resetActions`, and `appendActionWithIcon:label:isEnabled:`; its geometry lives in the UIKit-free
  `WeftGlassTopBarMetrics` so `swift test` runs it on a macOS host.
- `koin/MontageDesignSystemWeftContribution.kt` installs the plugin without configuration so an app
  can collect it with `getAll<WeftContribution>()`.
- `koin/MontageDesignSystemKoinModule.kt` is the Koin Annotations module for this artifact.

## Dependencies

- Depends on: `:weft-core` for `WeftDesignSystem` and the token contracts, `run.thespot.montage:montage-kmp`
  as an implementation dependency, Koin Annotations for the contribution, and the checked-in
  `WeftGlassKit` Swift package on the Apple targets (a released artifact resolves the same sources
  through the root `Package.swift` catalog at its release tag, as `weft-live` does for
  `WeftLiveKit`).
- Depended on by: applications that select Montage, the default design system. Do not depend on it
  from another design-system leaf.

## Rules

- Keep Montage types out of every public signature; expose only the plugin object and its Koin types.
- Never add a second design system to a runtime. This plugin declares
  `type = WeftDesignSystem::class`, so a duplicate installation must fail through the core check.
- A primitive or token that Weft screens need belongs to `:weft-core` and every leaf, not to this
  adapter alone.
- Read the mode from `isDarkTheme` and let `WeftThemeProvider` choose it; do not read the system
  setting inside the adapter.
- Add a component only when `:weft-core` declares it, and keep the adapter free of app-specific
  styling.
- Never reference `UIGlassEffect` (or any other iOS 26 symbol) from Kotlin. A Kotlin reference is
  strongly linked and crashes the app at launch on iOS 16 to 25; availability belongs in the Swift
  façade, and the Kotlin side only asks the façade what it drew.
- The glass bar is additive to the `bottomNavigation` contract: the items, the selected index, the
  callback, and the two-to-five-item rule stay in `:weft-core`. Do not widen the contract for it.
- The glass path may decline: no glass material, or an icon that will not rasterize, falls back to
  the Compose bar. A screen must never lose its navigation because the native path failed.
- The data top bar is the only path that reaches the glass bar. An icon that will not rasterize makes
  the whole bar fall back rather than draw a control without a glyph.

## Verification

- `./gradlew :weft-designsystem:montage:check`
- `./gradlew :weft-designsystem:montage:compileKotlinIosArm64 :weft-designsystem:montage:compileKotlinIosSimulatorArm64`
- `swift test --package-path weft-designsystem/montage/iosInterop/WeftGlassKit`
- `./gradlew :weft-core:check`
- `./gradlew verifyWeftDesignSystemLayout`
