# feature-platform - the platform capability tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-platform` module only.

## Role

This module reports the capabilities that need credentials or a platform provider and demonstrates
the one that works without them. Login (`weft-login`, Supabase Auth PKCE), push (`weft-push`,
Firebase Cloud Messaging), and live activity (`weft-live`, a platform provider) are listed with what
each needs and whether the running app installed it; the demo does not ship those credentials, so the
page says so instead of faking a flow. The game-engine card renders the real `WeftGameEngine` contract of whichever engine the app
installed - Unity or Bevy, chosen on the `:feature-game-bevy` page: it creates a controller with
`rememberWeftGameController`, draws `WeftGameView`, reads the state flow, reports pause and resume,
and sends a bridge message that is queued until a platform player attaches.

## Entry points

- `PlatformDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 60`.
- `PlatformDemoScreen` - capability table, login/push/live status, game surface and controls.
- `PlatformDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core`, `run.thespot.weft:weft-login`, `run.thespot.weft:weft-push`,
`run.thespot.weft:weft-live`, and `run.thespot.weft:weft-game-unity`. The app installs one game
engine (Unity by default, Bevy from the `:feature-game-bevy` page); login, push, and live activity
stay uninstalled until an app supplies their configuration.

## Rules

- Contract presence is read with `getOrNull`, never `get`: a missing capability is a normal state on
  this page and must not throw during composition.
- Do not install login, push, or live activity here to make the page look complete.
- The game surface keeps a bounded height, and its controller is released by
  `rememberWeftGameController` when the screen leaves composition.
- Keep the `@Preview`; it renders the not-installed table because `DemoPreview` installs no capability.

## Verification

```sh
./gradlew -p demo :feature-platform:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
