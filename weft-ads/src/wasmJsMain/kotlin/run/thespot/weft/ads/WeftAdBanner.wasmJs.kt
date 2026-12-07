package run.thespot.weft.ads

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Web banner surface.
 *
 * The slot comes from [LocalAdSenseSlotProvider]. The module positions a DOM container over the
 * Compose slot, mounts the markup there, and asks the AdSense runtime to fill it. Without a
 * provider, or when the browser blocks the network, the slot says so instead of collapsing.
 */
@Composable
internal actual fun WeftPlatformAdBanner(
    state: WeftAdBannerState,
    modifier: Modifier,
    onEvent: (WeftAdEvent) -> Unit,
) {
    val provider = LocalAdSenseSlotProvider.current
    val slot = remember(state.request, provider) { provider.slot(state.request) }
    val latestOnEvent by rememberUpdatedState(onEvent)

    if (slot == null) {
        SideEffect {
            state.update(
                WeftAdLoadState.Failed(
                    WeftAdFailure(
                        reason = WeftAdFailureReason.NotConfigured,
                        message = "No Web ad slot provider is installed for ${state.request.adUnitId}.",
                    ),
                ),
            )
        }
        WeftAdPlaceholder(
            state = state,
            modifier = modifier,
            message = "No Web ad slot provider is installed",
        )
        return
    }

    val containerId = remember(state) { "weft-ad-slot-${nextAdSlotId()}" }
    val heightDp = state.request.size.heightDp
    val lastBounds = remember(containerId) { AdSlotBounds() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                lastBounds.update(
                    left = bounds.left.toDouble(),
                    top = bounds.top.toDouble(),
                    width = bounds.width.toDouble(),
                    height = bounds.height.toDouble(),
                )
                lastBounds.place(containerId)
            },
    )

    DisposableEffect(containerId, slot) {
        state.update(WeftAdLoadState.Loading)
        createAdContainer(containerId)
        lastBounds.place(containerId)
        val markup = when (slot) {
            is AdSenseSlot.Unit -> adSenseUnitMarkup(slot)
            is AdSenseSlot.Html -> slot.html
        }
        if (slot is AdSenseSlot.Unit) ensureAdSenseRuntime(slot.clientId)
        mountAdSlot(containerId, markup, isAdSenseUnit = slot is AdSenseSlot.Unit)
        onDispose { destroyAdContainer(containerId) }
    }

    LaunchedEffect(containerId, slot) {
        val attempts = if (slot is AdSenseSlot.Unit) AD_STATUS_POLL_ATTEMPTS else 1
        repeat(attempts) {
            delay(AD_STATUS_POLL_MILLIS)
            val error = readAdSenseError()
            if (error.isNotEmpty()) {
                val failure = WeftAdFailure(WeftAdFailureReason.PlatformFailure, error)
                state.update(WeftAdLoadState.Failed(failure))
                latestOnEvent(WeftAdEvent.Failed(state.request.adUnitId, failure))
                return@LaunchedEffect
            }
            val status = readAdSlotStatus(containerId)
            if (status == AD_STATUS_FILLED) {
                state.update(WeftAdLoadState.Loaded)
                latestOnEvent(WeftAdEvent.Loaded(state.request.adUnitId))
                return@LaunchedEffect
            }
            if (status == AD_STATUS_UNFILLED) {
                val failure = WeftAdFailure(
                    reason = WeftAdFailureReason.NoFill,
                    message = "AdSense reported an unfilled slot for ${state.request.adUnitId}.",
                )
                state.update(WeftAdLoadState.Failed(failure))
                latestOnEvent(WeftAdEvent.Failed(state.request.adUnitId, failure))
                return@LaunchedEffect
            }
        }
        // AdSense has no completion callback: the DOM reports fill or failure, and a silent runtime
        // is treated as a delivered slot so the module does not blame the app for an async timeout.
        state.update(WeftAdLoadState.Loaded)
        latestOnEvent(WeftAdEvent.Loaded(state.request.adUnitId))
    }
}

/** The last window bounds of the Compose slot, replayed when the DOM container is recreated. */
private class AdSlotBounds {
    private var left: Double = 0.0
    private var top: Double = 0.0
    private var width: Double = 0.0
    private var height: Double = 0.0
    private var known: Boolean = false

    fun update(left: Double, top: Double, width: Double, height: Double) {
        this.left = left
        this.top = top
        this.width = width
        this.height = height
        known = true
    }

    fun place(containerId: String) {
        if (!known) return
        placeAdContainer(containerId, left, top, width, height)
    }
}

private const val AD_STATUS_POLL_MILLIS: Long = 250
private const val AD_STATUS_POLL_ATTEMPTS: Int = 24
private const val AD_STATUS_FILLED: String = "filled"
private const val AD_STATUS_UNFILLED: String = "unfilled"
