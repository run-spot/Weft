package run.thespot.weft.map.kakaomap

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
 * Error reported when the Web (`wasmJs`) or Desktop (`jvm`) Kakao Maps surface starts without a
 * JavaScript app key.
 *
 * Kakao issues separate keys per platform, so the native mobile app key cannot authorize the
 * Kakao Maps Web JS SDK.
 */
internal fun kakaoMapMissingJavascriptKey(): KakaoMapException = KakaoMapException(
    "Kakao Maps Web and Desktop surfaces require KakaoMapConfig.javascriptKey; the native app key cannot authorize the Kakao Maps Web JS SDK.",
)

/**
 * Notice surface shown when the Web or Desktop map surface cannot initialize before loading the
 * vendor SDK (for example, when [KakaoMapConfig.javascriptKey] is blank).
 *
 * Reports a [KakaoMapException] with [message] once through [onError] and skips SDK loading.
 */
@Composable
internal fun KakaoMapNoticeSurface(
    modifier: Modifier,
    message: String,
    onError: ((Throwable) -> Unit)?,
) {
    val currentOnError by rememberUpdatedState(onError)

    LaunchedEffect(message) {
        currentOnError?.invoke(KakaoMapException(message))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(NoticeSurfaceBackground)
            .border(1.dp, NoticeSurfaceBorder),
        contentAlignment = Alignment.Center,
    ) {
        KakaoMapNoticeCard(message)
    }
}

/**
 * Compact status card drawn over an empty or failed map surface using only foundation primitives
 * so it remains usable before any Weft design system is installed.
 */
@Composable
internal fun KakaoMapNoticeCard(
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
