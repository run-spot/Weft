# feature-designsystem - the design-system tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-designsystem` module only.

## Role

This module proves that a Weft app can swap its design system at runtime. It lists the three
published leaves (Montage, Material 3, MIUIX) and writes the user's choice into `DemoSession`, which
makes the app rebuild its Weft runtime with that leaf's plugin. The same screen then showcases the
components every capability demo uses: the six text roles, the three button variants, a text field,
a switch, a card, a bottom sheet, a dialog, a snackbar, a divider, and the colour tokens. Nothing on
the page names a library component directly; all of it is `Weft*` API from `weft-core`.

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
