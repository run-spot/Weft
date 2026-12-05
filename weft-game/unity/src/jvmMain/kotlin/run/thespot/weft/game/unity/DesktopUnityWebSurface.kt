package run.thespot.weft.game.unity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.webview.WeftWebContent
import run.thespot.weft.webview.WeftWebError
import run.thespot.weft.webview.WeftWebResourceRequest
import run.thespot.weft.webview.WeftWebSettings
import run.thespot.weft.webview.WeftWebView
import run.thespot.weft.webview.WeftWebViewCallbacks
import run.thespot.weft.webview.rememberWeftWebViewNavigatorState
import java.awt.EventQueue

/**
 * Desktop surface that hosts a Unity WebGL build in the operating system's web view.
 *
 * The page is either generated from [UnityWebConfig] - a full-window canvas that boots the four
 * build files - or the [UnityWebConfig.hostingUrl] page the app already serves. `:weft-webview`
 * supplies the native engine (WKWebView, WebView2, WebKitGTK) and draws its own notice when the host
 * has none, so this surface never fails to compose.
 *
 * A Compose HUD drawn after the game surface stays behind the native web view on Desktop, because
 * the OS view is a separate layer: a HUD that must sit above the game belongs in the Unity build on
 * this target.
 */
@Composable
internal fun DesktopUnityWebSurface(
    controller: WeftGameController,
    web: UnityWebConfig,
    modifier: Modifier,
) {
    val content = remember(web) { web.desktopContent() }
    val state = rememberWeftWebViewNavigatorState()
    // The state is created empty and navigated once here, so the surface has a single composable
    // path whether it hosts a generated page or the app's own URL.
    SideEffect { if (state.content != content) state.content = content }

    val pageSession = remember(controller, state) { DesktopUnityPageSession(controller, web) }
    var failure by remember(state) { mutableStateOf<String?>(null) }
    val callbacks = remember(state, pageSession) {
        object : WeftWebViewCallbacks {
            override fun onPageFinished(url: String) {
                onUiThread { pageSession.onPageFinished() }
            }

            override fun onReceivedError(request: WeftWebResourceRequest, error: WeftWebError) {
                onUiThread { failure = error.description }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        WeftWebView(
            state = state,
            modifier = Modifier.fillMaxSize(),
            settings = remember { WeftWebSettings() },
            callbacks = callbacks,
            onCreated = { created -> onUiThread { pageSession.attachHost(created) } },
        )
        failure?.let { message -> UnityWebNoticeCard(message) }
    }

    LaunchedEffect(pageSession) {
        while (true) {
            delay(UnityWebRuntime.EVENT_POLL_MILLIS)
            pageSession.poll()
        }
    }
}

/**
 * What the web view loads for [this] configuration.
 *
 * A hosting URL is loaded as it is. Otherwise the generated page is loaded with
 * [UnityWebConfig.documentBaseUrl] as its base, so the build's `fetch` calls share its origin
 * instead of running from an opaque `about:blank` document.
 */
internal fun UnityWebConfig.desktopContent(): WeftWebContent =
    if (hasHostingPage) {
        WeftWebContent.Url(hostingUrl)
    } else {
        WeftWebContent.Data(html = UnityWebRuntime.page(this), baseUrl = documentBaseUrl())
    }

/** Card shown over the page when the web engine cannot reach it. */
@Composable
private fun UnityWebNoticeCard(message: String) {
    Box(
        modifier = Modifier
            .padding(24.dp)
            .background(Color(0xFF1F2937), RoundedCornerShape(12.dp))
            .border(1.dp, Color(0xFF374151), RoundedCornerShape(12.dp))
            .padding(20.dp),
    ) {
        BasicText(
            text = "The Unity page could not load.\n$message",
            style = TextStyle(color = Color(0xFFE5E7EB), fontSize = 14.sp),
        )
    }
}

/** Runs [action] on the AWT event thread, where the web view reports and Compose Desktop lives. */
private fun onUiThread(action: () -> Unit) {
    if (EventQueue.isDispatchThread()) action() else EventQueue.invokeLater(action)
}
