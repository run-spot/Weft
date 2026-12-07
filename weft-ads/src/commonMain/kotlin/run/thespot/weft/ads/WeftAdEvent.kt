package run.thespot.weft.ads

/**
 * A reward granted by a rewarded ad.
 *
 * @param type the reward type configured for the ad unit, for example `coins`.
 * @param amount the amount the network reported for one view.
 */
public data class WeftAdReward(
    public val type: String,
    public val amount: Double,
) {
    init {
        require(type.isNotBlank()) { "type must not be blank" }
        require(amount.isFinite() && amount >= 0.0) { "amount must be finite and non-negative" }
    }
}

/**
 * Something the ad surface observed.
 *
 * Events are reported for analytics and for product rules that must run after a view. They are not
 * the state a screen renders; use [WeftAdBannerState.loadState] and [WeftFullScreenAdState] for
 * that, because an event can be missed while the app is in the background.
 */
public sealed interface WeftAdEvent {
    /** The ad unit ID of the placement that reported the event. */
    public val adUnitId: String

    /** The network returned an ad. */
    public data class Loaded(override val adUnitId: String) : WeftAdEvent

    /** The last request failed. */
    public data class Failed(
        override val adUnitId: String,
        public val failure: WeftAdFailure,
    ) : WeftAdEvent

    /** The ad was displayed. */
    public data class Impression(override val adUnitId: String) : WeftAdEvent

    /** The user clicked the ad. */
    public data class Clicked(override val adUnitId: String) : WeftAdEvent

    /** A full-screen ad opened. */
    public data class Opened(override val adUnitId: String) : WeftAdEvent

    /** A full-screen ad closed. */
    public data class Closed(override val adUnitId: String) : WeftAdEvent

    /** A rewarded ad granted its reward. */
    public data class Rewarded(
        override val adUnitId: String,
        public val reward: WeftAdReward,
    ) : WeftAdEvent
}
