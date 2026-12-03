package run.thespot.weft.map.kakaomap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState

/**
 * Browser/Wasm map surface for builds that include `weft-kakaomap` in a shared composition root.
 *
 * A browser DOM/JavaScript Kakao Maps bridge is outside this slice, so this adapter renders the
 * unsupported placeholder surface and reports [KakaoMapException] once through [onError] without
 * invoking [callbacks] or rendering overlay children.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal actual fun KakaoMapPlatformSurface(
    nativeAppKey: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
) {
    KakaoMapUnsupportedSurface(
        modifier = modifier,
        onError = onError,
    )
}
