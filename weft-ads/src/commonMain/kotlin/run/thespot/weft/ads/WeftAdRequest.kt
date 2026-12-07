package run.thespot.weft.ads

/**
 * One ad placement a screen wants to fill.
 *
 * The ad unit ID belongs to the application, not to this library: AdMob issues one per platform
 * and per placement. A screen normally reads it from its own build configuration or a remote
 * config service, and previews use a documented Google sample ID from [WeftAdTestUnitIds].
 *
 * @param adUnitId the AdMob ad unit ID for this placement. It is public client configuration, never
 *   a secret, but it must not be a real account's ID in a sample, a preview, or a test.
 * @param size the banner format. Full-screen formats ignore it.
 * @param keywords contextual request keywords, when the ad network accepts them.
 * @param contentUrl the address of the page the user is looking at, when the platform supports it.
 */
public data class WeftAdRequest(
    public val adUnitId: String,
    public val size: WeftAdSize = WeftAdSize.Banner,
    public val keywords: List<String> = emptyList(),
    public val contentUrl: String? = null,
) {
    init {
        require(adUnitId.isNotBlank()) { "adUnitId must not be blank" }
        require(keywords.none { it.isBlank() }) { "keywords must not contain a blank entry" }
        require(contentUrl == null || contentUrl.isNotBlank()) {
            "contentUrl must not be blank when present"
        }
    }
}

/**
 * The banner formats Weft supports on every platform.
 *
 * The sizes follow the AdMob banner formats. Web and Desktop render the same footprint, so an app
 * that swaps a provider in a preview keeps the layout it ships.
 */
public enum class WeftAdSize(
    /** The format's nominal width in density-independent pixels, when it is fixed. */
    public val widthDp: Int?,
    /** The format's nominal height in density-independent pixels. */
    public val heightDp: Int,
) {
    /** 320x50. */
    Banner(widthDp = 320, heightDp = 50),

    /** 320x90. */
    LargeBanner(widthDp = 320, heightDp = 90),

    /** 300x250. */
    MediumRectangle(widthDp = 300, heightDp = 250),
}

/**
 * Google's documented sample ad unit IDs, for previews, samples, and instrumented tests.
 *
 * These IDs always return a test ad. They are public values published by Google, not account
 * credentials, and they must never be used as production placements in a shipped application.
 * See [Google's test ads documentation](https://developers.google.com/admob/android/test-ads).
 */
public object WeftAdTestUnitIds {
    /** Android banner sample unit. */
    public const val AndroidBanner: String = "ca-app-pub-3940256099942544/6300978111"

    /** Android interstitial sample unit. */
    public const val AndroidInterstitial: String = "ca-app-pub-3940256099942544/1033173712"

    /** Android rewarded sample unit. */
    public const val AndroidRewarded: String = "ca-app-pub-3940256099942544/5224354917"

    /** iOS banner sample unit. */
    public const val IosBanner: String = "ca-app-pub-3940256099942544/2934735716"

    /** iOS interstitial sample unit. */
    public const val IosInterstitial: String = "ca-app-pub-3940256099942544/4411468910"

    /** iOS rewarded sample unit. */
    public const val IosRewarded: String = "ca-app-pub-3940256099942544/1712485313"
}
