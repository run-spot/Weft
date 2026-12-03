# feature-map - the map tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-map` module only.

## Role

This module proves the provider-neutral map contract with the Kakao leaf. It asks for a native app
key, hands it to `DemoSession`, and the app installs `KakaoMap` into its Weft runtime; the same screen
then renders `WeftMap` with a marker and a circle. The controls exercise `WeftMapState`: three camera
presets (Pangyo, Gangnam, Seoul Station) use `animateCamera`, and the zoom buttons use `zoomIn` and
`zoomOut`. A live readout reports the camera target, zoom, bearing, tilt, the moving flag, and the
last change source, so a reviewer can see that the provider accepted each command.

## Entry points

- `MapDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 30`.
- `MapDemoScreen` - key entry, provider state, map surface, camera controls, readout.
- `MapDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core` and on `run.thespot.weft:weft-kakaomap`. The app shell installs `KakaoMap`;
this module only supplies the key and reads `LocalWeft.current.getOrNull<MapPlugin>()`.

## Rules

- The key stays in memory. Never write it to a file, a log, or a test fixture.
- Do not install the provider here: the runtime belongs to the app, and a second install for the same
  plugin type fails by design.
- Map content (marker, circle) may use literal colours; UI chrome must use theme tokens.
- Keep the `@Preview`; a preview shows the key-entry state because no provider is installed.

## Verification

```sh
./gradlew -p demo :feature-map:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
