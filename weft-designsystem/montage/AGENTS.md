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
`iosInterop/`. The action sheet is the system's `UIAlertController` on every supported iOS version,
presented from the same package. Those are the only platform-native components in this leaf, and
every other platform and every earlier iOS version keeps the Compose component it had.

## The Web target's resource reader

Montage reads its Pretendard fonts and its vector icons through Compose Resources, and the reader
that comes with the Compose version montage-kmp was built against (1.10) copies fetched bytes with a
`@JsFun` body that dereferences `wasmExports.memory.buffer`. Kotlin 2.5.0's Web glue no longer defines
`wasmExports`, so that reader throws `kotlin.js.JsException: wasmExports is not defined` on the first
resource read and cancels the composition — the page stays blank and the theme never finishes. This
module therefore declares Compose Resources at the Weft Compose version (1.12) in
`wasmJsMain.dependencies`, whose reader copies inside the Kotlin/Wasm runtime; Gradle conflict
resolution then raises it above montage-kmp's request for every consumer. Do not remove that
declaration or downgrade `compose-runtime` below 1.12: `scripts/check_wasm_resource_reader.py` (run by
`scripts/verify.sh`) fails the build, because the failure it prevents is silent in Kotlin and only
shows up as an empty page in a browser.

## Entry points

- `MontageDesignSystem.kt` exposes the `MontageDesignSystem` plugin object, its
  `WeftDesignSystemConfig` (`darkTheme`), and the private implementation that renders plain and
  annotated text, buttons, text fields, switches, cards, top bars, dividers, surfaces, list rows
  (`WantedListCell`), chips (`WantedChip`), skeletons (`WantedSkeletonRectangle`), the empty-state
  view (`WantedFallbackView`), the bottom navigation (a 56 dp strip over
  `WantedBottomAppBarDefaults.windowInsets`, icons drawn with `rememberVectorPainter`, or the iOS
  glass bar, whose destination draws its `badge` as a 16 dp pill on the icon), the scaffold, the
  bottom sheet, the action sheet, the segmented control (`WeftNativeSegmentedControl`, the system's
  own on iOS 26), the dialog, the alert (`MontageAlertBody`), and the snackbar.
- The scaffold keeps the window safe area on its own container and hands the content each filled
  bar's measured height as padding on that side, so a top bar sits on the window's top edge over the
  status bar and a bottom bar on its bottom edge over the gesture bar, and content can run behind
  either. A side whose bar slot is empty keeps that side's inset on the container instead.
- The top bar spans the window's top edge and carries the status-bar inset inside its own material
  (`WantedTopAppBarDefaults.windowInsets`), the way the bottom bar carries the gesture-bar inset.
  Both top-bar paths share `MontageTopBarRow`, so the slot version and the data version differ only
  in where the controls come from. The data version also takes the screen's `subtitle`: the row
  stacks it under the title at `caption1Regular` in `labelAlternative`, one line with an ellipsis,
  and reserves `MontageTopBarHeightWithSubtitle` (64 dp) instead of `MontageTopBarHeight` (56 dp).
  The iOS glass bar reserves the same 64 points through
  `WeftGlassTopBarMetrics.barHeight(subtitle:)` and centres the two lines as one block; the two
  numbers move together, because a screen must leave its content the same room on every platform.
  The title and its subtitle are one accessibility element (the reader says "Title, subtitle"), and the
  subtitle label is decoration. A data control that carries a `WeftTopBarItem.menu` opens
  `MontageTopBarMenu` — a popup of the bar's own rows under the control — on a tap when it runs no
  action and on a long press when it runs one; the iOS glass bar hands the same rows to `UIMenu`.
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
- `WeftNativeSegmentedControl.kt` (`commonMain`) is a hook that carries no material: it answers
  `true` only on iOS 26 and newer, because that is the version whose system segmented control is
  drawn in the same glass language as the platform's other controls, and `false` on iOS 16 to 25,
  Android, Desktop and Web, which keep the Compose pill. `WeftNativeSegmentedControl.ios.kt` creates
  a `UISegmentedControl` directly, with no façade and no strong link, because its header carries no
  iOS 26 symbol; every other actual answers `false`. Both paths reserve
  `MontageSegmentedControlHeight` (32 dp) so the content under the control does not move when the
  system changes.
