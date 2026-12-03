package run.thespot.weft.webview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview

/**
 * Shows a web page in the platform's own web engine.
 *
 * ```kotlin
 * val state = rememberWeftWebViewState("https://thespot.run", key = "docs")
 * val navigator = rememberWeftWebViewNavigator()
 * Column {
 *     WeftWebView(state = state, navigator = navigator, modifier = Modifier.weight(1f))
 *     WeftButton("Back", onClick = { navigator.navigateBack() }, enabled = state.canGoBack)
 * }
 * ```
 *
 * The engine is the one the device already trusts: Android `WebView`, iOS `WKWebView`, and on
 * Desktop the operating system's own view (`WKWebView` on macOS, `WebView2` on Windows, `WebKitGTK`
 * on Linux) hosted inside the Compose window. The browser build renders the page in a frame. Weft
 * ships no browser of its own.
 *
 * A screen that needs its page to survive navigation to another screen passes a [key] to its state.
 * The native view is then kept in [WeftWebViewPool.shared] and re-attached on return, without
 * reloading.
 *
 * Inside a Compose preview the composable draws a placeholder instead of a page, because a preview
 * has no web engine and no network.
 *
 * @param state observable state, normally from [rememberWeftWebViewState].
 * @param modifier size and placement of the view. It fills the space the caller gives it.
 * @param navigator drives this view; the view binds it when attached.
 * @param settings engine settings, read when the platform view is created.
 * @param callbacks page and dialog events.
 * @param jsBridge page-to-app message channel, or `null` for no channel.
 * @param onCreated receives the platform controller once the view exists.
 * @param onDispose runs after the view left the screen, whether it was pooled or destroyed.
 */
@Composable
public fun WeftWebView(
    state: WeftWebViewState,
    modifier: Modifier = Modifier,
    navigator: WeftWebViewNavigator = rememberWeftWebViewNavigator(),
    settings: WeftWebSettings = remember { WeftWebSettings() },
    callbacks: WeftWebViewCallbacks = WeftWebViewCallbacks.Default,
    jsBridge: WeftWebJsBridge? = null,
    onCreated: (WeftWebViewController) -> Unit = {},
    onDispose: () -> Unit = {},
) {
    DisposableEffect(state, navigator) {
        navigator.bind(state)
        onDispose { navigator.unbind(state) }
    }

    if (LocalInspectionMode.current) {
        WeftWebViewPlaceholder(
            state = state,
            modifier = modifier,
            message = "WebView preview: the page loads on a device",
        )
        return
    }

    WeftPlatformWebView(
        state = state,
        navigator = navigator,
        settings = settings,
        callbacks = callbacks,
        jsBridge = jsBridge,
        modifier = modifier,
        onCreated = onCreated,
        onDispose = onDispose,
    )
}

/**
 * The platform view for one screen.
 *
 * Each source set attaches its engine and owns the pooling decision: a view with a key goes back to
 * [WeftWebViewPool.shared] instead of being destroyed.
 */
@Composable
internal expect fun WeftPlatformWebView(
    state: WeftWebViewState,
    navigator: WeftWebViewNavigator,
    settings: WeftWebSettings,
    callbacks: WeftWebViewCallbacks,
    jsBridge: WeftWebJsBridge?,
    modifier: Modifier,
    onCreated: (WeftWebViewController) -> Unit,
    onDispose: () -> Unit,
)

/**
 * What a preview, or a platform without a web engine, draws in place of a page.
 *
 * It draws only foundation primitives so it works before a design system is installed.
 */
@Composable
internal fun WeftWebViewPlaceholder(
    state: WeftWebViewState,
    modifier: Modifier,
    message: String,
) {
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
                text = message,
                style = TextStyle(
                    color = Color(0xFF44505F),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                ),
            )
            BasicText(
                text = state.currentUrl ?: state.lastLoadedUrl ?: "about:blank",
                style = TextStyle(
                    color = Color(0xFF7A8797),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

/** Preview entry point for [WeftWebView]; a preview renders [WeftWebViewPlaceholder]. */
@Preview
@Composable
private fun WeftWebViewPreview() {
    WeftWebView(
        state = rememberWeftWebViewState("https://thespot.run"),
        modifier = Modifier.fillMaxSize(),
    )
}
