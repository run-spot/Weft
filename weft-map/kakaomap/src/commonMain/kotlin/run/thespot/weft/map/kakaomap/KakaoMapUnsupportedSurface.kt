package run.thespot.weft.map.kakaomap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val UnsupportedSurfaceBackground = Color(0xFFF3F4F6)
private val UnsupportedSurfaceBorder = Color(0xFFD1D5DB)

internal fun kakaoMapPlatformUnavailable(): KakaoMapException = KakaoMapException(
    "Kakao Maps has no Desktop (JVM) or Web (Wasm) surface; the Android and iOS adapters own the native map, so map UI must be rendered on a supported platform.",
)

/**
 * Placeholder surface rendered on platforms without a Kakao Maps native SDK.
 *
 * Reports [kakaoMapPlatformUnavailable] once through [onError] and never renders overlay children
 * or invokes map readiness callbacks.
 */
@Composable
internal fun KakaoMapUnsupportedSurface(
    modifier: Modifier,
    onError: ((Throwable) -> Unit)?,
) {
    val currentOnError by rememberUpdatedState(onError)

    LaunchedEffect(Unit) {
        currentOnError?.invoke(kakaoMapPlatformUnavailable())
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(UnsupportedSurfaceBackground)
            .border(1.dp, UnsupportedSurfaceBorder),
        contentAlignment = Alignment.Center,
    ) {
        BasicText("Kakao Maps is not supported on Desktop or Web builds.")
    }
}
