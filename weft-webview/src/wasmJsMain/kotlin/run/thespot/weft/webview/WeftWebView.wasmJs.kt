@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.webview

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import kotlinx.coroutines.delay
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js

/**
 * The browser engine: the page runs in a frame the browser already hosts.
 *
 * A Weft app compiled for the Web cannot open a native web view; the browser's own frame is the
 * engine, and the module positions it over the Compose canvas and forwards what the browser lets a
 * page report. Two browser rules are part of the contract rather than surprises:
 *
 * - A site that sends `X-Frame-Options` or a `frame-ancestors` CSP refuses to render in a frame.
 * - A cross-origin frame hides its address, title, and history from the enclosing page, so only a
 *   same-origin page reports navigation state and script results.
 *
 * Script is disabled by removing `allow-scripts` from the frame's sandbox, which is the only way a
 * page can be loaded without executing its script.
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
    val frameId = remember(state) { "weft-webview-${nextFrameId()}" }
    val dispatcher = remember(state, settings, callbacks, jsBridge) {
        WeftWebEventDispatcher(state, callbacks, settings, jsBridge)
    }
    val controller = remember(frameId) { BrowserWebViewController(frameId, dispatcher) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                controller.updateBounds(bounds.left, bounds.top, bounds.width, bounds.height)
            },
    )

    DisposableEffect(frameId) {
        controller.create(state, settings)
        state.attachController(controller)
        state.initialLoad()?.let { state.dispatch(it) }
        onCreated(controller)
        onDispose {
            state.detachController(controller)
            controller.destroy()
            onDispose()
        }
    }

    LaunchedEffect(frameId) {
        while (true) {
            delay(MESSAGE_POLL_MILLIS)
            controller.drainMessages()
        }
    }
}

private const val MESSAGE_POLL_MILLIS = 120L

private var frameCounter = 0

private fun nextFrameId(): Int {
    frameCounter += 1
    return frameCounter
}

/** Drives one frame from Kotlin. */
internal class BrowserWebViewController(
    private val frameId: String,
    private val dispatcher: WeftWebEventDispatcher,
) : WeftWebViewController {

    override val platform: String = "browser-iframe"

    private var created = false
    private var currentUrl: String? = null

    fun create(state: WeftWebViewState, settings: WeftWebSettings) {
        if (created) return
        val sandbox = buildString {
            append("allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox")
            if (settings.javaScriptEnabled) append(" allow-scripts")
        }
        val url = (state.content as? WeftWebContent.Url)?.url.orEmpty()
        createFrame(frameId, url, sandbox)
        created = true
        val data = state.content as? WeftWebContent.Data
        if (data != null) {
            loadHtml(data.html, data.baseUrl, data.mimeType, data.encoding)
        }
    }

    fun updateBounds(left: Float, top: Float, width: Float, height: Float) {
        if (!created) return
        updateFrameBounds(frameId, left.toString(), top.toString(), width.toString(), height.toString())
    }

    /** Forwards the messages the frame posted since the last poll. */
    fun drainMessages() {
        if (!created) return
        var guard = 0
        while (guard < 32) {
            val payload = nextIncomingMessage() ?: return
            dispatcher.jsMessage(payload)
            guard++
        }
    }

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        if (!created) return
        currentUrl = url
        // A frame navigation cannot carry extra headers; the browser sends its own request.
        navigateFrame(frameId, url)
        dispatcher.pageStarted(url)
        dispatcher.urlChanged(url)
        dispatcher.history(canGoBack = false, canGoForward = false)
    }

    override fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String) {
        if (!created) return
        loadFrameHtml(frameId, data, baseUrl.orEmpty())
        dispatcher.pageFinished(baseUrl ?: "about:srcdoc")
        dispatcher.urlChanged(baseUrl)
    }

    override fun postUrl(url: String, postData: ByteArray?) {
        // A frame cannot submit an arbitrary body; the address loads as a plain navigation.
        loadUrl(url, emptyMap())
    }

    override fun reload() {
        if (!created) return
        frameCommand(frameId, "reload")
    }

    override fun stopLoading() {
        if (!created) return
        frameCommand(frameId, "stop")
    }

    override fun goBack() {
        if (!created) return
        frameCommand(frameId, "back")
    }

    override fun goForward() {
        if (!created) return
        frameCommand(frameId, "forward")
    }

    override fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)?) {
        if (!created) return
        frameCommand(frameId, "eval:$script")
        callback?.invoke(
            null,
            UnsupportedOperationException(
                "a browser frame does not expose a script result to the page that hosts it",
            ),
        )
    }

    override fun saveSnapshot(): WeftWebViewSnapshot? {
        val url = currentUrl ?: return null
        return WeftWebViewSnapshot(platform, url.encodeToByteArray())
    }

    override fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean {
        if (snapshot.platform != platform) return false
        val url = snapshot.payload.decodeToString()
        if (url.isBlank()) return false
        loadUrl(url, emptyMap())
        return true
    }

    override fun detach() = Unit

    override fun destroy() {
        if (!created) return
        removeFrame(frameId)
        created = false
    }
}

