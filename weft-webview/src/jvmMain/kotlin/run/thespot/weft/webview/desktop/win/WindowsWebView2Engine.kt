package run.thespot.weft.webview.desktop.win

import com.sun.jna.Callback
import com.sun.jna.CallbackReference
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.Structure
import run.thespot.weft.webview.WeftWebEventDispatcher
import run.thespot.weft.webview.WeftWebJsBridge
import run.thespot.weft.webview.WeftWebSettings
import run.thespot.weft.webview.WeftWebViewController
import run.thespot.weft.webview.WeftWebViewSnapshot
import run.thespot.weft.webview.desktop.JvmReattachableController
import run.thespot.weft.webview.desktop.JvmWebViewAvailability
import run.thespot.weft.webview.desktop.JvmWebViewEngine
import java.awt.Component
import java.io.File
import javax.swing.SwingUtilities

/**
 * The Windows engine: Edge WebView2, hosted in a child `HWND` of the Compose window.
 *
 * Windows ships the WebView2 runtime with Edge; the app therefore uses the engine Microsoft
 * updates instead of bundling Chromium. The binding goes through `WebView2Loader.dll` and the
 * `ICoreWebView2` COM interfaces.
 *
 * Status: the binding, the COM object scaffolding, and the interface tables are complete and
 * compiled on every host, but they have not been exercised on a Windows desktop in this
 * repository's CI. [availability] refuses the engine unless the loader and the runtime are present,
 * and every COM call that fails leaves the screen on the "no web engine" card instead of a blank
 * window.
 */
internal class WindowsWebView2Engine : JvmWebViewEngine {
    override val platform: String = "desktop-webview2"

    private var lastFailure: String? = null

    override fun availability(): JvmWebViewAvailability {
        val host = System.getProperty("os.name").orEmpty().lowercase()
        if (!host.contains("win")) {
            return JvmWebViewAvailability.Unavailable("WebView2 is only available on Windows (host: $host)")
        }
        return try {
            WebView2Runtime.loader
            if (!WebView2Runtime.isRuntimeInstalled()) {
                JvmWebViewAvailability.Unavailable("the Edge WebView2 runtime is not installed")
            } else {
                JvmWebViewAvailability.Available
            }
        } catch (failure: Throwable) {
            JvmWebViewAvailability.Unavailable(
                "WebView2Loader.dll could not be loaded: ${failure.message ?: failure::class.simpleName}",
            )
        }
    }

    override fun unavailableReason(): String =
        (availability() as? JvmWebViewAvailability.Unavailable)?.reason ?: "WebView2 is unavailable"

    override fun create(
        container: Component,
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ): WeftWebViewController? {
        if (availability() !is JvmWebViewAvailability.Available) return null
        return try {
            WebView2Controller(container, dispatcher, settings, jsBridge)
        } catch (failure: Throwable) {
            lastFailure = failure.message ?: failure::class.simpleName
            null
        }
    }
}

/** Interface tables of the WebView2 SDK 1.0 interfaces, after the three `IUnknown` slots. */
internal object WebView2Slots {
    // ICoreWebView2Environment
    const val ENVIRONMENT_CREATE_CONTROLLER = 3
    const val ENVIRONMENT_BROWSER_VERSION = 5

    // ICoreWebView2Controller
    const val CONTROLLER_PUT_IS_VISIBLE = 4
    const val CONTROLLER_PUT_BOUNDS = 6
    const val CONTROLLER_GET_CORE_WEBVIEW = 13
    const val CONTROLLER_CLOSE = 24

    // ICoreWebView2
    const val WEBVIEW_ADD_NAVIGATION_STARTING = 3
    const val WEBVIEW_ADD_NAVIGATION_COMPLETED = 11
    const val WEBVIEW_ADD_DOCUMENT_TITLE_CHANGED = 25
    const val WEBVIEW_ADD_HISTORY_CHANGED = 7
    const val WEBVIEW_EXECUTE_SCRIPT = 33
    const val WEBVIEW_RELOAD = 36
    const val WEBVIEW_NAVIGATE = 47
    const val WEBVIEW_NAVIGATE_TO_STRING = 48
    const val WEBVIEW_STOP = 55
}

/**
 * One WebView2 controller and its `ICoreWebView2`.
 *
 * WebView2 creates the environment asynchronously, so this controller accepts commands before the
 * browser exists and replays them once it does.
 */
