# composeApp - the demo shell

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:composeApp` module only.

## Role

`composeApp` is the demo app shared by all three entry points. It owns the Koin module list, the
Weft runtime, the app scaffold with its snackbar host, and the only navigation host. Its catalog
lists every `WeftDemoEntry` that Koin collected, sorted by `order`, and tapping a card pushes
`DemoDetailRoute(id)`; `DemoHostNavEntry` resolves that id from the injected list and calls the
feature's `Content(onBack = { controller.pop() })`. The runtime installs the selected design system,
the selected game engine, the selected map provider once a key exists, and both sensors, and it is
rebuilt with `remember(designSystem, gameEngine, mapProvider, mapKey)` when one of those choices
changes.

## Entry points

- `WeftDemoApp` - `KoinApplication`, runtime, scaffold, navigation host.
- `DemoAppKoinModule` - `@Module @ComponentScan @Configuration` for the app-owned definitions.
- `DemoNavigator` - `@Single(binds = [WeftNavController::class])`.
- `DemoHostNavEntry` - `@Factory(binds = [WeftNavEntry::class])`, the catalog and detail routes.
- `DemoCatalogScreen`, `MissingDemoScreen` - the list (with the installed design system, engine and
  map provider) and its not-registered fallback.
- `WeftDemoApp` is also the exported iOS framework entry (`WeftDemo`).
- `src/wasmJsMain/kotlin/.../main.kt` - the browser entry: `ComposeViewport` attaches `WeftDemoApp`
  to `compose-root` in `src/wasmJsMain/resources/index.html`.

## Targets

Android, iOS (`iosArm64`, `iosSimulatorArm64`), and Web (`wasmJs`). The Web target declares a browser
environment because `:composeApp:wasmJsBrowserDistribution` is the folder a GitHub Pages deployment
would publish; no workflow in this repository deploys it yet, so that folder is built and uploaded by
hand. Its Node.js, Yarn, and Binaryen downloads come from `demo/settings.gradle.kts`.

## Dependencies

Depends on `:demo-core` and on every `:feature-*` module, plus the sensor plugins it installs
(`weft-gps`, `weft-bluetooth`). The map leaves and both game engines reach the shell through
`:demo-core`'s `api` dependencies. `:androidApp` and `:iosApp` depend on this module and nothing else
of the demo.

## Rules

- A feature module's Koin module must be listed in `WeftDemoApp`'s `modules(...)`; that list is the
  only place a demo becomes visible.
- Do not wrap `WeftNavHost` in `key(weft)`: rebuilding the runtime must keep the back stack, which is
  what makes an engine or map-provider switch observable on the current screen.
- `Weft { install(...) }` here carries `WEFT_ALLOW_MANUAL_WEFT_INSTALL` with its reason: the runtime
  is configuration (runtime design-system, engine and map-provider choices), not feature wiring.
- Keep the runtime free of plugins the demo cannot configure; login, push, and live activity stay
  uninstalled.
- Every composable keeps an `@Preview`; previews do not create the Koin graph.

## Verification

```sh
./gradlew -p demo :composeApp:check
./gradlew -p demo :androidApp:assembleDebug
./gradlew -p demo :composeApp:wasmJsBrowserDistribution
```
