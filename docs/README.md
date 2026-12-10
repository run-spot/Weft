# Weft documentation

## Product scope

- [Direction and delivery plan](direction.md)
- [Open questions](open-questions.md)

## Releases

Current release: `0.8.0` on `weft-bom:2026.12.9`. `0.8.0` is a minor release: it adds a top bar
menu (`WeftMenuItem`, a `menu` on `WeftTopBarItem`), a destination badge (`WeftNavItem.badge`), and a
segmented control (`WeftSegmentedControl`) next to the existing APIs, and it widens the
`WeftTopBarItem` constructor so its `onClick` is nullable, with no removal, rename or signature
change, so a 0.7.x caller keeps compiling. The slider (`WeftSlider`) follows in `0.9.0`, and the
0.4.4 → 0.5.0 guide below is still the migration path for an app coming from `0.4.4` or earlier.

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
- [Maven Central publishing](architecture/maven-central-publishing.md)
- [Backend choices and PKCE setup](architecture/backend.md)
- [Supabase login with Weft](architecture/login.md)
- [Application dependency policy](architecture/dependency-policy.md)
- [Toolchain version policy](architecture/toolchain-policy.md)

## Harness

- [Profiles, scaffold generator, and verification](harness.md)
- [App Builder plugin for Codex, Claude Code, and Gemini CLI](harness.md#app-builder-plugin)
