# demo-core - the demo contract

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:demo-core` module only.

## Role

`demo-core` is the shared contract of the demo app. It owns `WeftDemoEntry`, the interface every
capability tour implements, and the app-level state that has to outlive a single screen: the
installed design system (`DemoSession`), the Kakao native app key, the map error slot, and the
snackbar. It also owns the two navigation routes (`DemoCatalogRoute`, `DemoDetailRoute`) and the
shared screen frame (`DemoPage`, `DemoCard`, `DemoValueRow`, `DemoPill`, `DemoStatusRow`) so the
feature modules do not each reinvent a top bar or a status pill. `DemoDesignSystem` maps each
published design-system leaf to the plugin object the app installs.

## Entry points

- `WeftDemoEntry` - `id`, `title`, `subtitle`, `badge`, `order`, and `@Composable Content(onBack)`.
- `DemoSession` - Koin `@Single`; design system selection, Kakao key lifecycle, snackbar.
- `DemoDesignSystem` - `montage`, `material3`, `miuix`, each with its `WeftPlugin` object.
- `DemoCatalogRoute` / `DemoDetailRoute` - the app's two `NavKey` routes.
- `DemoPage`, `DemoCard`, `DemoPill`, `DemoTone`, `DemoValueRow`, `DemoStatusRow` - shared UI.
- `DemoPreview` - the `@Preview` runtime wrapper.

## Dependencies

`demo-core` depends on `weft-core`, `weft-navigation`, and the three design-system leaves, and
exposes them with `api` so a feature module compiles against `WeftText`, `NavKey`, and Koin
annotations through one dependency. It depends on no `:feature-*` module and on no platform entry
point; the dependency arrow always points from a feature into this module.

## Rules

- Keep `WeftDemoEntry` free of Koin and platform types: it is the one contract the shell and every
  feature share.
- `DemoSession` is the only app-level mutable state. A screen that needs to change something the app
  frame owns (design system, map provider, snackbar) goes through it rather than holding its own
  copy.
- Shared UI respects the design-system tokens; do not hard-code colours except for map content.
- Every composable here keeps a `@Preview` that renders through `DemoPreview`.

## Verification

```sh
./gradlew -p demo :demo-core:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```

A change to the contract also compiles every feature module, so run the `:composeApp:check` line
before reporting the work.