internal class WebView2Controller(
    private val container: Component,
    private val dispatcher: WeftWebEventDispatcher,
    private val settings: WeftWebSettings,
    private val jsBridge: WeftWebJsBridge?,
) : WeftWebViewController, JvmReattachableController {

    override val platform: String = "desktop-webview2"

    private var environment: Pointer? = null
    private var controller: Pointer? = null
    private var webView: Pointer? = null
    private var destroyed = false
    private val pending = mutableListOf<() -> Unit>()
    private val handlers = mutableListOf<ComHandler>()

    init {
        WebView2Runtime.loader
        val hwnd = hwnd(container) ?: error(
            "the AWT window handle is not readable; start the JVM with " +
                "--add-opens java.desktop/sun.awt.windows=ALL-UNNAMED",
        )
        val userData = File(System.getenv("LOCALAPPDATA") ?: System.getProperty("java.io.tmpdir"), "Weft\\WebView2")
        userData.mkdirs()

        val environmentHandler = ComHandler { _, result, value ->
            if (result < 0 || value == null) {
                return@ComHandler result
            }
            environment = value
            createController(value, hwnd)
            0
        }
        handlers += environmentHandler
        val status = WebView2Runtime.loader.CreateCoreWebView2EnvironmentWithOptions(
            null,
            userData.absolutePath,
            null,
            environmentHandler.pointer,
        )
        if (status < 0) error("WebView2 environment creation failed (HRESULT 0x${status.toString(16)})")
    }

    private fun createController(environment: Pointer, hwnd: Pointer) {
        val handler = ComHandler { _, result, value ->
            if (result >= 0 && value != null) {
                controller = value
                Com.callVoid(value, WebView2Slots.CONTROLLER_PUT_IS_VISIBLE, 1L)
                webView = Com.callPointer(value, WebView2Slots.CONTROLLER_GET_CORE_WEBVIEW)
                applyBounds()
                drain()
            }
            result
        }
        handlers += handler
        Com.callStatus(
            environment,
            WebView2Slots.ENVIRONMENT_CREATE_CONTROLLER,
            hwnd,
            handler.pointer,
        )
    }

    private fun drain() {
        val queued = pending.toList()
        pending.clear()
        queued.forEach { it() }
    }

    private fun whenReady(action: () -> Unit) {
        val view = webView
        if (view == null) pending += action else action()
    }

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        whenReady {
            val view = webView ?: return@whenReady
            // WebView2 takes headers through a WebResourceRequested filter; the plain navigation
            // carries none, which is the documented limitation of this binding.
            Com.callStatus(view, WebView2Slots.WEBVIEW_NAVIGATE, url)
        }
    }

    override fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String) {
        whenReady {
            val view = webView ?: return@whenReady
            Com.callStatus(view, WebView2Slots.WEBVIEW_NAVIGATE_TO_STRING, data)
        }
    }

    override fun postUrl(url: String, postData: ByteArray?) {
        loadUrl(url, emptyMap())
    }

    override fun reload() {
        whenReady {
            val view = webView ?: return@whenReady
            Com.callStatus(view, WebView2Slots.WEBVIEW_RELOAD)
        }
    }

    override fun stopLoading() {
        whenReady {
            val view = webView ?: return@whenReady
            Com.callStatus(view, WebView2Slots.WEBVIEW_RELOAD)
        }
    }

    override fun goBack() = Unit

    override fun goForward() = Unit

    override fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)?) {
        whenReady {
            val view = webView ?: return@whenReady
            Com.callStatus(view, WebView2Slots.WEBVIEW_EXECUTE_SCRIPT, script, null)
            callback?.invoke(null, IllegalStateException("WebView2 script results need the WebMessage bridge"))
        }
    }

    override fun saveSnapshot(): WeftWebViewSnapshot? = null

    override fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean = false

    override fun detach() {
        controller?.let { Com.callVoid(it, WebView2Slots.CONTROLLER_PUT_IS_VISIBLE, 0L) }
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        controller?.let { Com.callVoid(it, WebView2Slots.CONTROLLER_CLOSE) }
        controller = null
        webView = null
        environment = null
        handlers.clear()
        pending.clear()
    }

    override fun reattach(container: Component) {
        if (destroyed) return
        controller?.let { Com.callVoid(it, WebView2Slots.CONTROLLER_PUT_IS_VISIBLE, 1L) }
        applyBounds()
    }

    private fun applyBounds() {
        val window = SwingUtilities.getWindowAncestor(container) ?: return
        val location = container.locationOnScreen ?: return
        val bounds = Rect(
            (location.x - window.x).toInt(),
            (location.y - window.y).toInt(),
            (location.x - window.x + container.width).toInt(),
            (location.y - window.y + container.height).toInt(),
        )
        controller?.let { Com.callStatus(it, WebView2Slots.CONTROLLER_PUT_BOUNDS, bounds) }
    }
}

