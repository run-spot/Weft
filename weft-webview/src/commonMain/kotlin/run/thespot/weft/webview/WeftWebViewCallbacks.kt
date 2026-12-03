package run.thespot.weft.webview

/**
 * Everything a screen can observe about a platform web view.
 *
 * The members mirror the Android `WebViewClient`/`WebChromeClient` and iOS `WKNavigationDelegate`/
 * `WKUIDelegate` callbacks that apply to every platform, named the same way on each engine so one
 * screen behaves the same on Android, iOS, Desktop, and the browser.
 *
 * Every method has a default, so a screen overrides only what it cares about. Defaults are the
 * conservative ones: navigation is allowed, dialogs and permissions fall back to the platform, and
 * nothing is logged.
 *
 * The engine calls these on the platform's UI thread. A callback must not block; start work with a
 * coroutine and answer through the `result`/`resolve` callback it was given.
 */
public interface WeftWebViewCallbacks {
    /** The engine started loading [url] as the page. */
    public fun onPageStarted(url: String) {}

    /** The page at [url] finished loading; subresources may still be arriving. */
    public fun onPageFinished(url: String) {}

    /**
     * Decides what happens to a navigation, before the engine requests it.
     *
     * Returning [WeftNavigationDecision.Allow] is the default, so a screen that only wants to catch
     * app links overrides this and returns [WeftNavigationDecision.Cancel] or
     * [WeftNavigationDecision.OpenExternal] for the addresses it owns.
     */
    public fun shouldOverrideUrlLoading(request: WeftWebResourceRequest): WeftNavigationDecision =
        WeftNavigationDecision.Allow

    /** A request for the page itself failed. Subresource failures do not report here. */
    public fun onReceivedError(request: WeftWebResourceRequest, error: WeftWebError) {}

    /** The server answered a request with an HTTP error status. */
    public fun onReceivedHttpError(request: WeftWebResourceRequest, response: WeftWebHttpResponse) {}

    /** A certificate chain was rejected for [request]. */
    public fun onReceivedSslError(request: WeftWebResourceRequest, error: WeftWebSslError) {}

    /** Load progress changed; `progress` is `0..100`. */
    public fun onProgressChanged(progress: Int) {}

    /** The document title was received, or cleared with `null` when the page has none. */
    public fun onReceivedTitle(title: String?) {}

    /**
     * The page called `alert`.
     *
     * @return `true` when the app showed its own alert and the engine must not show the platform
     *   dialog; `false` (the default) keeps the platform dialog.
     */
    public fun onJsAlert(url: String?, message: String?): Boolean = false

    /**
     * The page called `confirm`.
     *
     * @param result answer the page waits for; call it exactly once, or the page blocks forever.
     * @return `true` when the app took over and will call [result]; `false` keeps the platform
     *   dialog, which answers the page itself.
     */
    public fun onJsConfirm(url: String?, message: String?, result: (Boolean) -> Unit): Boolean = false

    /**
     * The page called `prompt`.
     *
     * @param defaultValue text the page proposed, or `null`.
     * @param result answer the page waits for, `null` for cancel; call it exactly once.
     * @return `true` when the app took over and will call [result]; `false` keeps the platform
     *   dialog.
     */
    public fun onJsPrompt(
        url: String?,
        message: String?,
        defaultValue: String?,
        result: (String?) -> Unit,
    ): Boolean = false

    /** A page console line arrived while [WeftWebSettings.consoleLoggingEnabled] is on. */
    public fun onConsoleMessage(message: WeftWebConsoleMessage) {}

    /**
     * The page requested a protected resource, such as the camera or the location.
     *
     * @param resolve the answer the page waits for; call it exactly once, or the request hangs.
     * @return `true` when the app will answer; `false` (the default) denies the request.
     */
    public fun onPermissionRequest(
        request: WeftWebPermissionRequest,
        resolve: (WeftWebPermissionDecision) -> Unit,
    ): Boolean = false

    /** The engine default: allow navigation, keep platform dialogs, deny permissions. */
    public companion object {
        public val Default: WeftWebViewCallbacks = object : WeftWebViewCallbacks {}
    }
}