- `WeftNativeSlider.kt` (`commonMain`) declares the slider's system-control hook, with
  `MontageSlider.kt` beside it holding the Compose track (a 4 dp track, a 20 dp thumb, and the
  32 dp height both paths reserve). `WeftNativeSlider.ios.kt` creates a `UISlider` when the system is
  iOS 26 or newer; the three other actuals answer `false`. Like the segmented control this one is
  built in Kotlin rather than in the Swift façade: a continuous slider needs neither of the two iOS 26
  properties, so no iOS 26 stamp is referenced and the knob's glass is what the SDK paints on a
  recompile.
- `WeftNativeActionSheet.kt` (`commonMain`) declares the action sheet's hook, which is not a glass
  hook: it answers `true` on every iOS version and `false` on Android, Desktop and Web, and the iOS
  actual also answers `false` when the composition is not in a window yet. It receives the rows as
  `WeftActionSheetItem` values and converts the anchor from window pixels to points in that one
  place. `MontageActionSheetRows.kt` draws the Compose fallback: the same rows, 52 dp each, the
  actions in order, a divider, and the cancel row last.
- `iosInterop/WeftGlassKit` is the Objective-C-visible Swift façade. `WeftGlassBar` owns the
  native iOS 26 `UITabBar`, its items and its selection delegate, and
  exposes `hasGlass`, `heightWithBottomInset:`, `resetItems`,
  `appendItemWithLabel:icon:isEnabled:badge:`, `updateBadgeWithContainerColor:contentColor:`, and
  `updateSelectionWithIndex:tintColor:selectedTintColor:disabledTintColor:fontSize:bottomInset:`.
  Configure the native items, including badgeValue, before setItems. Reapplying a title or
  image immediately after attachment can shift the unselected labels on iOS 26. Preserve item
  identity across selection changes and update an icon only when its source changes.
  To check alignment, cold-launch with three labeled tabs, capture the first frame before any
  interaction, then select each tab. Check that each title stays centered under its icon and
  that all three titles share a baseline. The macOS metrics tests cannot exercise UIKit layout.
  Its geometry lives in the UIKit-free `WeftGlassBarMetrics`: on iOS 26 the material is the system's
  floating capsule (62 pt tall, 21 pt above the window edge, centred and narrowed to its
  destinations at a 21 pt minimum side inset, 4 pt inset around a 54 pt item), and
  `heightWithBottomInset:` reports the box Compose reserves so Kotlin holds no copy of those
  numbers. The Compose bar keeps its own 56 dp strip; the two heights differ on purpose.
  `WeftGlassTopBarView` owns the same material for the data top bar and exposes `hasGlass`,
  `updateTextWithTitle:fontSize:topInset:titleColor:`, `updateLeadingWithIcon:label:isEnabled:`,
  `resetActions`, `appendActionWithIcon:label:isEnabled:`,
  `appendMenuActionWithIcon:label:isEnabled:opensMenuOnTap:`, and
  `appendMenuRowForAction:label:isEnabled:isDestructive:isSelected:image:`; its geometry lives in the
  UIKit-free `WeftGlassTopBarMetrics` so `swift test` runs it on a macOS host.
  `WeftGlassSheetPresenter` presents a `UISheetPresentationController` page sheet around a controller
  Kotlin owns, sizes one custom detent from the content height Kotlin reports, reports a user
  dismissal through `presentationControllerDidDismiss`, and exposes the keyboard's overlap; its
  arithmetic lives in `WeftGlassSheetMetrics`.
  `WeftGlassButtonView` is a `UIButton` whose configuration is `UIButton.Configuration.glass()` on
  iOS 26, exposes `hasGlass` and `updateText:fontSize:enabled:titleColor:disabledColor:`, and never
  sizes itself — Compose reserves the box, and the padding, the 44 pt floor, and the Dynamic Type
  ceiling live in the UIKit-free `WeftGlassButtonMetrics`.
  `WeftActionSheetPresenter` presents `UIAlertController(.actionSheet)`: rows arrive one at a time
  (`resetActions`, then `appendActionWithLabel:destructive:isEnabled:`), `present` takes the title,
  the message, the cancel label, the anchor as four points plus a flag, and the controller to present
  from, and it reports a cancel or a tap outside once. `WeftActionSheetMetrics` holds the row height,
  the popover-versus-centred-sheet decision, and the anchor-to-source-rectangle arithmetic.
  `WeftAlertPresenter` presents `UIAlertController` in its `.alert` style on every supported iOS
  version, adds actions in order, sets `preferredAction` after them, stacks text fields, and
  reports each field's edit; its layout constants and rules live in `WeftAlertMetrics`, and the
  dismissal accounting it shares with the action sheet lives in `WeftAlertPresentation`.
