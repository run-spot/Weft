package run.thespot.weft.map.navermap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val NoticeSurfaceBackground = Color(0xFFF3F4F6)
private val NoticeSurfaceBorder = Color(0xFFD1D5DB)
private val NoticeCardBackground = Color(0xFFFFFFFF)
private val NoticeCardText = Color(0xFF374151)

/**
 * Error reported when the Web (`wasmJs`) or Desktop (`jvm`) NAVER Maps surface starts without an
 * NCP key ID.
 *
 * NAVER Maps Web Dynamic Map authenticates against the NCP key ID and the registered web service
 * URL.
 */
internal fun naverMapMissingNcpKeyId(): NaverMapException = NaverMapException(
    "NAVER Maps Web and Desktop surfaces require NaverMapConfig.ncpKeyId to authorize the NAVER Maps Web JS v3 SDK.",
)

/**
 * Notice surface shown when the Web or Desktop map surface cannot initialize before loading the
 * vendor SDK (for example, when [NaverMapConfig.ncpKeyId] is blank).
 *
 * Reports a [NaverMapException] with [message] once through [onError] and skips SDK loading.
 */
@Composable
internal fun NaverMapNoticeSurface(
    modifier: Modifier,
    message: String,
    onError: ((Throwable) -> Unit)?,
) {
    val currentOnError by rememberUpdatedState(onError)

    LaunchedEffect(message) {
        currentOnError?.invoke(NaverMapException(message))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NoticeSurfaceBackground)
            .border(1.dp, NoticeSurfaceBorder),
        contentAlignment = Alignment.Center,
    ) {
        NaverMapNoticeCard(message)
    }
}

/**
 * Compact status card drawn over an empty or failed map surface using only foundation primitives
 * so it remains usable before any Weft design system is installed.
 */
@Composable
internal fun NaverMapNoticeCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(24.dp)
            .background(NoticeCardBackground, RoundedCornerShape(10.dp))
            .border(1.dp, NoticeSurfaceBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = message,
            style = TextStyle(
                color = NoticeCardText,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            ),
        )
    }
}
