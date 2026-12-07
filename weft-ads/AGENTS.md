# `:weft-ads` Library

## Role

`weft-ads` shows ads in a Weft app with a common Compose surface and one vendor adapter per platform.
It is published as `run.thespot.weft:weft-ads` and covers AdMob banner, interstitial, and rewarded
formats on Android (`play-services-ads`) and iOS (`GoogleMobileAds` through SwiftPM import), an
application-supplied Desktop banner provider, and an AdSense or HTML slot provider on the browser
build. Desktop and Web never pretend to have a mobile ad network: they expose an extension point and
draw an empty slot when the app installs none.

The module owns the shared lifecycle, not the ad account. An application supplies its AdMob app ID
and per-placement ad unit IDs from its own configuration; this library hard-codes neither, and the
only literal unit IDs it ships are Google's documented sample IDs for previews and tests.

The module contributes no `WeftPlugin`: an ad placement is a UI surface with an app-supplied ID, not
a process-wide capability, exactly as `:weft-webview` owns a surface without a plugin.

## Entry points

- `WeftAdRequest.kt` — `WeftAdRequest`, `WeftAdSize` (`Banner`, `LargeBanner`,
  `MediumRectangle`), and `WeftAdTestUnitIds`, Google's documented sample placements.
- `WeftAdState.kt` — `WeftAdLoadState`, `WeftAdBannerState` with its `loadState` flow, and
  `WeftFullScreenAdState`/`WeftAdPhase` for full-screen placements.
- `WeftAdEvent.kt` — `WeftAdEvent` (`Loaded`, `Failed`, `Impression`, `Clicked`, `Opened`, `Closed`,
  `Rewarded`) and `WeftAdReward` for analytics and post-view product rules.
- `WeftAdFailure.kt` — `WeftAdFailure`, `WeftAdFailureReason`, `WeftAdException`, and the shared
  vendor-code mapping.
- `WeftAdBanner.kt` — the `@Composable WeftAdBanner(state, modifier, onEvent)` and
  `rememberWeftAdBannerState(request)`, plus the preview placeholder.
- `WeftFullScreenAds.kt` — `WeftFullScreenAdController`, `WeftRewardedAdController`, and
  `rememberWeftInterstitialAdController` / `rememberWeftRewardedAdController`.
- `androidMain` — `initializeWeftAds(context)`, the `AdView` banner host, and the
  `InterstitialAd`/`RewardedAd` controllers.
- `iosMain` — `initializeWeftAds()`, the `GADBannerView` host behind `UIKitView`, and the
  `GADInterstitialAd`/`GADRewardedAd` controllers with `GADFullScreenContentDelegate`.
- `jvmMain` — `DesktopAdBannerProvider`, `DesktopAdBanner`, `LocalDesktopAdBannerProvider`, and
  `LocalDesktopAdClickHandler`.
- `wasmJsMain` — `AdSenseSlotProvider`, `AdSenseSlot.Unit`/`AdSenseSlot.Html`, and
  `LocalAdSenseSlotProvider`.

## Dependencies and hierarchy

This leaf depends on `:weft-core` for the Compose dependencies it already exposes, and adds Compose
runtime, ui, foundation, and the tooling-preview annotation; `kotlinx-coroutines-core` is an `api`
dependency because the public controllers expose `StateFlow` and `Flow`. Android adds
`com.google.android.gms:play-services-ads`; iOS declares the Google Mobile Ads Swift Package
(`13.13.0`) as a SwiftPM import and imports its Objective-C classes into Kotlin. No other Weft leaf
depends on this module. It sits under [the repository guide](../AGENTS.md) and is aligned by
`:weft-bom` in the coordinated release.

## Platform boundaries

- `androidMain` — `AndroidView` around `AdView`, `MobileAds.initialize`, and
  `InterstitialAd.load`/`RewardedAd.load`; the Activity a full-screen ad needs is resolved from the
  composition's context, never passed through the common API.
- `iosMain` — `UIKitView` around `GADBannerView` and `GADInterstitialAd`/`GADRewardedAd` through the
  vendored SwiftPM product; the Objective-C protocol callbacks become ordinary Kotlin lambdas and
  SDK types stay out of `commonMain`.
- `jvmMain` — no network; the app's `DesktopAdBannerProvider` fills the slot, otherwise the module
  draws the empty slot and reports `NotConfigured`.
- `wasmJsMain` — a DOM container is positioned over the Compose slot; an AdSense unit is converted
  into the `ins` element and pushed through `adsbygoogle`, and an `AdSenseSlot.Html` markup is
  mounted unchanged.

## Rules

- Keep AdMob, UIKit, DOM, and Desktop types out of `commonMain`; only the platform source sets may
  import them.
- Never write a real AdMob app ID or production ad unit ID into this module, a preview, or a test.
  The shipped sample IDs must stay Google's documented test placements.
- Consent is the application's decision. The module does not present a UMP or ATT prompt; an app
  that needs one settles it before initialization and before a request.
- A full-screen ad is consumed by one presentation: `show()` presents only a `Ready` ad, and a
  screen loads the next one after `Closed`.
- Keep the reward path honest: a reward is emitted only from the SDK's earn callback, never from
  `show()` returning.
- Desktop and Web must stay usable without a provider: the slot keeps its requested height and
  reports why it is empty.

## Verification

```bash
./gradlew :weft-ads:compileKotlinJvm :weft-ads:compileKotlinWasmJs :weft-ads:jvmTest
./gradlew :weft-ads:compileKotlinAndroid
./gradlew :weft-ads:linkDebugFrameworkIosArm64 :weft-ads:compileKotlinIosSimulatorArm64
./gradlew :weft-ads:check
./gradlew verify   # root verification, including the BOM and publication metadata
```

`check` runs the shared and platform unit tests and the publication metadata checks. The iOS
framework link resolves the Google Mobile Ads Swift package and proves the Objective-C import on a
macOS host; it does not prove a live fill, which needs an AdMob account and a device.
