package run.thespot.weft.ads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue

/** Web has no full-screen ad network, so the controller reports unsupported on the first call. */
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

/** Web rewarded ad controller, which has no rewarded network. */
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
