# feature-designsystem - the design-system tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-designsystem` module only.

## Role

This module proves that a Weft app can swap its design system at runtime. It lists the three
published leaves (Montage, Material 3, MIUIX) and writes the user's choice into `DemoSession`, which
makes the app rebuild its Weft runtime with that leaf's plugin. The same screen then showcases the
components every capability demo uses, and it is the catalog's one place to see a component on its
own: the six text roles and the colour tokens; the button variants including the floating
`WeftButtonVariant.Glass` control; a text field, a switch, a segmented control and a slider; a
`WeftListItem` row set, `WeftChip`s, `WeftSkeleton`, `WeftStateView`, the `WeftTextRole.Amount`
figure and its annotated string; the overlays — persistent sheet and bottom navigation, bottom
sheet, slot dialog, action sheet, alert and confirm alert, snackbar, divider; and, in the top bar,
the bar's overflow menu. Nothing on the page names a library component directly; all of it is
`Weft*` API from `weft-core`.

The tour is also the demo's evidence for the iOS 26 presentations: `WeftTopBar` (every screen),
`WeftBottomNavigation`, `WeftButtonVariant.Glass`, `WeftBottomSheet`, `WeftActionSheet`,
`WeftAlertDialog`/`WeftConfirmDialog`, `WeftSegmentedControl` and (from `0.9.0`) `WeftSlider` are
the same `Weft*` calls on every platform, and Montage swaps in the system's own control where the
platform has one (see `docs/architecture/apple-interop.md`).

## Entry points

- `DesignSystemDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 10`.
- `DesignSystemDemoScreen` - the tour, drawn inside `DemoPage`.
- `DesignSystemDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` only. The design-system leaves arrive through `demo-core`'s `api`
dependencies and are installed by the app, not by this module; this module reads the installed
system with `LocalWeft.current.get<WeftDesignSystem>()`.

## Rules

- Never install a design system from this module: the app owns the runtime and installs exactly one.
- The switcher changes `DemoSession.designSystem` and nothing else. Do not rebuild the navigation
  host or reset the back stack when the theme changes: a switch either keeps the screen or lets a
  recreated host start at the catalog, and both keep Back working.
- Showcase components with real state (field text, switch value) so a preview and a device behave
  the same way.
- Keep the `@Preview` that renders through `DemoPreview`.

## Verification

```sh
./gradlew -p demo :feature-designsystem:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
