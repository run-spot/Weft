# Weft documentation

## Product scope

- [Direction and delivery plan](direction.md)
- [Open questions](open-questions.md)

## Releases

Current release: `0.12.2` on `weft-bom:2026.12.19`. [Navigation](architecture/navigation.md)
adds an opt-in binding for embedded host back buttons and gesture events.

Previous patch release: `0.12.1` on `weft-bom:2026.12.18`. Montage fixes the initial alignment of
iOS 26 glass tab labels and adds drag-to-dismiss and a 640 dp width limit to Compose bottom sheets.

Previous minor release: `0.12.0` on `weft-bom:2026.12.16`. `0.12.0` is a minor release on top of `0.11.0`:
a screen's wait becomes a designed state and a Rive animation becomes a capability. `:weft-core`
schedules loaded work inside a frame budget (`WeftFrameBudget`), models every wait as one
`WeftScreenState` a leaf draws through `WeftScreenStateHost`, and measures the result with
`WeftPerfReport`; it also ships `WeftIcons`, 37 stroked vectors an app needs no icon dependency for.
The new `:weft-rive` leaf plays a `.riv` document from one Compose contract on Android, iOS, and the
browser, with Desktop reporting `Unsupported` - see [Rive](architecture/rive.md). The
design-system contract grows to 31 members (`reduceMotion`, `loadingOverlay`, and the icon overload
of `stateView`), with skeletons and indeterminate indicators holding still under reduced motion.

Previous minor release: `0.11.0` on `weft-bom:2026.12.15`. `0.11.0` is a minor release on top of `0.10.1`:
`:weft-game:bevy` now runs the Bevy scene on iOS, not just Android. `iosMain` hosts an `MTKView`,
hands its `UIView` to the Rust crate through a new C ABI bound with cinterop, and the crate presents
into the view's `CAMetalLayer` through wgpu's Metal backend — the iOS counterpart of the
`ANativeWindow`/Vulkan path. `runtime/scripts/build-ios.sh` and
`./gradlew :weft-game:bevy:buildBevyRustIos` build `weft_bevy_runtime.xcframework`, which the app
links; the published leaf still ships no engine binary, so a Maven consumer needs no Rust toolchain.
Desktop JVM and Web keep reporting `WeftGameState.Unsupported`. See
[Game engines](architecture/games.md) for the C ABI and the app-side link.

Previous patch release: `0.10.1` on `weft-bom:2026.12.14`. `WeftGlassBar` on iOS 26+ delegates
directly to native `UITabBar` for the gliding Liquid Glass selection lens, all Montage UIKit views
sync `overrideUserInterfaceStyle` with `WeftTheme.isDark`, `MontageDesignSystem` uses Montage surface
tokens for the Compose segmented control and a translucent scrim for `WeftBottomSheet`,
`demo/iosApp` bundles `compose-resources/` for Xcode-less simulator builds (guarded by
`scripts/check_ios_simulator_resources.py`), and scaffolded Android manifests include `NoActionBar`.

Previous minor release: `0.10.0` on `weft-bom:2026.12.13`. `0.10.0` is a minor release in three parts.
Audio becomes a capability: `:weft-core` defines `WeftAudioEngine` and its bus/cue/parameter model,
and the new `:weft-audio:system` leaf implements it on Android with framework APIs only, reporting
`WeftAudioState.Unavailable` on iOS, Desktop, and Web rather than a silent stub
([Audio capability](architecture/audio.md)). `weft-game` gains the screens every game writes alone —
stage select, pause and result overlays, analog touch controls — in
[Game screens](architecture/game-screens.md). And a scaffolded app starts with CI: `.github/workflows/verify.yml`
runs the three verify gates plus one compile check, a Compose Resources guard keeps a Web build on
the 1.12+ reader, and pull requests compile the Apple sources. Everything is additive — no type is
removed or renamed — so a `0.9.1` caller compiles unchanged. The 0.4.4 → 0.5.0 guide below is still
the migration path for an app coming from `0.4.4` or earlier.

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
- [Rive animation: the module, its SwiftPM facade, and the Web DOM canvas](architecture/rive.md)
- [Maven Central publishing](architecture/maven-central-publishing.md)
- [Backend choices and PKCE setup](architecture/backend.md)
- [Supabase login with Weft](architecture/login.md)
- [Application dependency policy](architecture/dependency-policy.md)
- [Toolchain version policy](architecture/toolchain-policy.md)

## Harness

- [Profiles, scaffold generator, and verification](harness.md)
- [App Builder plugin for Codex, Claude Code, and Gemini CLI](harness.md#app-builder-plugin)