- `MontageBottomSheet.kt` is the Compose sheet every non-glass platform draws: a scrim that fades
  with the drag, a sheet capped at `MontageBottomSheetMaxWidth` (640 dp) and centred on wide
  windows so Web and Desktop do not stretch it edge to edge, and a handle row that owns the
  downward drag-to-dismiss so scrolling content keeps its own gestures. The release threshold
  (`montageBottomSheetShouldDismiss`) and the width cap are pinned by `MontageBottomSheetTest`.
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
- A system control reaches the screen only through the version gate. The segmented control and the
  slider are built in `iosMain` because their headers carry no iOS 26 symbol; anything that needed
  `UISliderTrackConfiguration`, `UIGlassEffect`, or another iOS 26 type belongs in the Swift façade,
  which is the only place an availability check may live.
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
- The action sheet's rows are data, not a composable slot: `UIAlertAction` has a title, a style and
  an enabled flag and no image, so a `WeftActionSheetItem` that wanted an icon would be silently
  dropped on iOS. An action that needs a glyph belongs in a `WeftBottomSheet` built from list rows.
- A bar control's menu is a `UIMenu`, not a synthesised popover: the control is a `UIControl` whose
  `contextMenuInteraction(_:configurationForMenuAtLocation:)` returns the rows, with
  `isContextMenuInteractionEnabled` on and `showsMenuAsPrimaryAction` set only for an overflow whose
  tap is the menu. `UIMenuElement` carries `image`, `attributes` and `state`, so a `WeftMenuItem`
  keeps its icon, its destructive colour, and its check mark — unlike an action sheet row. Do not try
  to present a `UIMenu` from code at a point: UIKit presents it from a control, and the only
  programmatic trigger (`performPrimaryAction()`) is iOS 17.4 and newer.
- A cancel is not an action. The cancel row and a tap outside a popover both reach
  `onDismissRequest`, and the presenter's `didReportDismiss` flag makes that once; a chosen action
  reports only its own handler, and a screen closes the sheet by setting `visible = false`.
- Never synthesise a centre anchor on iPhone. An `anchor` the caller did not give means the system's
  centred sheet with its cancel row; a 1×1 rectangle in the middle of the screen only produces the
  narrow arrow-less popover with no visible cancel. It is used on iPad alone, where a popover is the
  only shape an action sheet has, and with an empty arrow direction set.
- The anchor crosses the bridge as numbers. Kotlin divides window pixels by the Compose density, and
  the presenter compares the result with the source view's own bounds; do not add a second
  conversion in Swift, which would move the arrow by the view's origin twice.

## Verification

- `./gradlew :weft-designsystem:montage:check`
- `./gradlew :weft-designsystem:montage:compileKotlinIosArm64 :weft-designsystem:montage:compileKotlinIosSimulatorArm64`
- `swift test --package-path weft-designsystem/montage/iosInterop/WeftGlassKit`
- `swift build --package-path weft-designsystem/montage/iosInterop/WeftGlassKit --triple x86_64-apple-ios16.1-simulator --sdk "$(xcrun --sdk iphonesimulator --show-sdk-path)"` —
  the only check that compiles the UIKit sheet and glass views; `swift test` runs the UIKit-free
  metrics on the macOS host and never sees them.
- `./gradlew :weft-core:check`
- `./gradlew verifyWeftDesignSystemLayout`