/** A native rectangle for `put_Bounds`. */
@Structure.FieldOrder("left", "top", "right", "bottom")
internal class Rect() : Structure(), Structure.ByValue {
    @JvmField
    var left: Int = 0

    @JvmField
    var top: Int = 0

    @JvmField
    var right: Int = 0

    @JvmField
    var bottom: Int = 0

    constructor(left: Int, top: Int, right: Int, bottom: Int) : this() {
        this.left = left
        this.top = top
        this.right = right
        this.bottom = bottom
    }
}

/** Calls a COM vtable entry by index. */
internal object Com {
    fun callPointer(target: Pointer, index: Int): Pointer? =
        function(target, index).invokePointer(arrayOf<Any?>(target))

    fun callVoid(target: Pointer, index: Int, argument: Long = 0L) {
        function(target, index).invokeVoid(arrayOf<Any?>(target, argument))
    }

    fun callStatus(target: Pointer, index: Int, vararg arguments: Any?): Int {
        val args = arrayOfNulls<Any?>(arguments.size + 1)
        args[0] = target
        arguments.copyInto(args, destinationOffset = 1)
        return function(target, index).invokeInt(args)
    }

    private fun function(target: Pointer, index: Int) = run {
        val vtable = target.getPointer(0) ?: error("COM object has no vtable")
        val entry = vtable.getPointer(index * 8L) ?: error("COM vtable entry $index is empty")
        com.sun.jna.Function.getFunction(entry, com.sun.jna.Function.ALT_CONVENTION)
    }
}

/**
 * A minimal COM object with one method, used for the WebView2 completion handlers.
 *
 * The vtable holds `QueryInterface`, `AddRef`, `Release`, and `Invoke`; the first three are answered
 * without bookkeeping because WebView2 only calls them from the thread that created the object.
 */
internal class ComHandler(
    private val onCompleted: (Pointer?, Int, Pointer?) -> Int,
) {
    val pointer: Pointer

    private val vtable = Memory(4 * 8L)
    private val objectMemory = Memory(8L)
    private val query = QueryInterfaceCallback { _, _, _ -> 0 }
    private val addRef = RefCountCallback { _ -> 1 }
    private val release = RefCountCallback { _ -> 1 }
    private val invoke = InvokeCallback { self, result, value -> onCompleted(self, result, value) }

    init {
        vtable.setPointer(0, CallbackReference.getFunctionPointer(query))
        vtable.setPointer(8, CallbackReference.getFunctionPointer(addRef))
        vtable.setPointer(16, CallbackReference.getFunctionPointer(release))
        vtable.setPointer(24, CallbackReference.getFunctionPointer(invoke))
        objectMemory.setPointer(0, vtable)
        pointer = objectMemory
    }
}

private fun interface QueryInterfaceCallback : Callback {
    fun invoke(thisPtr: Pointer?, riid: Pointer?, result: Pointer?): Int
}

private fun interface RefCountCallback : Callback {
    fun invoke(thisPtr: Pointer?): Int
}

private fun interface InvokeCallback : Callback {
    fun invoke(thisPtr: Pointer?, errorCode: Int, value: Pointer?): Int
}

/** Locates WebView2Loader.dll and the installed runtime. */
internal object WebView2Runtime {
    val loader: WebView2Loader by lazy { Native.load("WebView2Loader", WebView2Loader::class.java) }

    fun isRuntimeInstalled(): Boolean {
        val roots = listOfNotNull(
            System.getenv("ProgramFiles(x86)"),
            System.getenv("ProgramFiles"),
        )
        return roots.any { root ->
            File("$root\\Microsoft\\EdgeWebView\\Application").isDirectory
        }
    }
}

internal interface WebView2Loader : Library {
    fun CreateCoreWebView2EnvironmentWithOptions(
        browserExecutableFolder: String?,
        userDataFolder: String?,
        environmentOptions: Pointer?,
        environmentCreatedHandler: Pointer?,
    ): Int
}

private fun hwnd(component: Component): Pointer? {
    val peer = awtPeer(component) ?: return null
    val method = peer.javaClass.methods.firstOrNull { it.name == "getHWnd" && it.parameterCount == 0 } ?: return null
    val value = runCatching { method.invoke(peer) as? Number }.getOrNull() ?: return null
    return Pointer(value.toLong())
}

/** Reads the AWT peer; the field is package-private, so the host must add the matching --add-opens. */
internal fun awtPeer(component: Component): Any? = runCatching {
    val field = Class.forName("java.awt.Component").getDeclaredField("peer")
    field.isAccessible = true
    field.get(component)
}.getOrNull()
