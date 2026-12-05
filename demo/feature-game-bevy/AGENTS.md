# feature-game-bevy - the Bevy engine tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-game-bevy` module only.

## Role

The module demonstrates `run.thespot.weft:weft-game-bevy` end to end. The demo app installs one game
engine per runtime, so the page carries the engine switch between the two published leaves
(`DemoGameEngine`) and rebuilds the app runtime when the visitor picks another one. With Bevy
installed, the native scene takes the page's fixed viewport and only an fps/state badge sits above
it; the SPEED/COLOR/PING controls, the pause and resume buttons, and the message log live in the
panel beside the scene. On a target without a Bevy runtime the same page shows the `Unsupported`
reason instead of a blank surface.

## Entry points

- `GameBevyDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 61`.
- `GameBevyDemoScreen` - installed-engine status, the engine switch, and the scene viewport with its
  controls panel.
- `GameBevyDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` (the entry contract, `DemoSession`, `DemoGameEngine`, the shared frame) and
`run.thespot.weft:weft-game-bevy`. The engine is installed by the app runtime from
`DemoSession.gameEngine`, not from this module; the other engine leaf, `weft-game-unity`, reaches
this page only through `:demo-core`'s switcher.

## Rules

- Do not install an engine here. The page reads `LocalWeft.current.getOrNull<WeftGameEngine>()` and
  explains what it found, because a second installation would fail the runtime's duplicate check.
- Do not reset the back stack after a switch. The theme does not change, so the navigation host
  survives the runtime rebuild and the page stays on its own route; a `replaceAll` here would leave
  the stack at depth one and kill both the top bar's Back and the system back gesture.
- `BevyRuntime` may be empty: read `frameStats`, `engineVersion`, and `loadError` in the small
  composables that show them, so the twice-a-second frame report repaints the badge rather than the
  page.
- The surface fills the page's viewport; `rememberWeftGameController` releases it. The badge is Weft
  UI inside the `WeftGameView` overlay, never a platform view of its own, and the controls stay in
  the panel - an overlay large enough to hold them hides most of the scene.
- The five SPEED labels sit in two weighted rows: one row of five buttons clips `0.5x` to `…` on a
  narrow phone.
- Keep the `@Preview`; `DemoPreview` installs no engine, so the preview must survive a missing
  `WeftGameEngine` - and therefore no controller.

## Verification

```sh
./gradlew -p demo :feature-game-bevy:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
./gradlew -p demo :androidApp:assembleDebug
```
