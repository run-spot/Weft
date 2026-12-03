# feature-navigation - the navigation tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-navigation` module only.

## Role

This module proves `weft-navigation` (Navigation 3) with the app's real back stack. It receives the
same `WeftNavController` the app attached to `WeftNavHost`, shows the current depth and route, and
offers three commands: push this demo again, pop the top entry, and reset to the catalog. The depth
is read after each command because the controller exposes it as a function, not as state; the current
route is observable and drives recomposition. The explanatory card records how the host is wired: one
app-owned `WeftNavEntry` with two routes, and one entry per feature collected with
`koin.getAll<WeftDemoEntry>()`.

## Entry points

- `NavigationDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 40`.
- `NavigationDemoScreen` - back-stack readout and commands.
- `NavigationDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` for the contract, the frame, `DemoCatalogRoute`, and `DemoDetailRoute`. The
controller comes from Koin, so this module never creates a back stack of its own and never renders a
second `WeftNavHost`.

## Rules

- Push `DemoDetailRoute(id)`; never invent a route the app's serializer configuration does not
  register.
- Keep the module free of a navigation host: the app renders the only one.
- Refresh the displayed depth after every command so the readout matches the host.
- Keep the `@Preview`; it uses a detached controller, which is why every command is a no-op there.

## Verification

```sh
./gradlew -p demo :feature-navigation:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
