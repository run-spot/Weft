# demo-core - the demo contract

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:demo-core` module only.

## Role

`demo-core` is the shared contract of the demo app. It owns `WeftDemoEntry`, the interface every
capability tour implements, and the app-level state that has to outlive a single screen: the
installed design system, game engine and map provider (`DemoSession`), the map provider choice and
its key, the map error slot, and the snackbar. It also owns the two navigation routes
(`DemoCatalogRoute`, `DemoDetailRoute`) and the shared screen frames (`DemoPage` with its optional
fixed viewport and action bar, `DemoSurfacePage` for a screen whose surface is the page and whose
controls are a persistent sheet over it, `DemoCard` with its folded details, `DemoValueRow`, `DemoPill`,
`DemoStatusRow`, `DemoSection` with the edge-to-edge block the design system's own components are
drawn in and `DemoInset` for a page's own cards and controls) and the shared controls
(`DemoChipRow` for a labelled row of `WeftChip`s, `DemoSwatchRow`, `DemoTextField`, `DemoSwitchRow`,
`DemoEmptyState`, `DemoDestructiveDialog`, plus the `formatBytes`/`formatPixels` number formats and
`formatClockUtc`) so the feature modules do not each reinvent a top bar, a status pill, or a chip
row. A control here arranges a `Weft*` component; it never draws its own chip, row, or switch.
`DemoDesignSystem`, `DemoGameEngine` and `DemoMapProvider` map each published leaf to the plugin
object the app installs.

## Entry points

- `WeftDemoEntry` - `id`, `title`, `subtitle`, `badge`, `order`, and `@Composable Content(onBack)`.
- `DemoSession` - Koin `@Single`; design-system, engine and map-provider selection, the map key
  lifecycle, the snackbar.
- `DemoDesignSystem` / `DemoGameEngine` / `DemoMapProvider` - each published leaf with the installer
  the app runs.
- `DemoCatalogRoute` / `DemoDetailRoute` - the app's two `NavKey` routes.
- `DemoPage`, `DemoCard`, `DemoPill`, `DemoTone`, `DemoValueRow`, `DemoStatusRow`, `DemoBackButton`,
  `DemoSection`, `DemoInset`, `DemoPageInset` - shared UI. `DemoSection` is the edge-to-edge block the
  design system's own rows, chips and bars are drawn in: a page that uses it passes
  `contentInset = 0.dp` and keeps its cards in `DemoInset`. `DemoValueRow(amount = true)` prints a
  price or a count in `WeftTextRole.Amount`.
- `DemoIcons` - the three 24 dp vectors the demo hands to `WeftBottomNavigation`, because Weft ships
  no icon set and a `WeftNavItem` takes an `ImageVector` the app owns.
- `DemoSurfacePage` - the frame for a screen whose surface is the page: `title`, `onBack`,
  `sheetExpanded` / `onSheetExpandedChange`, `peekHeight` (96 dp by default, and it includes the
  gesture-bar inset), a `surface` that fills the body and a `sheet` that `WeftPersistentSheet` draws
  over it. `DemoPage` stays the frame for a screen whose scrolling panel is the work.
- `DemoChipRow`, `DemoSwatchRow`, `DemoTextField`, `DemoSwitchRow`, `DemoEmptyState`,
  `DemoDestructiveDialog` - shared controls: a labelled exclusive choice drawn as `WeftChip`s, a
  labelled colour row, a labelled field with its error, a setting row the whole row toggles, an empty
  list whose action is a button or nothing at all, and the confirmation a step that cannot be undone
  asks first.
- `formatBytes`, `formatPixels`, `formatClockUtc` - the number and clock formats the value rows print.
- `DemoMediaStore` - the media tour's app-level state: the last `MaxImages` `WeftPickedImage` values
  newest first, their `totalBytes`, and `clear()`; memory only.
- `DemoMediaExport` - `rememberDemoMediaExporter()`, the platform file writer the media page exports
  the kept bytes through, and `WeftPickedImage.exportFileName(position)`. Android writes into the
  app's external files directory, iOS into `Documents/media-export`, the browser build reports that
  it has no app files.
- `DemoPreview` - the `@Preview` runtime wrapper.

## Dependencies

`demo-core` depends on `weft-core`, `weft-navigation`, the three design-system leaves, both map
leaves and both game engines, and exposes them with `api` so a feature module compiles against
`WeftText`, `NavKey`, and Koin annotations through one dependency. It depends on no `:feature-*`
module and on no platform entry point; the dependency arrow always points from a feature into this
module.

## Rules

- Keep `WeftDemoEntry` free of Koin and platform types: it is the one contract the shell and every
  feature share.
- `DemoSession` is the only app-level mutable state. A screen that needs to change something the app
  frame owns (design system, engine, map provider, snackbar) goes through it rather than holding its
  own copy.
- `DemoPage`'s `viewport` slot is for a native surface beside a scrolling panel. A screen passes one
  when it hosts a web view or a 3D scene next to the panel; the viewport keeps a share of the height
  and does not scroll, so the surface never scrolls away and never eats the panel's scroll gesture.
  A surface that is the page itself - the map, the game scene - is not a `viewport` slot any more: it
  is `DemoSurfacePage`, whose surface fills the body under the top bar and whose controls are a
  `WeftPersistentSheet` on the bottom edge. Either way a screen with nothing to draw there keeps a
  placeholder of the same size, so installing the capability does not jump the page.
- `DemoPage`'s `bottomBar` slot is for the action the screen exists for. A screen passes one when its
  main action would otherwise sit in the scrolling panel; the bar keeps the action on screen, and a
  screen with a viewport gives the bar the panel's height rather than the surface's.
- Shared UI respects the design-system tokens; do not hard-code colours except for map content.
- A step that cannot be undone asks through `DemoDestructiveDialog` first, with a body that says what
  is lost.
- A choice is a `WeftChip` row (`DemoChipRow`): `selected` is both the fill and the accessibility
  state, so a screen passes no colour, role, or `(selected)` suffix of its own, and an action that
  submits or navigates is a `WeftButton`, never a chip. A colour is `DemoSwatchRow`, which gives each
  swatch the role and the name a bare box does not have — Weft has no swatch component.
- A card's `caption` is one sentence; the explanation a reader asks for only once goes in `details`,
  behind the card's own `Show details` row.
- An empty state in a page that already pins its action bar is the text-only `DemoEmptyState`, so the
  same command does not get two buttons.
- A field keeps its label above it (`DemoTextField`), so a filled field still says what it is, and its
  error stays under that field instead of collecting at the bottom of the card.
- A value row prints numbers through `formatBytes`/`formatPixels`, so a column of readouts shares one
  right edge and one number shape.
- Every composable here keeps a `@Preview` that renders through `DemoPreview`.

## Verification

```sh
./gradlew -p demo :demo-core:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```

A change to the contract also compiles every feature module, so run the `:composeApp:check` line
before reporting the work.