// Browser side. Each helper is one expression so Kotlin/Wasm can embed it directly.

private fun createFrame(id: String, url: String, sandbox: String) {
    js(
        """(function(){
            var frame = document.getElementById(id);
            if (!frame) {
                frame = document.createElement('iframe');
                frame.id = id;
                frame.style.position = 'fixed';
                frame.style.border = '0';
                frame.style.background = 'white';
                frame.style.zIndex = '1';
                document.body.appendChild(frame);
                window.addEventListener('message', function(event) {
                    var current = document.getElementById(id);
                    if (!current || event.source !== current.contentWindow) return;
                    var inbox = window.__weftInbox || (window.__weftInbox = []);
                    inbox.push(typeof event.data === 'string' ? event.data : JSON.stringify(event.data));
                });
            }
            frame.setAttribute('sandbox', sandbox);
            if (url) frame.src = url;
        })()""",
    )
}

private fun updateFrameBounds(id: String, left: String, top: String, width: String, height: String) {
    js(
        """(function(){
            var frame = document.getElementById(id);
            if (!frame) return;
            frame.style.left = left + 'px';
            frame.style.top = top + 'px';
            frame.style.width = width + 'px';
            frame.style.height = height + 'px';
        })()""",
    )
}

private fun navigateFrame(id: String, url: String) {
    js(
        """(function(){
            var frame = document.getElementById(id);
            if (frame) frame.src = url;
        })()""",
    )
}

private fun loadFrameHtml(id: String, html: String, baseUrl: String) {
    js(
        """(function(){
            var frame = document.getElementById(id);
            if (!frame) return;
            var base = baseUrl ? '<base href="' + baseUrl.replace(/"/g, '&quot;') + '">' : '';
            frame.srcdoc = base + html;
        })()""",
    )
}

private fun frameCommand(id: String, command: String) {
    js(
        """(function(){
            var frame = document.getElementById(id);
            if (!frame || !frame.contentWindow) return;
            var target = frame.contentWindow;
            try {
                if (command === 'reload') target.location.reload();
                else if (command === 'stop') target.stop();
                else if (command === 'back') target.history.back();
                else if (command === 'forward') target.history.forward();
                else if (command.indexOf('eval:') === 0) {
                    target.postMessage({ weft: 'evaluate', script: command.substring(5) }, '*');
                }
            } catch (error) {
                if (command.indexOf('eval:') === 0) {
                    target.postMessage({ weft: 'evaluate', script: command.substring(5) }, '*');
                }
            }
        })()""",
    )
}

private fun removeFrame(id: String) {
    js(
        """(function(){
            var frame = document.getElementById(id);
            if (frame) frame.remove();
        })()""",
    )
}

private fun nextIncomingMessage(): String? =
    js("(function(){ var inbox = window.__weftInbox; if (!inbox || inbox.length === 0) return null; return inbox.shift(); })()")
