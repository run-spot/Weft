package run.thespot.weft.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Drives one interstitial placement.
 *
 * A screen loads the next ad after the previous one closed, because an ad instance is consumed by
 * one presentation. [show] does nothing and reports [WeftAdFailureReason.NotConfigured] until an ad
 * is [WeftAdPhase.Ready], so a screen can call it from a button without tracking the load itself.
 */
public interface WeftFullScreenAdController {
    /** The placement's current lifecycle state. */
    public val state: StateFlow<WeftFullScreenAdState>

    /** Requests the next ad. A request already in flight is not repeated. */
    public fun load()

    /** Presents the loaded ad, if there is one. */
    public fun show()

    /** Releases the platform ad. The controller is not reusable after this call. */
    public fun dispose()
}

/**
 * Drives one rewarded placement.
 *
 * The reward arrives on [rewards] once and only after the user earned it. A screen grants its
 * product reward from that emission, not from [show] returning, because the user may dismiss the ad
 * early.
 */
public interface WeftRewardedAdController : WeftFullScreenAdController {
    /** Rewards granted by this placement. Cold collection is safe: emissions are buffered. */
    public val rewards: Flow<WeftAdReward>
}

/**
 * Remembers an interstitial controller for one request and releases it with the composition.
 *
 * @param request the placement to fill.
 * @param onEvent receives load, impression, click, and failure events.
 */
@Composable
public fun rememberWeftInterstitialAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit = {},
): WeftFullScreenAdController {
    val latestOnEvent by rememberUpdatedState(onEvent)
    val controller = rememberWeftPlatformInterstitialAdController(request) { latestOnEvent(it) }
    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }
    return controller
}

/**
 * Remembers a rewarded controller for one request and releases it with the composition.
 *
 * @param request the placement to fill.
 * @param onEvent receives load, impression, click, reward, and failure events.
 */
@Composable
public fun rememberWeftRewardedAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit = {},
): WeftRewardedAdController {
    val latestOnEvent by rememberUpdatedState(onEvent)
    val controller = rememberWeftPlatformRewardedAdController(request) { latestOnEvent(it) }
    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }
    return controller
}

@Composable
internal expect fun rememberWeftPlatformInterstitialAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftFullScreenAdController

@Composable
internal expect fun rememberWeftPlatformRewardedAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftRewardedAdController

/**
 * The shared phase bookkeeping every platform adapter reports through.
 *
 * Keeping the transitions here means Android, iOS, and the unsupported platforms cannot disagree
 * about which state follows a load or a dismissal.
 */
internal class WeftFullScreenAdSession(
    private val adUnitId: String,
    private val onEvent: (WeftAdEvent) -> Unit,
) {
    private val mutableState: MutableStateFlow<WeftFullScreenAdState> =
        MutableStateFlow(WeftFullScreenAdState())
    private val mutableRewards: MutableSharedFlow<WeftAdReward> = MutableSharedFlow(
        extraBufferCapacity = 8,
    )

    val state: StateFlow<WeftFullScreenAdState> = mutableState
    val rewards: Flow<WeftAdReward> = mutableRewards.asSharedFlow()

    fun markLoading() {
        mutableState.value = WeftFullScreenAdState(phase = WeftAdPhase.Loading)
    }

    fun markReady() {
        mutableState.value = mutableState.value.copy(phase = WeftAdPhase.Ready, failure = null)
        onEvent(WeftAdEvent.Loaded(adUnitId))
    }

    fun markShowing() {
        if (mutableState.value.phase != WeftAdPhase.Ready) {
            markFailed(
                WeftAdFailure(
                    reason = WeftAdFailureReason.NotConfigured,
                    message = "The ad was not shown because no ad is loaded for $adUnitId.",
                ),
            )
            return
        }
        mutableState.value = mutableState.value.copy(phase = WeftAdPhase.Showing)
        onEvent(WeftAdEvent.Opened(adUnitId))
    }

    fun markDismissed() {
        mutableState.value = mutableState.value.copy(phase = WeftAdPhase.Dismissed)
        onEvent(WeftAdEvent.Closed(adUnitId))
    }

    fun markFailed(failure: WeftAdFailure) {
        mutableState.value = WeftFullScreenAdState(phase = WeftAdPhase.Failed, failure = failure)
        onEvent(WeftAdEvent.Failed(adUnitId, failure))
    }

    fun markImpression() {
        onEvent(WeftAdEvent.Impression(adUnitId))
    }

    fun markClicked() {
        onEvent(WeftAdEvent.Clicked(adUnitId))
    }

    fun markReward(reward: WeftAdReward) {
        mutableState.value = mutableState.value.copy(lastReward = reward)
        mutableRewards.tryEmit(reward)
        onEvent(WeftAdEvent.Rewarded(adUnitId, reward))
    }
}

/**
 * A controller for a platform with no ad network for this format.
 *
 * Desktop and Web keep the same contract so a shared screen does not need a platform branch; the
 * first call reports [WeftAdFailureReason.Unsupported] and the surface stays empty.
 */
internal open class WeftUnsupportedFullScreenAdController(
    adUnitId: String,
    onEvent: (WeftAdEvent) -> Unit,
) : WeftFullScreenAdController {
    protected val session: WeftFullScreenAdSession = WeftFullScreenAdSession(adUnitId, onEvent)

    override val state: StateFlow<WeftFullScreenAdState> get() = session.state

    override fun load() {
        session.markFailed(unsupportedFailure())
    }

    override fun show() {
        session.markFailed(unsupportedFailure())
    }

    override fun dispose(): Unit = Unit

    private fun unsupportedFailure(): WeftAdFailure = WeftAdFailure(
        reason = WeftAdFailureReason.Unsupported,
        message = "Full-screen ads need an Android or iOS ad network; this platform shows banners " +
            "through an app-supplied provider instead.",
    )
}

/** A rewarded controller for a platform with no rewarded ad network. */
internal class WeftUnsupportedRewardedAdController(
    adUnitId: String,
    onEvent: (WeftAdEvent) -> Unit,
) : WeftUnsupportedFullScreenAdController(adUnitId, onEvent), WeftRewardedAdController {
    override val rewards: Flow<WeftAdReward> = emptyFlow()
}
