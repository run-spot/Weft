package run.thespot.weft.map.navermap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.WeftMapState

/**
 * Desktop JVM map surface for builds that include `weft-navermap` in a shared composition root.
 *
 * NAVER Maps provides no Desktop JVM SDK, so this adapter renders the unsupported placeholder
 * surface and reports [NaverMapException] once through [onError] without rendering overlay
 * children.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal actual fun NaverMapPlatformSurface(
    ncpKeyId: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    onError: ((Throwable) -> Unit)?,
) {
    NaverMapUnsupportedSurface(
        modifier = modifier,
        onError = onError,
    )
}
