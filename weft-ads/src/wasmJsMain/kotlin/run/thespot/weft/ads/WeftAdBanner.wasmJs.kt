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

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                placeAdContainer(
                    id = containerId,
                    left = bounds.left.toDouble(),
                    top = bounds.top.toDouble(),
                    width = bounds.width.toDouble(),
                    height = bounds.height.toDouble(),
                )
            },
    )

    DisposableEffect(containerId, slot) {
        state.update(WeftAdLoadState.Loading)
        createAdContainer(containerId)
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

private const val AD_STATUS_POLL_MILLIS: Long = 250
private const val AD_STATUS_POLL_ATTEMPTS: Int = 24
private const val AD_STATUS_FILLED: String = "filled"
private const val AD_STATUS_UNFILLED: String = "unfilled"
