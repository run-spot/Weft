package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameMessage
import run.thespot.weft.webview.WeftWebViewController

/**
 * The Desktop transport that carries JavaScript into the page hosting the Unity build.
 *
 * It is an interface because the page is only one possible host. A future Desktop backend can render
 * a native Unity player into an offscreen texture - a `.app` build on macOS or a `.exe` on Windows -
 * and drive it through the same [QueuedUnityBridge]; only this interface and one implementation
 * would change, and the surface, the state machine, and the HUD stay exactly as they are.
 */
internal interface UnityDesktopHost {
    /** Engine name for diagnostics: `desktop-wkwebview`, `desktop-webview2`, `desktop-webkitgtk`. */
    val platform: String

    /**
     * Runs [script] in the hosted page.
     *
     * [onResult] receives the value the page stringified, or `null` when the engine could not report
     * one or the evaluation failed; the caller treats `null` as "no answer" rather than as a value.
     */
    fun evaluate(script: String, onResult: ((String?) -> Unit)? = null)
}

/**
 * Host backed by the operating system's own web view from `:weft-webview`.
 *
 * Weft ships no browser: macOS hosts `WKWebView`, Windows hosts WebView2, and Linux hosts
 * WebKitGTK through the system C interfaces. Those engines support WebGL, which is what a Unity
 * WebGL build needs, and the controller's lifetime stays with the [run.thespot.weft.webview.WeftWebViewState]
 * that created it - this host never destroys the native view, so leaving composition is handled in
 * one place.
 */
internal class WebViewUnityDesktopHost(
    private val controller: WeftWebViewController,
) : UnityDesktopHost {
    override val platform: String
        get() = controller.platform

    override fun evaluate(script: String, onResult: ((String?) -> Unit)?) {
        controller.evaluateJavaScript(script) { result, error ->
            onResult?.invoke(if (error == null) result else null)
        }
    }
}

/**
 * Bridge from the Compose HUD to the WebGL build inside the Desktop web view.
 *
 * The page is a separate engine, so delivery is asynchronous: [deliver] hands the message to the
 * runtime, which reports an error through the same queue when Unity rejects it. A message sent
 * before the page finished loading is held by [QueuedUnityBridge].
 */
internal class DesktopUnityBridge(
    private val host: UnityDesktopHost,
) : QueuedUnityBridge() {
    override fun deliver(message: WeftGameMessage) {
        host.evaluate(UnityWebRuntime.sendMessageScript(message), null)
    }

    override fun evaluatePaused(paused: Boolean) {
        host.evaluate(if (paused) UnityWebRuntime.PAUSE_SCRIPT else UnityWebRuntime.RESUME_SCRIPT, null)
    }

    override fun release() {
        host.evaluate(UnityWebRuntime.QUIT_SCRIPT, null)
    }
}
