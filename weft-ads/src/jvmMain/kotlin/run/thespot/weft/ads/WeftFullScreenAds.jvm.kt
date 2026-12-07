package run.thespot.weft.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue

/**
 * Desktop has no full-screen ad network, so the controller keeps the shared contract and reports
 * [WeftAdFailureReason.Unsupported] on the first call. A shared screen can therefore offer the same
 * "watch an ad" action and hide it when the platform cannot fill it.
 */
@Composable
internal actual fun rememberWeftPlatformInterstitialAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftFullScreenAdController {
    val latestOnEvent by rememberUpdatedState(onEvent)
    return remember(request) {
        WeftUnsupportedFullScreenAdController(request.adUnitId) { latestOnEvent(it) }
    }
}

/** Rewarded ad controller for Desktop, which has no rewarded network. */
@Composable
internal actual fun rememberWeftPlatformRewardedAdController(
    request: WeftAdRequest,
    onEvent: (WeftAdEvent) -> Unit,
): WeftRewardedAdController {
    val latestOnEvent by rememberUpdatedState(onEvent)
    return remember(request) {
        WeftUnsupportedRewardedAdController(request.adUnitId) { latestOnEvent(it) }
    }
}
