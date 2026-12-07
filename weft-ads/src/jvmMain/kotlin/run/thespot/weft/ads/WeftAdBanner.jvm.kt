package run.thespot.weft.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview

/**
 * Desktop banner surface.
 *
 * The banner comes from [LocalDesktopAdBannerProvider]. Without one the slot stays at the requested
 * height and says so, so a Desktop window keeps its layout and a shared screen needs no platform
 * branch.
 */
@Composable
internal actual fun WeftPlatformAdBanner(
    state: WeftAdBannerState,
    modifier: Modifier,
    onEvent: (WeftAdEvent) -> Unit,
) {
    val provider = LocalDesktopAdBannerProvider.current
    val banner = remember(state.request, provider) { provider.banner(state.request) }
    val loadState = remember(state, banner) {
        if (banner == null) {
            WeftAdLoadState.Failed(
                WeftAdFailure(
                    reason = WeftAdFailureReason.NotConfigured,
                    message = "No Desktop banner provider is installed for ${state.request.adUnitId}.",
                ),
            )
        } else {
            WeftAdLoadState.Loaded
        }
    }
    SideEffect { state.update(loadState) }

    if (banner == null) {
        WeftAdPlaceholder(
            state = state,
            modifier = modifier,
            message = "No Desktop banner provider is installed",
        )
        return
    }

    val clickHandler = LocalDesktopAdClickHandler.current
    val uriHandler = LocalUriHandler.current
    DisposableEffect(banner) {
        onEvent(WeftAdEvent.Impression(state.request.adUnitId))
        onDispose {}
    }

    DesktopBannerCard(
        banner = banner,
        modifier = modifier,
        onClick = {
            onEvent(WeftAdEvent.Clicked(state.request.adUnitId))
            if (clickHandler != null) {
                clickHandler(banner)
            } else {
                banner.clickUrl?.let(uriHandler::openUri)
            }
        },
    )
}

/** One Desktop banner in the standard slot: label, headline, body, and sponsor. */
@Composable
internal fun DesktopBannerCard(
    banner: DesktopAdBanner,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(WeftAdSize.Banner.heightDp.dp)
            .background(Color(0xFFFFFFFF), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFFD8DEE6), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BasicText(
            text = "Ad",
            style = TextStyle(
                color = Color(0xFF5B6677),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            ),
        )
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = banner.headline,
                style = TextStyle(
                    color = Color(0xFF1F2A37),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                text = banner.body,
                style = TextStyle(
                    color = Color(0xFF44505F),
                    fontSize = 12.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        banner.sponsor?.let { sponsor ->
            BasicText(
                text = sponsor,
                style = TextStyle(color = Color(0xFF7A8797), fontSize = 11.sp),
            )
        }
    }
}

/** Preview entry point for the Desktop banner card with deterministic house content. */
@Preview
@Composable
private fun DesktopBannerCardPreview() {
    DesktopBannerCard(
        banner = DesktopAdBanner(
            headline = "Weft Desktop banner",
            body = "An app-supplied house banner fills this slot.",
            sponsor = "House ad",
        ),
        modifier = Modifier.fillMaxWidth(),
        onClick = {},
    )
}
