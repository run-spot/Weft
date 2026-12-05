package run.thespot.weft.map.navermap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState

/**
 * Desktop (`jvm`) NAVER Maps surface backed by the official NAVER Maps Web JS v3 SDK inside the
 * operating system's web view from `:weft-webview`.
 *
 * NAVER Maps ships no Desktop JVM native SDK, so Desktop renders the Web Dynamic Map document
 * under [webBaseUrl]. Because NAVER Cloud Platform authorizes the JS SDK against the page's
 * Referer/origin, the Desktop application must register [webBaseUrl] (for example
 * `https://localhost/` for local runs) as a Web Service URL for the same [ncpKeyId].
 */
@Composable
internal actual fun NaverMapPlatformSurface(
    ncpKeyId: String,
    webBaseUrl: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
) {
    if (ncpKeyId.isBlank()) {
        NaverMapNoticeSurface(
            modifier = modifier,
            message = naverMapMissingNcpKeyId().message.orEmpty(),
            onError = onError,
        )
        return
    }

    NaverMapDesktopWebView(
        ncpKeyId = ncpKeyId,
        webBaseUrl = webBaseUrl,
        state = state,
        content = content,
        modifier = modifier,
        callbacks = callbacks,
        onError = onError,
    )
}
