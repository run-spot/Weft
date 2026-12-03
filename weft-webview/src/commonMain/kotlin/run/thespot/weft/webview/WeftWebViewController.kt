package run.thespot.weft.webview

/**
 * The platform web engine behind one [WeftWebView] screen.
 *
 * An app receives it from `onCreated`, and the navigator drives it. Platform source sets implement
 * it; a screen never creates one itself.
 *
 * The controller stays valid after its composable leaves the screen when the screen opted into
 * keyed pooling ([WeftWebViewState.key]): [detach] takes the native view off screen but keeps its
 * history, scroll position, and script state, and the next composition of the same key attaches it
 * again. [destroy] is final.
 */
public interface WeftWebViewController {
    /** Engine name for diagnostics: `android-webview`, `ios-wkwebview`, `desktop-wkwebview`, … */
    public val platform: String

    /** Loads [url], replacing the current page. */
    public fun loadUrl(url: String, additionalHttpHeaders: Map<String, String> = emptyMap())

    /** Loads [data] as a document with [baseUrl] for relative links. */
    public fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String)

    /**
     * Loads [url] with [postData] as an HTTP `POST` body.
     *
     * Engines that cannot carry an arbitrary body (the browser's `iframe`) ignore the body and
     * load [url] as a `GET`; they report that through [platform].
     */
    public fun postUrl(url: String, postData: ByteArray?)

    /** Reloads the current page. */
    public fun reload()

    /** Stops the current load, keeping what has arrived. */
    public fun stopLoading()

    /** Goes back in the view's own history. */
    public fun goBack()

    /** Goes forward in the view's own history. */
    public fun goForward()

    /**
     * Runs [script] in the page and reports its result as text.
     *
     * @param callback receives the value as the page stringifies it, or a failure; `null` ignores
     *   the result. Not every engine can report a value: the browser build answers `null`.
     */
    public fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)?)

    /** Captures what the engine can restore later, or `null` when it keeps no such state. */
    public fun saveSnapshot(): WeftWebViewSnapshot?

    /** Restores a snapshot from [saveSnapshot]; `false` when this engine cannot use it. */
    public fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean

    /** Takes the native view off screen without losing its state. */
    public fun detach()

    /** Releases the native view; the controller is unusable afterwards. */
    public fun destroy()
}
