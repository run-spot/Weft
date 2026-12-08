# demo-core - the demo contract

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:demo-core` module only.

## Role

`demo-core` is the shared contract of the demo app. It owns `WeftDemoEntry`, the interface every
capability tour implements, and the app-level state that has to outlive a single screen: the
installed design system, game engine and map provider (`DemoSession`), the map provider choice and
its key, the map error slot, and the snackbar. It also owns the two navigation routes
(`DemoCatalogRoute`, `DemoDetailRoute`) and the shared screen frame (`DemoPage` with its optional
fixed viewport, `DemoCard`, `DemoValueRow`, `DemoPill`, `DemoStatusRow`) so the feature modules do
not each reinvent a top bar or a status pill. `DemoDesignSystem`, `DemoGameEngine` and
`DemoMapProvider` map each published leaf to the plugin object the app installs.

## Entry points

- `WeftDemoEntry` - `id`, `title`, `subtitle`, `badge`, `order`, and `@Composable Content(onBack)`.
- `DemoSession` - Koin `@Single`; design-system, engine and map-provider selection, the map key
  lifecycle, the snackbar.
- `DemoDesignSystem` / `DemoGameEngine` / `DemoMapProvider` - each published leaf with the installer
  the app runs.
- `DemoCatalogRoute` / `DemoDetailRoute` - the app's two `NavKey` routes.
- `DemoPage`, `DemoCard`, `DemoPill`, `DemoTone`, `DemoValueRow`, `DemoStatusRow`, `DemoBackButton` -
  shared UI.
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
  never scrolls away and never eats the panel's scroll gesture.
- `DemoPage`'s `bottomBar` slot is for the action the screen exists for. A screen passes one when its
  main action would otherwise sit in the scrolling panel; the bar keeps the action on screen, and a
  screen with a viewport gives the bar the panel's height rather than the surface's.
- Shared UI respects the design-system tokens; do not hard-code colours except for map content.
- Every composable here keeps a `@Preview` that renders through `DemoPreview`.

## Verification

```sh
./gradlew -p demo :demo-core:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```

A change to the contract also compiles every feature module, so run the `:composeApp:check` line
before reporting the work.
