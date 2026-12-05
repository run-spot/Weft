# feature-game-bevy - the Bevy engine tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-game-bevy` module only.

## Role

The module demonstrates `run.thespot.weft:weft-game-bevy` end to end. The demo app installs one game
engine per runtime, so the page carries the engine switch between the two published leaves
(`DemoGameEngine`) and rebuilds the app runtime when the visitor picks another one. With Bevy
installed, the page renders the real `WeftGameView` against the native scene and draws the
SPEED/COLOR/PING HUD above it: the three messages the bundled cube scene answers, the live FPS the
runtime reports, and the last message the scene sent back. On a target without a Bevy runtime the
same page shows the `Unsupported` reason instead of a blank surface.

## Entry points

- `GameBevyDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 61`.
- `GameBevyDemoScreen` - installed-engine status, the engine switch, and the scene with its HUD.
- `GameBevyDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` (the entry contract, `DemoSession`, `DemoGameEngine`, the shared frame) and
`run.thespot.weft:weft-game-bevy`. The engine is installed by the app runtime from
`DemoSession.gameEngine`, not from this module; the other engine leaf, `weft-game-unity`, reaches
this page only through `:demo-core`'s switcher.

## Rules

- Do not install an engine here. The page reads `LocalWeft.current.getOrNull<WeftGameEngine>()` and
  explains what it found, because a second installation would fail the runtime's duplicate check.
- Re-state the route after a switch. Rebuilding the runtime recreates the navigation host, so the
  page calls `controller.replaceAll(DemoDetailRoute("game-bevy"))` to stay on itself.
- `BevyRuntime` may be empty: read `frameStats`, `engineVersion`, and `loadError` as state, and show
  `—` before the first frame rather than inventing numbers.
- The surface keeps a bounded height and the controller is released by
  `rememberWeftGameController`; the HUD is Weft UI inside the `WeftGameView` overlay, never a
  platform view of its own.
- Keep the `@Preview`; `DemoPreview` installs no engine, so the preview must survive a missing
  `WeftGameEngine` (it does, through `getOrNull`).

## Verification

```sh
./gradlew -p demo :feature-game-bevy:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
./gradlew -p demo :androidApp:assembleDebug
```
