# Ads

`:weft-ads` gives a Weft app one Compose surface for ads and one adapter per platform. The shared
contract knows about placements, states, and rewards; it never knows about an ad network. The
application owns its AdMob account, its app ID, and its per-placement ad unit IDs.

## Why a separate leaf

Ads are a UI surface with an app-supplied identifier, not a process-wide capability, so the module
contributes no `WeftPlugin`. A screen creates the state or controller it needs, exactly as it creates
a web view state. This keeps ad configuration out of the app graph and lets a preview, a unit test,
and a Desktop build run without an ad network.

## The shared contract

| Type | Purpose |
| --- | --- |
| `WeftAdRequest` | The ad unit ID, banner format, keywords, and content URL for one placement. |
| `WeftAdSize` | `Banner` (320x50), `LargeBanner` (320x90), `MediumRectangle` (300x250). |
| `WeftAdBannerState` | `loadState: StateFlow<WeftAdLoadState>` plus `isLoaded` for one banner. |
| `WeftFullScreenAdController` | `load()`, `show()`, `dispose()`, and a `StateFlow` of `WeftFullScreenAdState`. |
| `WeftRewardedAdController` | The same controller plus a `rewards: Flow<WeftAdReward>`. |
| `WeftAdEvent` | Load, failure, impression, click, open, close, and reward events. |
| `WeftAdFailure` | A normalized reason and the vendor's message and numeric code. |

`WeftAdBanner(state, modifier, onEvent)` draws the surface. `rememberWeftAdBannerState(request)`,
`rememberWeftInterstitialAdController(request)`, and `rememberWeftRewardedAdController(request)`
create the objects it binds, and the controllers release the platform ad when the composition ends.

A full-screen ad instance is consumed by one presentation. Load after `Closed`; calling `show()`
without a loaded ad reports `NotConfigured` instead of throwing. A reward is emitted only from the
network's earn callback, so a dismissed ad never grants one.

## Platform matrix

| Platform | Banner | Interstitial / rewarded | Provider |
| --- | --- | --- | --- |
| Android | AdMob `AdView` | `InterstitialAd` / `RewardedAd` | `com.google.android.gms:play-services-ads` |
| iOS | `GADBannerView` behind `UIKitView` | `GADInterstitialAd` / `GADRewardedAd` | `GoogleMobileAds` 13.13.0 through SwiftPM import |
| Desktop (JVM) | app-supplied `DesktopAdBannerProvider` | `Unsupported` | none |
| Web (`wasmJs`) | `AdSenseSlotProvider` (unit or HTML) | `Unsupported` | the AdSense runtime in the page |

Desktop and Web are extension points rather than stubs. A Desktop app returns a
`DesktopAdBanner` from `LocalDesktopAdBannerProvider` and optionally handles the click through
`LocalDesktopAdClickHandler`; a Web app returns an `AdSenseSlot.Unit` (converted to the standard
`ins` element) or `AdSenseSlot.Html` (mounted unchanged). Without a provider the slot keeps the
requested height, says why it is empty, and reports `NotConfigured`.

## Application setup

Android declares its own AdMob application ID; the library writes none:

```xml
<meta-data
    android:name="com.google.android.gms.ads.APPLICATION_ID"
    android:value="${admobAppId}" />
```

and initializes once with `initializeWeftAds(context)` from `Application.onCreate`.

iOS declares the same value in `Info.plist` and calls `initializeWeftAds()` from the app bootstrap:

```xml
<key>GADApplicationIdentifier</key>
<string>$(ADMOB_APP_ID)</string>
```

The ad unit ID belongs to the placement, so it comes from the screen's own configuration:

```kotlin
val banner = rememberWeftAdBannerState(
    WeftAdRequest(adUnitId = BuildConfig.ADMOB_BANNER_UNIT_ID),
)
Column {
    content()
    WeftAdBanner(banner, Modifier.fillMaxWidth())
}
```

`WeftAdTestUnitIds` carries Google's documented sample placements for previews, samples, and tests.
Those IDs always return a test ad; they are public values, not account credentials, and they must not
ship as production placements.

## Consent and policy

Consent is the application's decision. The module never shows a UMP or ATT prompt: an app that
targets the EEA, the UK, or Switzerland settles consent before `initializeWeftAds` and before a
request, and it can read `WeftAdFailureReason.ConsentRequired` when its own gate blocks a request.
The module also does not collect a user's advertising identifier itself; that stays in the platform
SDK's own configuration.

## Testing and verification

Common tests cover the request validation, the shared error mapping, and the phase machine.
`jvmTest` covers the Desktop provider and the unsupported controller, and `iosTest` pins the Apple
error mapping. `./gradlew :weft-ads:linkDebugFrameworkIosArm64` resolves the Google Mobile Ads Swift
package and proves the Objective-C import; a live fill needs an AdMob account and a device, so no CI
job claims one.

For an Android unit test, keep AdMob classes out of it: the host test would need Robolectric to
load the SDK's resources, so the module tests the pure mapping and state instead.
