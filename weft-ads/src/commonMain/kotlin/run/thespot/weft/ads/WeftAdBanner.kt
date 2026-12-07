package run.thespot.weft.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview

/**
 * Shows one banner placement, filled by the platform's ad network.
 *
 * ```kotlin
 * val banner = rememberWeftAdBannerState(
 *     WeftAdRequest(adUnitId = BuildConfig.ADMOB_BANNER_UNIT_ID),
 * )
 * Column {
 *     content()
 *     WeftAdBanner(banner, modifier = Modifier.fillMaxWidth())
 * }
 * ```
 *
 * The surface fills the width it is given and occupies the height of the requested [WeftAdSize].
 * Android renders an AdMob `AdView` and iOS renders a `GADBannerView`; Desktop and Web have no ad
 * network, so they draw the banner an app supplies through [run.thespot.weft.ads.DesktopAdBannerProvider]
 * or an AdSense slot through [run.thespot.weft.ads.AdSenseSlotProvider], and an empty slot when the
 * app supplies neither.
 *
 * Inside a Compose preview the composable draws a placeholder, because a preview has no ad network
 * and no account.
 *
 * @param state the placement's observable state, from [rememberWeftAdBannerState].
 * @param modifier size and placement of the surface.
 * @param onEvent receives load, impression, and click events for analytics.
 */
@Composable
public fun WeftAdBanner(
    state: WeftAdBannerState,
    modifier: Modifier = Modifier,
    onEvent: (WeftAdEvent) -> Unit = {},
) {
    if (LocalInspectionMode.current) {
        WeftAdPlaceholder(
            state = state,
            modifier = modifier,
            message = "Ad preview: the banner loads on a device",
        )
        return
    }

    WeftPlatformAdBanner(
        state = state,
        modifier = modifier,
        onEvent = onEvent,
    )
}

/**
 * The platform surface for one banner placement.
 *
 * Each source set fills the same footprint with its own network, provider, or an empty slot, and
 * reports what it did through [WeftAdBannerState] and [WeftAdEvent].
 */
@Composable
internal expect fun WeftPlatformAdBanner(
    state: WeftAdBannerState,
    modifier: Modifier,
    onEvent: (WeftAdEvent) -> Unit,
)

/**
 * The slot a preview, a provider-less Desktop, and a disabled Web placement draw.
 *
 * It draws only foundation primitives so it works before a design system is installed, and it
 * keeps the requested footprint so a layout does not move when an ad arrives.
 */
@Composable
internal fun WeftAdPlaceholder(
    state: WeftAdBannerState,
    modifier: Modifier,
    message: String,
) {
    val loadState: WeftAdLoadState = state.loadState.collectAsState().value
    val status = when (loadState) {
        WeftAdLoadState.Idle -> "Ad slot"
        WeftAdLoadState.Loading -> "Loading ad"
        WeftAdLoadState.Loaded -> "Ad"
        is WeftAdLoadState.Failed -> loadState.failure.reason.name
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(state.request.size.heightDp.dp)
            .background(Color(0xFFF4F5F7), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFFD8DEE6), RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            BasicText(
                text = message,
                style = TextStyle(
                    color = Color(0xFF44505F),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                ),
            )
            BasicText(
                text = "$status · ${state.request.size.name}",
                style = TextStyle(
                    color = Color(0xFF7A8797),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

/** Remembers the state for one banner request, creating a new one when the request changes. */
@Composable
public fun rememberWeftAdBannerState(request: WeftAdRequest): WeftAdBannerState =
    remember(request) { WeftAdBannerState(request) }

/** Preview entry point for [WeftAdBanner]; a preview renders [WeftAdPlaceholder]. */
@Preview
@Composable
private fun WeftAdBannerPreview() {
    WeftAdBanner(
        state = rememberWeftAdBannerState(
            WeftAdRequest(adUnitId = WeftAdTestUnitIds.AndroidBanner),
        ),
    )
}
