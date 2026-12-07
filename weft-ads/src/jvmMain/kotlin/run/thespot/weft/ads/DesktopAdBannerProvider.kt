package run.thespot.weft.ads

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * A banner an application supplies for its Desktop build.
 *
 * Weft ships no Desktop ad network, because none of the mobile networks serves a Compose Desktop
 * window. An application that monetizes Desktop with a house banner, a sponsor slot, or its own
 * network adapter returns one [DesktopAdBanner] per request; returning `null` keeps the slot empty
 * and reports [WeftAdFailureReason.NotConfigured].
 */
public fun interface DesktopAdBannerProvider {
    /** Returns the banner for [request], or `null` when this build shows no Desktop ad. */
    public fun banner(request: WeftAdRequest): DesktopAdBanner?

    public companion object {
        /** A provider that fills no banner, the default when the app installs none. */
        public val None: DesktopAdBannerProvider = DesktopAdBannerProvider { null }
    }
}

/**
 * One Desktop banner.
 *
 * The fields are content, not layout: the module draws them in the standard slot so a click target
 * and an "Ad" label always stay visible.
 *
 * @param headline the line a reader sees first.
 * @param body the supporting line.
 * @param sponsor the advertiser's name, shown as attribution.
 * @param clickUrl the address to open on click, when the app has not installed its own handler.
 */
public data class DesktopAdBanner(
    public val headline: String,
    public val body: String,
    public val sponsor: String? = null,
    public val clickUrl: String? = null,
) {
    init {
        require(headline.isNotBlank()) { "headline must not be blank" }
        require(body.isNotBlank()) { "body must not be blank" }
        require(sponsor == null || sponsor.isNotBlank()) { "sponsor must not be blank when present" }
        require(clickUrl == null || clickUrl.isNotBlank()) { "clickUrl must not be blank when present" }
    }
}

/**
 * Supplies Desktop banners to every [WeftAdBanner] below this point in the composition.
 *
 * ```kotlin
 * CompositionLocalProvider(LocalDesktopAdBannerProvider provides HouseBannerProvider) {
 *     WeftAdBanner(state)
 * }
 * ```
 */
public val LocalDesktopAdBannerProvider: ProvidableCompositionLocal<DesktopAdBannerProvider> =
    staticCompositionLocalOf { DesktopAdBannerProvider.None }

/**
 * Handles a Desktop banner click instead of the default browser open.
 *
 * An app that records clicks or routes them through its own attribution sets this local; leaving it
 * at `null` opens [DesktopAdBanner.clickUrl] with the platform's URI handler.
 */
public val LocalDesktopAdClickHandler: ProvidableCompositionLocal<((DesktopAdBanner) -> Unit)?> =
    staticCompositionLocalOf { null }
