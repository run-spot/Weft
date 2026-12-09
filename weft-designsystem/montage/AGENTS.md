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
material instead of a Compose strip, a button can be drawn as the system's Liquid Glass button, and
the bottom sheet is a system page sheet, through the checked-in `WeftGlassKit` Swift package under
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
- `WeftGlassTopBar.kt` (`commonMain`) declares the same kind of hook for the data `topBar`, and
  `WeftGlassSheet.kt` for the bottom sheet. The sheet hook runs before the visibility check, because
  a native sheet has to stay composed to animate the dismissal it starts when `visible` turns false.
  Every non-Apple actual answers `false`; the iOS actual asks the façade and keeps the Compose
  component when the system has no glass to present or draw.
- `WeftGlassButton.kt` (`commonMain`) is the hook for `WeftButtonVariant.Glass`, with the label
  padding and the 44 pt floor beside it. `WeftGlassButton.ios.kt` reserves the label's box with a
  transparent `BasicText` twin and lays the façade's button over exactly that box; the three other
  actuals answer `false` and the caller draws its `WantedOutlinedButton`.
- `iosInterop/WeftGlassKit` is the Objective-C-visible Swift façade. `WeftGlassBar` owns the
  `UIGlassEffect` material, the destination views, their taps, and their accessibility elements, and
  exposes `hasGlass`, `resetItems`, `appendItemWithLabel:icon:isEnabled:`, and
  `updateSelectionWithIndex:tintColor:selectedTintColor:disabledTintColor:fontSize:bottomInset:`.
  `WeftGlassTopBarView` owns the same material for the data top bar and exposes `hasGlass`,
  `updateTextWithTitle:fontSize:topInset:titleColor:`, `updateLeadingWithIcon:label:isEnabled:`,
  `resetActions`, and `appendActionWithIcon:label:isEnabled:`; its geometry lives in the UIKit-free
  `WeftGlassTopBarMetrics` so `swift test` runs it on a macOS host.
  `WeftGlassSheetPresenter` presents a `UISheetPresentationController` page sheet around a controller
  Kotlin owns, sizes one custom detent from the content height Kotlin reports, reports a user
  dismissal through `presentationControllerDidDismiss`, and exposes the keyboard's overlap; its
  arithmetic lives in `WeftGlassSheetMetrics`.
  `WeftGlassButtonView` is a `UIButton` whose configuration is `UIButton.Configuration.glass()` on
  iOS 26, exposes `hasGlass` and `updateText:fontSize:enabled:titleColor:disabledColor:`, and never
  sizes itself — Compose reserves the box, and the padding, the 44 pt floor, and the Dynamic Type
  ceiling live in the UIKit-free `WeftGlassButtonMetrics`.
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
- A glass button floats over content and nowhere else: one or two controls over a map, a camera
  preview, or a media surface, never in a bar, inside a sheet, over another glass element, or in a
  list row. Apple reserves the material for a small control layer above content, and an overlay per
  scroll row would also re-place every frame. The button never sizes itself either: Compose's twin
  reserves the label's box, so the material cannot move the controls beside it.
- A sheet's content is a second composition. Re-provide the runtime with `WeftApp` and pass the
  content through a state, so a screen's recomposition reaches the sheet; do not read app-provided
  `CompositionLocal`s inside the sheet without a policy for re-providing them.
- The native sheet drops tap-outside dismissal on purpose. A `UISheetPresentationController` page
  sheet has no public tap-outside dismissal (UIKit owns the dimming view), so the grabber and a
  downward swipe are the only user dismissals and both must reach `onDismissRequest`. Do not reach
  for the dimming view's private gesture to put the scrim tap back: the decision is documented on
  `WeftBottomSheet` and in `docs/architecture/apple-interop.md`, and a screen that cannot lose
  tap-outside stays on the Compose sheet.
- The keyboard belongs to Compose inside a sheet. The presenter reports the overlap in points and
  never moves the nested scene, because the scene already receives Compose's IME insets and a second
  move would shift a focused field twice. Changing that needs device evidence that a field stayed
  put, not a guess from a simulator.
- Rolling the native sheet back is one line: make `WeftGlassSheet.ios.kt` return `false` before it
  asks the façade. Every iOS version then draws the Compose sheet again, and no app code changes.

## Verification

- `./gradlew :weft-designsystem:montage:check`
- `./gradlew :weft-designsystem:montage:compileKotlinIosArm64 :weft-designsystem:montage:compileKotlinIosSimulatorArm64`
- `swift test --package-path weft-designsystem/montage/iosInterop/WeftGlassKit`
- `swift build --package-path weft-designsystem/montage/iosInterop/WeftGlassKit --triple x86_64-apple-ios16.1-simulator --sdk "$(xcrun --sdk iphonesimulator --show-sdk-path)"` —
  the only check that compiles the UIKit sheet and glass views; `swift test` runs the UIKit-free
  metrics on the macOS host and never sees them.
- `./gradlew :weft-core:check`
- `./gradlew verifyWeftDesignSystemLayout`
