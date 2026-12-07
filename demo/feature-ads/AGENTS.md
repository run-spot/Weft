# feature-ads - the ads capability tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-ads` module only.

## Role

This module demonstrates `weft-ads`: one AdMob banner placement whose format can be switched between
the three `WeftAdSize` values, an interstitial placement, and a rewarded placement. Every request
uses one of Google's documented sample ad units from `WeftAdTestUnitIds`, so the page fills with
test ads and needs no AdMob account of its own. Banner load state, full-screen phase, the last
reward, and the analytics event log are read from the library's own `StateFlow`/`Flow`, not from
events, so the page stays honest when the app is backgrounded.

## Entry points

- `AdsDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 70`, badge `ADS`.
- `AdsDemoScreen` - configuration card, banner card, interstitial and rewarded cards, event log.
- `AdsDemoKoinModule` - `@Module @ComponentScan @Configuration`.
- `AdTestUnitIds.kt` plus its `androidMain`/`iosMain` actuals - the sample unit IDs per platform.

## Dependencies

Depends on `:demo-core` and `run.thespot.weft:weft-ads`. The Android app initializes the SDK with
`initializeWeftAds(this)` and declares an AdMob application ID in its manifest placeholder; the iOS
app calls `initializeWeftAds()` and declares `GADApplicationIdentifier` in `Info.plist`. Neither ID
lives in this module.

## Rules

- Never hard-code a real AdMob app ID or unit ID here. The demo stays on Google's test placements.
- Do not fake a fill: if the network reports `NoFill` or a platform failure, the page shows it.
- A reward is granted from `WeftRewardedAdController.rewards` only, never from `show()` returning.
- Keep the `@Preview`; the banner draws its library placeholder and the full-screen controllers stay
  idle because the page loads an ad only when the user asks for one.
- Do not present a consent form here. The library leaves UMP/ATT to the app.

## Verification

```sh
./gradlew -p demo :feature-ads:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
