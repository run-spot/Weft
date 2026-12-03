package run.thespot.weft.webview

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf

/**
 * The observable state of one WebView screen.
 *
 * The state outlives a single composition: a screen that gives it a [key] keeps its native view in
 * [WeftWebViewPool] while the screen is elsewhere, so scroll position, form input, history, and page
 * script state survive a trip to another screen and back.
 *
 * Every property is Compose state, so a screen that reads [isLoading] or [pageTitle] recomposes when
 * the engine reports a change. The properties are read-only from the outside; the engine and the
 * navigator are the only writers.
 */
@Stable
public class WeftWebViewState internal constructor(
    /**
     * Identity used to pool the native view and to keep a snapshot.
     *
     * `null` means the screen is disposable: leaving composition destroys the engine. A non-null key
     * keeps one native view per key in [WeftWebViewPool.shared] (`LRU`, four views by default), so
     * re-entering the same key re-attaches the existing page instead of reloading it.
     */
    public val key: String?,
    initialContent: WeftWebContent,
) {
    private val contentState = mutableStateOf(initialContent)
    private val lastLoadedUrlState = mutableStateOf<String?>(null)
    private val currentUrlState = mutableStateOf<String?>(null)
    private val pageTitleState = mutableStateOf<String?>(null)
    private val loadingStateState = mutableStateOf<WeftWebLoadingState>(WeftWebLoadingState.Initializing)
    private val canGoBackState = mutableStateOf(false)
    private val canGoForwardState = mutableStateOf(false)
    private val errorsState = mutableStateOf<List<WeftWebError>>(emptyList())

    private val queued = mutableListOf<WeftWebQueuedCommand>()
    private var controller: WeftWebViewController? = null
    private var snapshot: WeftWebViewSnapshot? = null

    /** What the view shows. Assigning a new value navigates an attached view. */
    public var content: WeftWebContent
        get() = contentState.value
        set(value) {
            if (value == contentState.value) return
            contentState.value = value
            errorsState.value = emptyList()
            when (value) {
                is WeftWebContent.Url -> dispatch(WeftWebQueuedCommand.LoadUrl(value.url, value.additionalHttpHeaders))
                is WeftWebContent.Data ->
                    dispatch(
                        WeftWebQueuedCommand.LoadHtml(value.html, value.baseUrl, value.mimeType, value.encoding),
                    )
                WeftWebContent.NavigatorOnly -> Unit
            }
        }

    /** The address of the last load the state itself issued, `null` before the first one. */
    public val lastLoadedUrl: String?
        get() = lastLoadedUrlState.value

    /** The address the page currently shows, as the engine reports it (after redirects). */
    public val currentUrl: String?
        get() = currentUrlState.value

    /** The document title, or `null` when the page has none. */
    public val pageTitle: String?
        get() = pageTitleState.value

    /** Load lifecycle of the current request. */
    public val loadingState: WeftWebLoadingState
        get() = loadingStateState.value

    /** Whether a load is still in flight, including before the engine's first report. */
    public val isLoading: Boolean
        get() = loadingStateState.value != WeftWebLoadingState.Finished

    /** Whether the view's own history has a previous entry. */
    public val canGoBack: Boolean
        get() = canGoBackState.value

    /** Whether the view's own history has a next entry. */
    public val canGoForward: Boolean
        get() = canGoForwardState.value

    /** Failures reported for the current request, cleared when the next one starts. */
    public val errorsForCurrentRequest: List<WeftWebError>
        get() = errorsState.value

    /** Identity a snapshot is stored under; `key` when present, otherwise the last address. */
    internal val snapshotKey: String?
        get() = key ?: lastLoadedUrlState.value

    internal val attachedController: WeftWebViewController?
        get() = controller

    /** The load a freshly created or re-attached view must perform, or `null` when it has none. */
    internal fun initialLoad(): WeftWebQueuedCommand? {
        if (lastLoadedUrlState.value != null) return null
        if (queued.isNotEmpty()) return null
        return when (val value = contentState.value) {
            is WeftWebContent.Url -> WeftWebQueuedCommand.LoadUrl(value.url, value.additionalHttpHeaders)
            is WeftWebContent.Data ->
                WeftWebQueuedCommand.LoadHtml(value.html, value.baseUrl, value.mimeType, value.encoding)
            WeftWebContent.NavigatorOnly -> null
        }
    }

    /** Runs [command] now when a view is attached, otherwise on the next attach. */
    internal fun dispatch(command: WeftWebQueuedCommand) {
        queued.add(command)
        drain()
    }

    internal fun attachController(value: WeftWebViewController) {
        controller = value
        drain()
    }

    internal fun detachController(value: WeftWebViewController) {
        if (controller === value) controller = null
    }

    private fun drain() {
        val target = controller ?: return
        while (queued.isNotEmpty()) {
            val command = queued.removeAt(0)
            recordIssue(command)
            when (command) {
                is WeftWebQueuedCommand.LoadUrl -> target.loadUrl(command.url, command.headers)
                is WeftWebQueuedCommand.LoadHtml ->
                    target.loadHtml(command.data, command.baseUrl, command.mimeType, command.encoding)
                is WeftWebQueuedCommand.PostUrl -> target.postUrl(command.url, command.postData)
                WeftWebQueuedCommand.Reload -> target.reload()
                WeftWebQueuedCommand.StopLoading -> target.stopLoading()
                WeftWebQueuedCommand.GoBack -> target.goBack()
                WeftWebQueuedCommand.GoForward -> target.goForward()
                is WeftWebQueuedCommand.Evaluate ->
                    target.evaluateJavaScript(command.script, command.callback)
            }
        }
    }

    private fun recordIssue(command: WeftWebQueuedCommand) {
        when (command) {
            is WeftWebQueuedCommand.LoadUrl -> lastLoadedUrlState.value = command.url
            is WeftWebQueuedCommand.LoadHtml -> lastLoadedUrlState.value = command.baseUrl
            is WeftWebQueuedCommand.PostUrl -> lastLoadedUrlState.value = command.url
            WeftWebQueuedCommand.Reload,
            WeftWebQueuedCommand.StopLoading,
            WeftWebQueuedCommand.GoBack,
            WeftWebQueuedCommand.GoForward,
            is WeftWebQueuedCommand.Evaluate,
            -> return
        }
        errorsState.value = emptyList()
        loadingStateState.value = WeftWebLoadingState.Loading(0f)
    }

    internal fun onPageStarted(url: String) {
        currentUrlState.value = url
        errorsState.value = emptyList()
        loadingStateState.value = WeftWebLoadingState.Loading(0f)
    }

    internal fun onPageFinished(url: String) {
        currentUrlState.value = url
        loadingStateState.value = WeftWebLoadingState.Finished
    }

    internal fun onProgressChanged(progress: Float) {
        loadingStateState.value =
            if (progress >= 1f) WeftWebLoadingState.Finished else WeftWebLoadingState.Loading(progress.coerceIn(0f, 1f))
    }

    internal fun onTitleChanged(title: String?) {
        pageTitleState.value = title
    }

    internal fun onUrlChanged(url: String?) {
        currentUrlState.value = url
    }

    internal fun onHistoryChanged(canGoBack: Boolean, canGoForward: Boolean) {
        canGoBackState.value = canGoBack
        canGoForwardState.value = canGoForward
    }

    internal fun onError(error: WeftWebError) {
        errorsState.value = errorsState.value + error
    }

    /** Stores the snapshot a departing native view captured, keyed for a later restore. */
    internal fun captureSnapshot(source: WeftWebViewController) {
        if (key == null) return
        val captured = source.saveSnapshot() ?: return
        snapshot = captured
        WeftWebViewSnapshots.put(snapshotKey ?: return, captured)
    }

    /** The snapshot a new native view should restore, if any. */
    internal fun pendingSnapshot(): WeftWebViewSnapshot? =
        snapshot ?: snapshotKey?.let { WeftWebViewSnapshots.take(it) }

    internal fun clearSnapshot() {
        snapshot = null
    }

    /** Releases queued work and the platform view this state owns. */
    internal fun release() {
        queued.clear()
        val target = controller ?: return
        controller = null
        target.destroy()
    }
}
