package run.thespot.weft.webview

/**
 * Routes an engine event to the state and the screen's callbacks in one place.
 *
 * Every platform adapter calls this instead of touching the state and the callbacks separately, so
 * Android, iOS, Desktop, and the browser report the same sequence for the same page and a screen
 * does not have to know which engine it runs on.
 */
internal class WeftWebEventDispatcher(
    private val state: WeftWebViewState,
    private val callbacks: WeftWebViewCallbacks,
    private val settings: WeftWebSettings,
    private val jsBridge: WeftWebJsBridge?,
) {
    fun pageStarted(url: String) {
        state.onPageStarted(url)
        callbacks.onPageStarted(url)
    }

    fun pageFinished(url: String) {
        state.onPageFinished(url)
        callbacks.onPageFinished(url)
    }

    /** @param percent completion `0..100`. */
    fun progress(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        state.onProgressChanged(clamped / 100f)
        callbacks.onProgressChanged(clamped)
    }

    fun title(title: String?) {
        state.onTitleChanged(title)
        callbacks.onReceivedTitle(title)
    }

    fun urlChanged(url: String?) {
        state.onUrlChanged(url)
    }

    fun history(canGoBack: Boolean, canGoForward: Boolean) {
        state.onHistoryChanged(canGoBack, canGoForward)
    }

    fun error(request: WeftWebResourceRequest, error: WeftWebError) {
        if (request.isForMainFrame) state.onError(error)
        callbacks.onReceivedError(request, error)
    }

    fun httpError(request: WeftWebResourceRequest, response: WeftWebHttpResponse) {
        callbacks.onReceivedHttpError(request, response)
    }

    fun sslError(request: WeftWebResourceRequest, error: WeftWebSslError) {
        if (request.isForMainFrame) {
            state.onError(
                WeftWebError(
                    description = error.description,
                    category = WeftWebErrorCategory.Ssl,
                    failingUrl = error.failingUrl ?: request.url,
                ),
            )
        }
        callbacks.onReceivedSslError(request, error)
    }

    fun console(level: WeftWebConsoleLevel, message: String, sourceId: String?, lineNumber: Int) {
        if (!settings.consoleLoggingEnabled) return
        callbacks.onConsoleMessage(WeftWebConsoleMessage(level, message, sourceId, lineNumber))
    }

    fun jsMessage(payload: String) {
        jsBridge?.onMessage?.invoke(payload)
    }

    fun shouldOverride(request: WeftWebResourceRequest): WeftNavigationDecision =
        callbacks.shouldOverrideUrlLoading(request)

    fun jsAlert(url: String?, message: String?): Boolean = callbacks.onJsAlert(url, message)

    fun jsConfirm(url: String?, message: String?, result: (Boolean) -> Unit): Boolean =
        callbacks.onJsConfirm(url, message, result)

    fun jsPrompt(
        url: String?,
        message: String?,
        defaultValue: String?,
        result: (String?) -> Unit,
    ): Boolean = callbacks.onJsPrompt(url, message, defaultValue, result)

    fun permission(
        request: WeftWebPermissionRequest,
        resolve: (WeftWebPermissionDecision) -> Unit,
    ): Boolean = callbacks.onPermissionRequest(request, resolve)

    /** Default decision used when an engine hands over a navigation with no screen callback. */
    fun allow(): WeftNavigationDecision = WeftNavigationDecision.Allow
}

/**
 * Address rules shared by every engine.
 *
 * The navigator refuses script addresses before they reach an engine, because a `javascript:` URL
 * handed to `loadUrl` executes in the page the app currently trusts. Everything else is passed
 * through: an app that wants a stricter policy overrides
 * [WeftWebViewCallbacks.shouldOverrideUrlLoading].
 */
internal object WeftWebUrls {
    private val scriptSchemes = listOf("javascript:", "vbscript:", "data:text/html;base64,PHNjcmlwd")

    /** Whether [url] is a plain address a screen may navigate to. */
    fun isNavigable(url: String): Boolean {
        val normalized = url.trim().lowercase()
        if (normalized.isEmpty()) return false
        return scriptSchemes.none { normalized.startsWith(it) }
    }

    /** Whether [url] is an `http`/`https` address. */
    fun isWeb(url: String): Boolean {
        val normalized = url.trim().lowercase()
        return normalized.startsWith("http://") || normalized.startsWith("https://")
    }

    /** Whether [url] uses a scheme another application owns (`mailto:`, `tel:`, `intent:`, app links). */
    fun isExternalScheme(url: String): Boolean {
        val normalized = url.trim().lowercase()
        if (normalized.startsWith("about:") || normalized.startsWith("data:")) return false
        return !isWeb(normalized) && !normalized.startsWith("file:")
    }

    /** Returns [url] when a screen may load it, otherwise throws with the reason. */
    fun requireNavigable(url: String): String {
        require(isNavigable(url)) { "refusing to load a script address: $url" }
        return url
    }
}
