package run.thespot.weft.webview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember

/**
 * Drives one [WeftWebView] screen.
 *
 * Remember it next to the state and pass it to [WeftWebView]; the view binds it to that screen. A
 * navigator created before its view exists keeps the caller's commands and runs them once the view
 * attaches, so a screen can navigate from the first composition or from a background coroutine
 * without waiting for the engine.
 *
 * A navigator bound to a screen that left composition does nothing: commands are kept until the
 * same screen attaches again, which is what a keyed screen expects when it returns.
 */
@Stable
public class WeftWebViewNavigator internal constructor() {
    private var state: WeftWebViewState? = null
    private val pending = mutableListOf<WeftWebQueuedCommand>()

    internal fun bind(target: WeftWebViewState) {
        if (state === target) return
        state = target
        while (pending.isNotEmpty()) {
            target.dispatch(pending.removeAt(0))
        }
    }

    internal fun unbind(target: WeftWebViewState) {
        if (state === target) state = null
    }

    /** Loads [url], replacing the current page. */
    public fun loadUrl(url: String, additionalHttpHeaders: Map<String, String> = emptyMap()) {
        submit(WeftWebQueuedCommand.LoadUrl(url, additionalHttpHeaders))
    }

    /** Loads [html] as a document, with [baseUrl] for relative links. */
    public fun loadHtml(
        html: String,
        baseUrl: String? = null,
        mimeType: String = "text/html",
        encoding: String = "utf-8",
    ) {
        submit(WeftWebQueuedCommand.LoadHtml(html, baseUrl, mimeType, encoding))
    }

    /** Loads [url] with [postData] as an HTTP `POST` body. */
    public fun postUrl(url: String, postData: ByteArray? = null) {
        submit(WeftWebQueuedCommand.PostUrl(url, postData))
    }

    /** Reloads the current page. */
    public fun reload() {
        submit(WeftWebQueuedCommand.Reload)
    }

    /** Stops the current load. */
    public fun stopLoading() {
        submit(WeftWebQueuedCommand.StopLoading)
    }

    /** Goes back in the view's history. */
    public fun navigateBack() {
        submit(WeftWebQueuedCommand.GoBack)
    }

    /** Goes forward in the view's history. */
    public fun navigateForward() {
        submit(WeftWebQueuedCommand.GoForward)
    }

    /**
     * Runs [script] in the page.
     *
     * @param callback receives the page value as text, or the failure. It is called on the engine's
     *   UI thread; not every engine reports a value, so treat `null` as "nothing to report".
     */
    public fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)? = null) {
        submit(WeftWebQueuedCommand.Evaluate(script, callback))
    }

    private fun submit(command: WeftWebQueuedCommand) {
        val target = state
        if (target == null) {
            pending.add(command)
            // Keep only the newest request of the same kind so a screen that navigates before its
            // view exists does not replay every intermediate address.
            val loads = pending.filterIsInstance<WeftWebQueuedCommand.LoadUrl>()
            if (loads.size > 1) pending.removeAll(loads.dropLast(1))
            return
        }
        target.dispatch(command)
    }
}

/** Remembers a [WeftWebViewNavigator] for the current screen. */
@Composable
public fun rememberWeftWebViewNavigator(): WeftWebViewNavigator = remember { WeftWebViewNavigator() }
