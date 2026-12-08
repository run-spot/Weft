package run.thespot.weft.demo.feature.ads

/**
 * Web placements.
 *
 * `weft-ads` fills a browser banner from an AdSense slot the app supplies (`AdSenseSlotProvider`),
 * never from an AdMob unit ID, and the demo installs no Web slot provider, so the browser page only
 * needs a stable name per placement for the rows that print one. Android and iOS keep the published
 * AdMob sample units.
 */
internal actual val demoBannerAdUnitId: String = "web-banner"

internal actual val demoInterstitialAdUnitId: String = "web-interstitial"

internal actual val demoRewardedAdUnitId: String = "web-rewarded"
