package run.thespot.weft.webview.desktop

import run.thespot.weft.webview.WeftWebEventDispatcher
import run.thespot.weft.webview.WeftWebJsBridge
import run.thespot.weft.webview.WeftWebSettings
import run.thespot.weft.webview.WeftWebViewCallbacks
import run.thespot.weft.webview.WeftWebViewController
import run.thespot.weft.webview.WeftWebViewState
import java.awt.BorderLayout
import java.awt.Color
import javax.swing.JPanel

/**
 * One WebView screen on the Desktop.
 *
 * The host owns the AWT component Compose places in the window and the native view inside it. It is
 * what the pool keeps for a keyed screen: attaching again puts the same native page back without a
 * reload.
 *
 * All calls happen on the AWT event thread, which is also the AppKit main thread on macOS and the
 * thread the Windows and GTK views expect.
 */
internal class JvmWebViewHost(
    private val state: WeftWebViewState,
    private var settings: WeftWebSettings,
    private var callbacks: WeftWebViewCallbacks,
    private var jsBridge: WeftWebJsBridge?,
) {
    val container: JPanel = JPanel(BorderLayout()).apply {
        background = Color.WHITE
        isOpaque = true
    }

    private val engine: JvmWebViewEngine = JvmWebViewEngines.current()
    private var controller: WeftWebViewController? = null

    /** Set when the host cannot show a page; the composable draws the reason instead. */
    var unavailableReason: String? = null
        private set

    var onCreated: ((WeftWebViewController) -> Unit)? = null

    val nativeController: WeftWebViewController?
        get() = controller

    fun attach() {
        if (controller != null) return
        val created = engine.create(container, dispatcher(), settings, jsBridge)
        if (created == null) {
            unavailableReason = engine.unavailableReason()
            return
        }
        controller = created
        state.pendingSnapshot()?.let { snapshot ->
            if (created.restoreSnapshot(snapshot)) state.clearSnapshot()
        }
        state.attachController(created)
        state.initialLoad()?.let { state.dispatch(it) }
        onCreated?.invoke(created)
    }

    /** Puts the same native view back after the screen returned; nothing reloads. */
    fun reattach(existing: WeftWebViewController) {
        controller = existing
        state.attachController(existing)
        (existing as? JvmReattachableController)?.reattach(container)
    }

    fun update(settings: WeftWebSettings, callbacks: WeftWebViewCallbacks, jsBridge: WeftWebJsBridge?) {
        this.settings = settings
        this.callbacks = callbacks
        this.jsBridge = jsBridge
    }

    /** Takes the native view off screen but keeps its state, for the pool. */
    fun detach() {
        val target = controller ?: return
        state.captureSnapshot(target)
        state.detachController(target)
        target.detach()
    }

    /** Releases the native view; the host is unusable afterwards. */
    fun destroy() {
        val target = controller ?: return
        controller = null
        state.detachController(target)
        target.destroy()
    }

    private fun dispatcher(): WeftWebEventDispatcher =
        WeftWebEventDispatcher(state, callbacks, settings, jsBridge)
}
