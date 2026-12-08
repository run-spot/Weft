# demo-core - the demo contract

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:demo-core` module only.

## Role

`demo-core` is the shared contract of the demo app. It owns `WeftDemoEntry`, the interface every
capability tour implements, and the app-level state that has to outlive a single screen: the
installed design system, game engine and map provider (`DemoSession`), the map provider choice and
its key, the map error slot, and the snackbar. It also owns the two navigation routes
(`DemoCatalogRoute`, `DemoDetailRoute`) and the shared screen frame (`DemoPage` with its optional
fixed viewport and action bar, `DemoCard` with its folded details, `DemoValueRow`, `DemoPill`,
`DemoStatusRow`, `DemoSection` with the edge-to-edge block the design system's own components are
drawn in and `DemoInset` for a page's own cards and controls) and the shared controls
(`DemoOptionRow`, `DemoSwatchRow`, `DemoTextField`, `DemoSwitchRow`, `DemoEmptyState`,
`DemoDestructiveDialog`, plus the `formatBytes`/`formatPixels`
number formats and `formatClockUtc`) so the feature modules do not each reinvent a top bar, a status
pill, or an option row. `DemoDesignSystem`, `DemoGameEngine` and `DemoMapProvider` map
each published leaf to the plugin object the app installs.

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
- `DemoOptionRow`, `DemoSwatchRow`, `DemoTextField`, `DemoSwitchRow`, `DemoEmptyState`,
  `DemoDestructiveDialog` - shared controls: a labelled exclusive choice, a labelled colour row, a
  labelled field with its error, a setting row the whole row toggles, an empty list whose action is a
  button or nothing at all, and the confirmation a step that cannot be undone asks first.
- `formatBytes`, `formatPixels`, `formatClockUtc` - the number and clock formats the value rows print.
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
- `DemoPage`'s `viewport` slot is for a native surface. A screen passes one when it hosts a map, a web
  view, or a 3D scene; the viewport keeps a share of the height and does not scroll, so the surface
  never scrolls away and never eats the panel's scroll gesture. A surface that is the page itself
  passes a larger `viewportShare` (the map keeps 52%), and a screen with nothing to draw there keeps a
  placeholder of the same share so installing the capability does not jump the page.
- `DemoPage`'s `bottomBar` slot is for the action the screen exists for. A screen passes one when its
  main action would otherwise sit in the scrolling panel; the bar keeps the action on screen, and a
  screen with a viewport gives the bar the panel's height rather than the surface's.
- Shared UI respects the design-system tokens; do not hard-code colours except for map content.
- A step that cannot be undone asks through `DemoDestructiveDialog` first, with a body that says what
  is lost.
- A choice is `DemoOptionRow`: the selection is the Primary fill and the `selected` semantics, never a
  `(selected)` suffix that changes the button's width when it is picked. A colour is
  `DemoSwatchRow`, which gives each chip the role and the name a bare box does not have.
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
