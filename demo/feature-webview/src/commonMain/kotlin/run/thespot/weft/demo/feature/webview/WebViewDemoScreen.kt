package run.thespot.weft.demo.feature.webview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.webview.WeftWebError
import run.thespot.weft.webview.WeftWebLoadingState
import run.thespot.weft.webview.WeftWebResourceRequest
import run.thespot.weft.webview.WeftWebView
import run.thespot.weft.webview.WeftWebViewCallbacks
import run.thespot.weft.webview.rememberWeftWebViewNavigator
import run.thespot.weft.webview.rememberWeftWebViewState

private const val HomeUrl = "https://www.google.com"

/**
 * The web-view tour: a page in the device's own engine, the history and loading commands around it,
 * JavaScript evaluation, and a live log of the callbacks the engine reports.
 *
 * The engine's surface is the page's fixed viewport, so the web page keeps its share of the height
 * while the commands scroll beside it; scrolling the panel therefore never moves the web page and a
 * pan inside the page never scrolls the commands.
 */
@Composable
internal fun WebViewDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val state = rememberWeftWebViewState(url = HomeUrl, key = "demo-webview")
    val navigator = rememberWeftWebViewNavigator()
    val events = remember { mutableStateListOf<String>() }
    var lastScriptResult by remember { mutableStateOf("") }

    fun log(message: String) {
        events.add(0, message)
        while (events.size > 12) {
            events.removeAt(events.lastIndex)
        }
    }

    val callbacks = remember {
        object : WeftWebViewCallbacks {
            override fun onPageStarted(url: String) {
                log("started $url")
            }

            override fun onPageFinished(url: String) {
                log("finished $url")
            }

            override fun onReceivedTitle(title: String?) {
                log("title ${title ?: "(none)"}")
            }

            override fun onProgressChanged(progress: Int) {
                if (progress == 100) log("progress 100")
            }

            override fun onReceivedError(request: WeftWebResourceRequest, error: WeftWebError) {
                log("error ${error.errorCode} ${error.description}")
            }

            override fun onConsoleMessage(message: run.thespot.weft.webview.WeftWebConsoleMessage) {
                log("console ${message.message}")
            }
        }
    }

    DemoPage(
        title = "Web view",
        subtitle = "WeftWebView hosts the engine the device already trusts: Android WebView and iOS WKWebView.",
        onBack = onBack,
        viewport = {
            WebViewSurface(
                state = state,
                navigator = navigator,
                callbacks = callbacks,
            )
        },
    ) {
        DemoCard(title = "Page") {
            DemoValueRow("address", state.currentUrl ?: HomeUrl)
            Spacer(Modifier.height(6.dp))
            DemoValueRow("title", state.pageTitle ?: "-")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("loading", state.loadingState.describe())
            Spacer(Modifier.height(6.dp))
            DemoValueRow("history", "back ${state.canGoBack} · forward ${state.canGoForward}")
            state.errorsForCurrentRequest.firstOrNull()?.let { error ->
                Spacer(Modifier.height(10.dp))
                DemoPill("error ${error.errorCode}", DemoTone.Error)
            }
        }

        DemoCard(title = "Navigation") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = "Google",
                    onClick = { navigator.loadUrl(HomeUrl) },
                    modifier = Modifier.weight(1f),
                )
                WeftButton(
                    text = "Reload",
                    onClick = { navigator.reload() },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
                WeftButton(
                    text = "Stop",
                    onClick = { navigator.stopLoading() },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = "Back",
                    enabled = state.canGoBack,
                    onClick = { navigator.navigateBack() },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
                WeftButton(
                    text = "Forward",
                    enabled = state.canGoForward,
                    onClick = { navigator.navigateForward() },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            Spacer(Modifier.height(8.dp))
            WeftButton(
                text = "Load a local HTML document",
                onClick = {
                    navigator.loadHtml(
                        html = """
                            <html><body style="font-family:sans-serif;padding:24px">
                            <h1>WeftWebView</h1>
                            <p>This document was handed to the engine as a string.</p>
                            </body></html>
                        """.trimIndent(),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
        }

        DemoCard(
            title = "JavaScript",
            caption = "evaluateJavaScript returns the script result through a callback.",
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = "document.title",
                    onClick = {
                        navigator.evaluateJavaScript("document.title") { result, error ->
                            lastScriptResult = error?.message ?: result ?: "null"
                            log("js title -> $lastScriptResult")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
                WeftButton(
                    text = "1 + 1",
                    onClick = {
                        navigator.evaluateJavaScript("1 + 1") { result, error ->
                            lastScriptResult = error?.message ?: result ?: "null"
                            log("js 1+1 -> $lastScriptResult")
                        }
                    },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            Spacer(Modifier.height(10.dp))
            DemoValueRow("result", lastScriptResult.ifBlank { "-" })
            Spacer(Modifier.height(8.dp))
            WeftButton(
                text = "Log a console message",
                onClick = {
                    navigator.evaluateJavaScript("console.log('hello from Weft')")
                },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
        }

        DemoCard(title = "Callback log") {
            if (events.isEmpty()) {
                WeftText("No callback yet. Load the page or use a command above.", role = WeftTextRole.Caption)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    events.forEach { event ->
                        WeftText(event, role = WeftTextRole.Caption)
                    }
                }
            }
        }
    }
}

/** The engine's surface, sized by the page's viewport share rather than a fixed height. */
@Composable
private fun WebViewSurface(
    state: run.thespot.weft.webview.WeftWebViewState,
    navigator: run.thespot.weft.webview.WeftWebViewNavigator,
    callbacks: WeftWebViewCallbacks,
) {
    WeftSurface(
        modifier = Modifier.fillMaxSize(),
        shape = LocalWeftTheme.current.shapes.large,
    ) {
        WeftWebView(
            state = state,
            navigator = navigator,
            modifier = Modifier.fillMaxSize(),
            callbacks = callbacks,
        )
    }
}

private fun WeftWebLoadingState.describe(): String = when (this) {
    WeftWebLoadingState.Initializing -> "initializing"
    is WeftWebLoadingState.Loading -> "loading ${(progress * 100).toInt()}%"
    WeftWebLoadingState.Finished -> "finished"
}

@Preview
@Composable
private fun WebViewDemoScreenPreview() {
    DemoPreview {
        WebViewDemoScreen(session = remember { DemoSession() }, onBack = {})
    }
}
