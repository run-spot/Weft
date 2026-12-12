# Weft documentation

## Product scope

- [Direction and delivery plan](direction.md)
- [Open questions](open-questions.md)

## Releases

Current release: `0.9.1` on `weft-bom:2026.12.11`. `0.9.1` is a patch release for two defects a
`0.9.0` consumer could hit: a Web app that rendered any Montage screen stayed blank
(`kotlin.js.JsException: wasmExports is not defined`, because the Compose Resources reader the
Montage leaf brought in was built against Compose 1.10), and a `WeftBottomSheet` lost whatever its
content held as soon as it closed, which also left Navigation 3 unable to present one. Both fixes
are additive — `WeftBottomSheet(stateKey=)` and `WeftNavHost(sceneStrategies=)` are defaulted
parameters and `WeftSheetSceneStrategy` is a new type — so a `0.9.0` caller compiles unchanged once
recompiled, with no removal, rename or signature change. The 0.4.4 → 0.5.0 guide below is still the
migration path for an app coming from `0.4.4` or earlier.

- [Changelog](../CHANGELOG.md)
- [Migrating from 0.4.4 to 0.5.0](migration/0.4.4-to-0.5.0.md)

## Architecture

- [Choosing a project shape](architecture/project-shapes.md)
- [Module layout](architecture/module-layout.md)
- [Apple SDK bridges and distribution](architecture/apple-interop.md)
- [KMP bridge library contract](architecture/bridge-library.md)
- [Bridge library modules](architecture/library-modules.md)
- [Map APIs and provider support](architecture/maps.md)
- [Navigation 3 and transition policy](architecture/navigation.md)
- [WebView capability and keyed pooling](architecture/webview.md)
- [Ads: AdMob, Desktop banner providers, and Web AdSense slots](architecture/ads.md)
- [Media: photo picker, camera, and image transforms](architecture/media.md)
- [Push notifications](architecture/push-notifications.md)
- [Billing and purchases](architecture/billing.md)
- [Biometrics and the platform secure store](architecture/biometrics.md)
- [Sharing and deep links](architecture/share.md)
- [Analytics and crash reporting](architecture/analytics.md)
- [Sensor capabilities](architecture/sensors.md)
- [Bluetooth capability](architecture/bluetooth.md)
- [Game engines](architecture/games.md)
- [Game screens: stage select, pause, result, and touch controls](architecture/game-screens.md)
- [Audio capability and module convention](architecture/audio.md)
- [Maven Central publishing](architecture/maven-central-publishing.md)
- [Backend choices and PKCE setup](architecture/backend.md)
- [Supabase login with Weft](architecture/login.md)
- [Application dependency policy](architecture/dependency-policy.md)
- [Toolchain version policy](architecture/toolchain-policy.md)

## Harness

- [Profiles, scaffold generator, and verification](harness.md)
- [App Builder plugin for Codex, Claude Code, and Gemini CLI](harness.md#app-builder-plugin)
