package run.thespot.weft.map.navermap

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState
import run.thespot.weft.webview.WeftWebSettings
import run.thespot.weft.webview.WeftWebView
import run.thespot.weft.webview.WeftWebViewCallbacks
import run.thespot.weft.webview.WeftWebViewController
import run.thespot.weft.webview.rememberWeftWebViewStateWithHTMLData
import java.awt.EventQueue

/**
 * Hosts the NAVER Maps Web JS v3 SDK page inside Desktop's OS web view (`WeftWebView`).
 *
 * The HTML document is loaded with [webBaseUrl] as its base URL so the OS web engine sends a
 * matching origin/Referer to `oapi.map.naver.com`. The view is unkeyed (`key = null`) so leaving
 * composition destroys the page and its per-screen SDK state rather than pooling it.
 *
 * If the host has no system web engine, `WeftWebView` draws its own unavailable notice card.
 */
@Composable
internal fun NaverMapDesktopWebView(
    ncpKeyId: String,
    webBaseUrl: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
) {
    val html = remember(ncpKeyId) { NaverMapWeb.page(ncpKeyId) }
    val webState = rememberWeftWebViewStateWithHTMLData(
        data = html,
        baseUrl = webBaseUrl,
        key = null,
    )
    val session = remember { NaverMapWebSession(state, callbacks, onError) }
    SideEffect { session.update(state, callbacks, onError) }

    var controller by remember(webState) { mutableStateOf<WeftWebViewController?>(null) }
    var pageFinished by remember(webState) { mutableStateOf(false) }
    var failure by remember(webState) { mutableStateOf<Throwable?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        WeftWebView(
            state = webState,
            modifier = Modifier.fillMaxSize(),
            settings = remember { WeftWebSettings() },
            callbacks = remember(webState) {
                object : WeftWebViewCallbacks {
                    override fun onPageFinished(url: String) {
                        onUiThread { pageFinished = true }
                    }
                }
            },
            onCreated = { created ->
                onUiThread { controller = created }
            },
        )
        failure?.let { error ->
            NaverMapNoticeCard(error.message ?: "NAVER Maps could not start.")
        }
    }

    val payload = remember(state.cameraPosition, state.cameraCommand, content) {
        NaverMapWeb.encodePayload(state, content)
    }

    // Gate on `pageFinished` so the first payload never runs against an empty document before
    // `window.__weftNaverMap` is defined.
    LaunchedEffect(pageFinished, controller, payload) {
        val current = controller ?: return@LaunchedEffect
        if (!pageFinished) return@LaunchedEffect
        current.evaluateJavaScript(NaverMapWeb.applyScript(payload), null)
    }

    LaunchedEffect(pageFinished, controller) {
        val current = controller ?: return@LaunchedEffect
        if (!pageFinished) return@LaunchedEffect
        while (true) {
            delay(NAVER_MAP_EVENT_POLL_MILLIS)
            current.evaluateJavaScript(NaverMapWeb.POP_EVENTS_SCRIPT) { result, _ ->
                if (result.isNullOrEmpty()) return@evaluateJavaScript
                onUiThread {
                    session.handle(NaverMapWeb.decodeEvents(result))
                    if (!session.isReady) {
                        session.failure?.let { failure = it }
                    }
                }
            }
        }
    }
}

private fun onUiThread(action: () -> Unit) {
    if (EventQueue.isDispatchThread()) {
        action()
    } else {
        EventQueue.invokeLater(action)
    }
}
