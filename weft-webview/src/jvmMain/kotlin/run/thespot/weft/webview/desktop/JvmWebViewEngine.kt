package run.thespot.weft.webview.desktop

import run.thespot.weft.webview.WeftWebEventDispatcher
import run.thespot.weft.webview.WeftWebJsBridge
import run.thespot.weft.webview.WeftWebSettings
import run.thespot.weft.webview.WeftWebViewController
import run.thespot.weft.webview.desktop.linux.LinuxWebKitGtkEngine
import run.thespot.weft.webview.desktop.win.WindowsWebView2Engine
import java.awt.Component

/** Whether a host can show a page with its own web engine. */
internal sealed interface JvmWebViewAvailability {
    data object Available : JvmWebViewAvailability

    data class Unavailable(val reason: String) : JvmWebViewAvailability
}

/**
 * Hosts the operating system's web view inside the Compose window.
 *
 * The Desktop build has no browser of its own: each implementation reaches the engine the OS
 * installs and that the user already receives security updates for.
 */
internal interface JvmWebViewEngine {
    /** Engine name reported by [Weft WebViewController.platform]. */
    val platform: String

    /** Whether the engine can be used on this host right now. */
    fun availability(): JvmWebViewAvailability

    /** Reason a host without this engine gives instead of a page. */
    fun unavailableReason(): String

    /**
     * Creates the native view inside [container] and returns its controller, or `null` when the
     * host turned out to be unable to host it (a missing shared library, for example).
     */
    fun create(
        container: Component,
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ): WeftWebViewController?
}

/** A controller that can be put back into a window after a keyed screen returns. */
internal interface JvmReattachableController {
    fun reattach(container: Component)
}

/**
 * Frame of the native view inside its window, in the desktop engine's own coordinates.
 *
 * AWT reports the component and the window in the same points as AppKit, so the macOS engine gets
 * its AppKit frame from arithmetic rather than a platform query. The other engines use the same
 * values for their own hosting rectangle.
 */
internal data class DesktopFrame(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
)

/**
 * Computes where the native view goes.
 *
 * @param windowX window left edge in screen points.
 * @param windowY window top edge in screen points, measured from the top of the screen.
 * @param screenHeight total screen height in points.
 * @param componentX component left edge on screen.
 * @param componentY component top edge on screen, measured from the top of the screen.
 */
internal fun desktopFrame(
    windowX: Int,
    windowY: Int,
    windowHeight: Int,
    screenHeight: Int,
    componentX: Int,
    componentY: Int,
    componentWidth: Int,
    componentHeight: Int,
): DesktopFrame {
    val windowBottom = screenHeight - (windowY + windowHeight)
    return DesktopFrame(
        x = (componentX - windowX).toDouble(),
        y = (screenHeight - componentY - componentHeight - windowBottom).toDouble(),
        width = componentWidth.toDouble(),
        height = componentHeight.toDouble(),
    )
}

/** Picks the engine of the current operating system. */
internal object JvmWebViewEngines {
    fun current(): JvmWebViewEngine = forHost(System.getProperty("os.name").orEmpty())

    /** Picks the engine for a host name, so the mapping is testable without that host. */
    fun forHost(host: String): JvmWebViewEngine {
        val osName = host.lowercase()
        return when {
            osName.contains("mac") || osName.contains("darwin") -> MacOsWkWebViewEngine()
            osName.contains("win") -> WindowsWebView2Engine()
            osName.contains("linux") -> LinuxWebKitGtkEngine()
            else -> UnsupportedJvmWebViewEngine("no desktop web engine is known for \"$host\"")
        }
    }
}

/** A host that has no system web view; it reports why instead of pretending to load a page. */
internal class UnsupportedJvmWebViewEngine(
    private val reason: String,
) : JvmWebViewEngine {
    override val platform: String = "desktop-unsupported"

    override fun availability(): JvmWebViewAvailability = JvmWebViewAvailability.Unavailable(reason)

    override fun unavailableReason(): String = reason

    override fun create(
        container: Component,
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ): WeftWebViewController? = null
}
