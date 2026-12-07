package run.thespot.weft.ads

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * An HTML ad slot the browser build mounts in place of a banner.
 *
 * Weft ships no Web ad network. A Web build renders what the app supplies through
 * [AdSenseSlotProvider]: either an AdSense unit the module converts into the standard `ins`
 * element, or raw HTML the app owns.
 */
public sealed interface AdSenseSlot {
    /**
     * One AdSense display unit.
     *
     * The client ID is the publisher's `ca-pub-…` value and the slot ID is the numeric ad unit.
     * Both are public client configuration and belong to the app, not to this library.
     *
     * @param clientId the AdSense client ID, formatted `ca-pub-` followed by digits.
     * @param slotId the numeric AdSense ad unit ID.
     * @param format the `data-ad-format` value, `auto` by default.
     * @param fullWidthResponsive whether the unit declares `data-full-width-responsive="true"`.
     */
    public data class Unit(
        public val clientId: String,
        public val slotId: String,
        public val format: String = "auto",
        public val fullWidthResponsive: Boolean = true,
    ) : AdSenseSlot {
        init {
            require(clientId.matches(Regex("ca-pub-[0-9]{10,}"))) {
                "clientId must look like ca-pub- followed by at least 10 digits"
            }
            require(slotId.matches(Regex("[0-9]{6,}"))) {
                "slotId must be a numeric AdSense unit ID"
            }
            require(format.matches(Regex("[a-z-]+"))) { "format must be a lowercase AdSense format" }
        }
    }

    /** Markup the app owns, mounted unchanged inside the ad container. */
    public data class Html(public val html: String) : AdSenseSlot {
        init {
            require(html.isNotBlank()) { "html must not be blank" }
        }
    }
}

/**
 * Supplies the Web ad slot for one placement.
 *
 * Returning `null` keeps the slot empty and reports [WeftAdFailureReason.NotConfigured], which is
 * the safe default for a build that has no Web monetization.
 */
public fun interface AdSenseSlotProvider {
    /** Returns the slot for [request], or `null` when this build shows no Web ad. */
    public fun slot(request: WeftAdRequest): AdSenseSlot?

    public companion object {
        /** A provider that fills no slot, the default when the app installs none. */
        public val None: AdSenseSlotProvider = AdSenseSlotProvider { null }
    }
}

/**
 * Supplies Web ad slots to every [WeftAdBanner] below this point in the composition.
 *
 * ```kotlin
 * val adsense = AdSenseSlotProvider { request ->
 *     AdSenseSlot.Unit(clientId = "ca-pub-…", slotId = "1234567890")
 * }
 * CompositionLocalProvider(LocalAdSenseSlotProvider provides adsense) {
 *     WeftAdBanner(state)
 * }
 * ```
 */
public val LocalAdSenseSlotProvider: ProvidableCompositionLocal<AdSenseSlotProvider> =
    staticCompositionLocalOf { AdSenseSlotProvider.None }

/** The `ins` markup for one AdSense unit. */
internal fun adSenseUnitMarkup(slot: AdSenseSlot.Unit): String = buildString {
    append("<ins class=\"adsbygoogle\" style=\"display:block\"")
    append(" data-ad-client=\"").append(slot.clientId).append('"')
    append(" data-ad-slot=\"").append(slot.slotId).append('"')
    append(" data-ad-format=\"").append(slot.format).append('"')
    if (slot.fullWidthResponsive) append(" data-full-width-responsive=\"true\"")
    append("></ins>")
}
