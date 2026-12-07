package run.thespot.weft.demo.feature.ads

/**
 * The ad unit IDs the ads demo requests.
 *
 * Google's documented sample placements fill with a test ad and belong to no account, which is why
 * the demo ships them: a real app passes its own AdMob unit IDs into `WeftAdRequest` instead.
 */
internal expect val demoBannerAdUnitId: String

/** Google's sample interstitial placement for this platform. */
internal expect val demoInterstitialAdUnitId: String

/** Google's sample rewarded placement for this platform. */
internal expect val demoRewardedAdUnitId: String
