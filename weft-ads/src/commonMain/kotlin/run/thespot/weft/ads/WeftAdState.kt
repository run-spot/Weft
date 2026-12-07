package run.thespot.weft.ads

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What the network has delivered for one banner placement.
 *
 * A banner becomes [Loaded] when the network returns an ad and [Failed] when the last request did
 * not. A screen usually keeps the last [Loaded] state visible instead of collapsing the ad slot,
 * so the layout does not jump between requests.
 */
public sealed interface WeftAdLoadState {
    /** No request has been sent yet. */
    public data object Idle : WeftAdLoadState

    /** A request is in flight. */
    public data object Loading : WeftAdLoadState

    /** The network returned an ad. */
    public data object Loaded : WeftAdLoadState

    /** The last request failed. */
    public data class Failed(public val failure: WeftAdFailure) : WeftAdLoadState
}

/**
 * Observable state of one banner placement.
 *
 * Create it with [rememberWeftAdBannerState] and pass it to [WeftAdBanner]. The platform host
 * updates it as the network reports progress; a screen observes [loadState] to size a placeholder,
 * report analytics, or hide the slot after [WeftAdFailureReason.NoFill].
 */
public class WeftAdBannerState internal constructor(
    /** The request this state belongs to. */
    public val request: WeftAdRequest,
) {
    private val mutableLoadState: MutableStateFlow<WeftAdLoadState> =
        MutableStateFlow(WeftAdLoadState.Idle)

    /** The current load state. */
    public val loadState: StateFlow<WeftAdLoadState> = mutableLoadState

    /** Whether the last request produced a displayable ad. */
    public val isLoaded: Boolean
        get() = mutableLoadState.value is WeftAdLoadState.Loaded

    internal fun update(loadState: WeftAdLoadState) {
        mutableLoadState.value = loadState
    }
}

/** Lifecycle phase of a full-screen ad. */
public enum class WeftAdPhase {
    /** Nothing has been requested. */
    Idle,

    /** A load is in flight. */
    Loading,

    /** An ad is loaded and can be shown. */
    Ready,

    /** The ad is on screen. */
    Showing,

    /** The ad was dismissed and must be loaded again before the next show. */
    Dismissed,

    /** The last load or show failed. */
    Failed,
}

/**
 * Observable state of one interstitial or rewarded placement.
 *
 * @param phase the lifecycle phase.
 * @param failure the failure that produced [WeftAdPhase.Failed], otherwise `null`.
 * @param lastReward the reward most recently granted, when this is a rewarded placement.
 */
public data class WeftFullScreenAdState(
    public val phase: WeftAdPhase = WeftAdPhase.Idle,
    public val failure: WeftAdFailure? = null,
    public val lastReward: WeftAdReward? = null,
) {
    /** Whether [WeftFullScreenAdController.show] can present an ad now. */
    public val isReady: Boolean
        get() = phase == WeftAdPhase.Ready
}
