package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameException
import run.thespot.weft.webview.WeftWebViewController

/**
 * Drives one Desktop web view through the Unity WebGL life cycle.
 *
 * It is deliberately free of Compose so a JVM test can replace the web view with a fake host and
 * assert the whole sequence: a message sent before the page loads is held, the build's `ready`
 * report releases it, a hosted page is adopted only once, and quitting happens once. The composable
 * that creates the real web view only forwards three events here - host created, page finished, and
 * the poll tick.
 *
 * @param controller controller of the screen; the page session attaches a [DesktopUnityBridge] to it
 *   as soon as the native view exists.
 * @param web configuration that decides whether the page boots a build itself (four URLs) or hosts
 *   an existing page whose instance we adopt ([UnityWebConfig.hostingUrl]).
 */
internal class DesktopUnityPageSession(
    private val controller: WeftGameController,
    private val web: UnityWebConfig,
) {
    private var host: UnityDesktopHost? = null
    private var bridge: DesktopUnityBridge? = null
    private var pageFinished: Boolean = false
    private var adopted: Boolean = false
    private var adoptAttempts: Int = 0
    private val session = UnityWebBridgeSession(controller) { bridge?.markReady() }

    /** Binds the native web view the composable just created. */
    fun attachHost(controller: WeftWebViewController) {
        attachHost(WebViewUnityDesktopHost(controller))
    }

    /** Binds [newHost]; kept separate so tests can pass a fake page engine. */
    fun attachHost(newHost: UnityDesktopHost) {
        host = newHost
        val newBridge = DesktopUnityBridge(newHost)
        bridge = newBridge
        try {
            controller.attachBridge(newBridge)
        } catch (_: WeftGameException) {
            // The screen closed before the web view appeared; the controller no longer wants a
            // bridge and the host is released with the view.
        }
        if (pageFinished) startPage(newHost)
    }

    /**
     * Called when the web engine finished loading the page.
     *
     * The generated page has already booted its build by the time this fires; a hosted page only
     * needed its document, so the runtime is installed into it here.
     */
    fun onPageFinished() {
        pageFinished = true
        host?.let(::startPage)
    }

    /**
     * Drains the runtime queue and, for a hosted page, adopts the instance the page started.
     *
     * Called on the surface's poll tick. A hosted page may still be loading when its document
     * finishes, so adoption is retried until [ADOPT_ATTEMPTS] ticks have passed; after that the
     * surface reports the one instruction that fixes the page instead of retrying forever.
     */
    fun poll() {
        val current = host ?: return
        if (web.hasHostingPage) adoptIfNeeded(current)
        current.evaluate(UnityWebRuntime.POP_EVENTS_SCRIPT) { raw ->
            if (!raw.isNullOrEmpty()) session.handle(raw)
        }
    }

    private fun startPage(current: UnityDesktopHost) {
        // Installing the runtime into the generated page is a no-op: the page already carries it.
        current.evaluate(UnityWebRuntime.source)
        if (web.hasHostingPage) current.evaluate(UnityWebRuntime.adoptScript())
    }

    private fun adoptIfNeeded(current: UnityDesktopHost) {
        if (adopted || !pageFinished) return
        adoptAttempts += 1
        current.evaluate(UnityWebRuntime.adoptScript()) { result ->
            if (result == HOSTED_PAGE_ADOPTED) adopted = true
        }
        if (adoptAttempts >= ADOPT_ATTEMPTS) {
            adopted = true
            current.evaluate(UnityWebRuntime.reportErrorScript(HOSTED_PAGE_ERROR))
        }
    }

    private companion object {
        /** Ten seconds of poll ticks at 100 ms, enough for a hosted page to finish loading. */
        const val ADOPT_ATTEMPTS: Int = 100

        /** `true` as the page stringifies the adopt call's boolean result. */
        const val HOSTED_PAGE_ADOPTED: String = "true"

        const val HOSTED_PAGE_ERROR: String =
            "The hosted Unity page exposed no unityInstance. Load the Weft Unity runtime from the " +
                "page and call window.__weftUnity.boot(canvasId, configJson), or assign the " +
                "instance createUnityInstance resolves to window.unityInstance."
    }
}
