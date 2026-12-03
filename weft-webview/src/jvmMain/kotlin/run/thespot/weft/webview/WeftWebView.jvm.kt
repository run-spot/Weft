package run.thespot.weft.webview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import run.thespot.weft.webview.desktop.JvmWebViewAvailability
import run.thespot.weft.webview.desktop.JvmWebViewEngines
import run.thespot.weft.webview.desktop.JvmWebViewHost
import java.awt.Component

/**
 * Desktop WebView: the operating system's own view inside the Compose window.
 *
 * macOS hosts `WKWebView`, Windows hosts WebView2, and Linux hosts WebKitGTK, all through the system
 * C interfaces. A host that has none of them (an unsupported JVM platform, or a missing shared
 * library) draws the reason and an option to open the address in the system browser instead of
 * failing the composition.
 */
@Composable
internal actual fun WeftPlatformWebView(
    state: WeftWebViewState,
    navigator: WeftWebViewNavigator,
    settings: WeftWebSettings,
    callbacks: WeftWebViewCallbacks,
    jsBridge: WeftWebJsBridge?,
    modifier: Modifier,
    onCreated: (WeftWebViewController) -> Unit,
    onDispose: () -> Unit,
) {
    val engine = remember { JvmWebViewEngines.current() }
    val availability = remember(engine) { engine.availability() }
    if (availability is JvmWebViewAvailability.Unavailable) {
        WeftWebViewUnavailableCard(state, modifier, availability.reason)
        return
    }

    val screen = remember(state) { JvmWebViewScreen(state, settings, callbacks, jsBridge) }
    screen.onCreated = onCreated
    SideEffect { screen.update(settings, callbacks, jsBridge) }

    SwingPanel(
        factory = { screen.component() },
        modifier = modifier,
        update = { screen.update(settings, callbacks, jsBridge) },
    )
    DisposableEffect(screen) {
        onDispose {
            screen.release()
            onDispose()
        }
    }
}

/** Binds one Compose screen to one native host, and decides what the pool keeps. */
private class JvmWebViewScreen(
    private val state: WeftWebViewState,
    private var settings: WeftWebSettings,
    private var callbacks: WeftWebViewCallbacks,
    private var jsBridge: WeftWebJsBridge?,
) {
    var onCreated: (WeftWebViewController) -> Unit = {}
    private var host: JvmWebViewHost? = null
    private var released = false

    fun component(): Component {
        val current = host ?: createHost()
        return current.container
    }

    fun update(settings: WeftWebSettings, callbacks: WeftWebViewCallbacks, jsBridge: WeftWebJsBridge?) {
        this.settings = settings
        this.callbacks = callbacks
        this.jsBridge = jsBridge
        host?.update(settings, callbacks, jsBridge)
    }

    private fun createHost(): JvmWebViewHost {
        val pooled = state.key?.let { WeftWebViewPool.shared.take(it) }
        if (pooled != null) {
            val existing = pooled.handle as JvmWebViewHost
            existing.update(settings, callbacks, jsBridge)
            existing.onCreated = onCreated
            existing.reattach(pooled.controller)
            host = existing
            return existing
        }
        val created = JvmWebViewHost(state, settings, callbacks, jsBridge)
        created.onCreated = onCreated
        host = created
        created.attach()
        return created
    }

    fun release() {
        if (released) return
        released = true
        val current = host ?: return
        host = null
        val controller = current.nativeController
        val key = state.key
        if (key != null && controller != null) {
            current.detach()
            WeftWebViewPool.shared.put(
                WeftPooledEntry(
                    key = key,
                    handle = current,
                    controller = controller,
                    release = {},
                ),
            )
        } else {
            current.destroy()
        }
    }
}

/** Shown when the host has no system web view; it explains why and offers the browser. */
@Composable
private fun WeftWebViewUnavailableCard(
    state: WeftWebViewState,
    modifier: Modifier,
    reason: String,
) {
    val uriHandler = LocalUriHandler.current
    val address = state.lastLoadedUrl ?: (state.content as? WeftWebContent.Url)?.url
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF4F5F7))
            .border(1.dp, Color(0xFFD8DEE6), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Color(0xFFE2E8F0), RoundedCornerShape(10.dp)),
            )
            BasicText(
                text = "This computer has no web engine Weft can host",
                style = TextStyle(color = Color(0xFF44505F), fontSize = 14.sp, textAlign = TextAlign.Center),
            )
            BasicText(
                text = reason,
                style = TextStyle(color = Color(0xFF7A8797), fontSize = 12.sp, textAlign = TextAlign.Center),
            )
            if (address != null) {
                BasicText(
                    text = "Open in browser: $address",
                    modifier = Modifier
                        .clickable { runCatching { uriHandler.openUri(address) } }
                        .padding(4.dp),
                    style = TextStyle(color = Color(0xFF1D4ED8), fontSize = 12.sp, textAlign = TextAlign.Center),
                )
            }
        }
    }
}

/** Preview entry point for the desktop fallback card. */
@Preview
@Composable
private fun WeftWebViewUnavailableCardPreview() {
    WeftWebViewUnavailableCard(
        state = rememberWeftWebViewState("https://thespot.run"),
        modifier = Modifier.fillMaxSize(),
        reason = "the system WebKit framework could not be loaded",
    )
}
