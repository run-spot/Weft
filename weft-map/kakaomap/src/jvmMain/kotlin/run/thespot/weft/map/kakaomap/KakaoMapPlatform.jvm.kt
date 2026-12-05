package run.thespot.weft.map.kakaomap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState

/**
 * Desktop (`jvm`) Kakao Maps surface backed by the official Kakao Maps Web JS SDK inside the
 * operating system's web view from `:weft-webview`.
 *
 * Kakao Maps ships no Desktop JVM native SDK, so Desktop renders the Web JS SDK document under
 * [webBaseUrl]. Because Kakao authorizes the JS SDK against the page's Referer/origin, the
 * Desktop application must register [webBaseUrl] (for example `https://localhost/` for local
 * runs) as a Web platform domain in the Kakao Developers console and supply
 * [KakaoMapConfig.javascriptKey]. [nativeAppKey] is unused on Desktop.
 */
@Composable
internal actual fun KakaoMapPlatformSurface(
    @Suppress("UNUSED_PARAMETER") nativeAppKey: String,
    javascriptKey: String,
    webBaseUrl: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
) {
    if (javascriptKey.isBlank()) {
        KakaoMapNoticeSurface(
            modifier = modifier,
            message = kakaoMapMissingJavascriptKey().message.orEmpty(),
            onError = onError,
        )
        return
    }

    KakaoMapDesktopWebView(
        javascriptKey = javascriptKey,
        webBaseUrl = webBaseUrl,
        state = state,
        content = content,
        modifier = modifier,
        callbacks = callbacks,
        onError = onError,
    )
}
