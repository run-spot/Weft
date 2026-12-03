package run.thespot.weft.webview.desktop

import com.sun.jna.Pointer
import run.thespot.weft.webview.WeftNavigationDecision
import run.thespot.weft.webview.WeftWebError
import run.thespot.weft.webview.WeftWebErrorCategory
import run.thespot.weft.webview.WeftWebEventDispatcher
import run.thespot.weft.webview.WeftWebJsBridge
import run.thespot.weft.webview.WeftWebResourceRequest
import run.thespot.weft.webview.WeftWebSettings
import run.thespot.weft.webview.WeftWebViewCallbacks
import run.thespot.weft.webview.WeftWebViewController
import run.thespot.weft.webview.WeftWebViewSnapshot
import run.thespot.weft.webview.desktop.desktopFrame
import run.thespot.weft.webview.desktop.mac.MacOsDelegate
import run.thespot.weft.webview.desktop.mac.MacOsWebViewTarget
import run.thespot.weft.webview.desktop.mac.NavigationAction
import run.thespot.weft.webview.desktop.objc.NSRect
import run.thespot.weft.webview.desktop.objc.Objc
import java.awt.Component
import java.awt.Toolkit
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.SwingUtilities
import javax.swing.Timer

/**
 * The macOS engine: the operating system's `WKWebView`, hosted as a subview of the Compose window.
 *
 * This is the Tauri model — the app ships no browser, and the page runs in the same WebKit build the
 * system updates. The native view is placed under the AWT component Compose lays out, and its frame
 * follows the component through a Swing timer plus component events.
 *
 * The whole class runs on the AWT event thread, which is AppKit's main thread on macOS.
 */
internal class MacOsWkWebViewEngine : JvmWebViewEngine {
    override val platform: String = "desktop-wkwebview"

    /** Why the last [create] returned `null`, for the fallback card. */
    var lastFailure: String? = null
        private set

    override fun availability(): JvmWebViewAvailability {
        val os = System.getProperty("os.name").orEmpty().lowercase()
        if (!os.contains("mac") && !os.contains("darwin")) {
            return JvmWebViewAvailability.Unavailable("WKWebView is only available on macOS (host: $os)")
        }
        return try {
            Objc.loadFramework("AppKit")
            Objc.loadFramework("WebKit")
            if (Objc.cls("WKWebView") == null) {
                JvmWebViewAvailability.Unavailable("the WebKit framework did not provide WKWebView")
            } else {
                JvmWebViewAvailability.Available
            }
        } catch (failure: Throwable) {
            JvmWebViewAvailability.Unavailable(
                "the system WebKit framework could not be loaded: ${failure.message ?: failure::class.simpleName}",
            )
        }
    }

    override fun unavailableReason(): String =
        (availability() as? JvmWebViewAvailability.Unavailable)?.reason ?: "WKWebView is unavailable"

    override fun create(
        container: Component,
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ): WeftWebViewController? {
        if (availability() !is JvmWebViewAvailability.Available) return null
        return try {
            MacOsWebViewController(container, dispatcher, settings, jsBridge)
        } catch (failure: Throwable) {
            lastFailure = failure.message ?: failure::class.simpleName
            null
        }
    }
}

/**
 * One `WKWebView` bound to a screen.
 *
 * KVO reports progress, title, history, and address; the navigation delegate reports
 * start/finish/failure and asks the screen for every navigation decision; the UI delegate answers
 * script dialogs; and one script message handler carries the app's JavaScript bridge plus the two
 * internal channels the engine needs (script results and console output).
 */
internal class MacOsWebViewController(
    private val container: Component,
    private val dispatcher: WeftWebEventDispatcher,
    private val settings: WeftWebSettings,
    private val jsBridge: WeftWebJsBridge?,
) : WeftWebViewController, JvmReattachableController, MacOsWebViewTarget {

    override val platform: String = PLATFORM

    private val webView: Pointer
    private val delegate: MacOsDelegate
    private val pendingEvaluations = ConcurrentHashMap<String, (String?, Throwable?) -> Unit>()
    private val evaluationCounter = AtomicInteger()
    private var window: Pointer? = null
    private var frameTimer: Timer? = null
    private var attached = false
    private var destroyed = false

    /** Set when the app's own JavaScript bridge name collides with an engine channel. */
    private val bridgeEnabled: Boolean = jsBridge != null && settings.javaScriptEnabled

    init {
        Objc.loadFramework("AppKit")
        Objc.loadFramework("WebKit")

        val configuration = Objc.newObject("WKWebViewConfiguration")
            ?: error("WKWebViewConfiguration could not be created")
        configure(configuration)
        val contentController = Objc.send(configuration, "userContentController")
            ?: error("WKUserContentController is missing")

        delegate = MacOsDelegate.create(this)
        if (bridgeEnabled) {
            jsBridge?.let {
                Objc.send(contentController, "addScriptMessageHandler:name:", delegate.instance, Objc.str(it.name))
            }
        }
        if (settings.javaScriptEnabled) {
            Objc.send(contentController, "addScriptMessageHandler:name:", delegate.instance, Objc.str(EVAL_HANDLER))
        }
        if (settings.consoleLoggingEnabled && settings.javaScriptEnabled) {
            Objc.send(contentController, "addScriptMessageHandler:name:", delegate.instance, Objc.str(CONSOLE_HANDLER))
            Objc.send(contentController, "addUserScript:", consoleUserScript())
        }

        webView = Objc.sendRect(
            Objc.alloc("WKWebView") ?: error("WKWebView could not be allocated"),
            "initWithFrame:configuration:",
            NSRect(0.0, 0.0, 1.0, 1.0),
            configuration,
        ) ?: error("WKWebView could not be created")

        Objc.send(webView, "setNavigationDelegate:", delegate.instance)
        Objc.send(webView, "setUIDelegate:", delegate.instance)
        settings.userAgent?.let { Objc.sendString(webView, "setCustomUserAgent:", it) }
        Objc.sendBoolean(webView, "setAllowsMagnification:", settings.supportZoom)

        observeBrowserState()
        startFrameTimer()
        ensureAttached()
        syncFrame()
    }

    // MARK: - Configuration

    private fun configure(configuration: Pointer) {
        if (!settings.domStorageEnabled) {
            val store = Objc.send(Objc.cls("WKWebsiteDataStore")!!, "nonPersistentDataStore")
            if (store != null) Objc.send(configuration, "setWebsiteDataStore:", store)
        }
        val mediaTypesRequiringGesture = if (settings.mediaPlaybackRequiresUserGesture) 3L else 0L
        Objc.setLong(configuration, "setMediaTypesRequiringUserActionForPlayback:", mediaTypesRequiringGesture)

        val preferences = Objc.send(configuration, "defaultWebpagePreferences")
        if (preferences != null) {
            Objc.sendBoolean(preferences, "setAllowsContentJavaScript:", settings.javaScriptEnabled)
        }
    }

    /**
     * Console capture is a user script rather than a native hook, because `WKWebView` exposes no
     * console callback on macOS.
     */
    private fun consoleUserScript(): Pointer {
        val source = buildString {
            append("(function(){var levels=['log','info','warn','error','debug'];")
            append("levels.forEach(function(level){var original=console[level];")
            append("console[level]=function(){try{")
            append("var text=Array.prototype.map.call(arguments,function(value){return String(value)}).join(' ');")
            append("window.webkit.messageHandlers.").append(CONSOLE_HANDLER)
            append(".postMessage(level+'\\u0001'+encodeURIComponent(text))}catch(e){};")
            append("original.apply(console,arguments)}})})()")
        }
        return UserScriptFactory.create(Objc.str(source)) ?: error("WKUserScript could not be created")
    }

    private fun observeBrowserState() {
        OBSERVED_KEYS.forEach { key ->
            Objc.addObserver(webView, delegate.instance, key, 1L)
        }
    }

    // MARK: - Geometry

    /**
     * Finds the window and adds the native view once the composition has a window.
     *
     * A `SwingPanel` factory can run before the window exists, so the frame timer retries: the
     * native view joins the window as soon as there is one.
     */
    private fun ensureAttached() {
        if (attached || destroyed) return
        val awtWindow = SwingUtilities.getWindowAncestor(container) ?: return
        val host = window ?: findWindow(windowTitle(awtWindow))
        if (host != null) window = host
        val resolved = host ?: return
        val content = Objc.send(resolved, "contentView") ?: return
        Objc.send(content, "addSubview:", webView)
        attached = true
    }

    private fun windowTitle(window: java.awt.Window): String? = when (window) {
        is java.awt.Frame -> window.title
        is java.awt.Dialog -> window.title
        else -> null
    }

    private fun findWindow(title: String?): Pointer? {
        val app = Objc.cls("NSApplication")?.let { Objc.send(it, "sharedApplication") } ?: return null
        val windows = Objc.arrayObjects(Objc.send(app, "windows"))
        if (windows.isEmpty()) return null
        if (!title.isNullOrBlank()) {
            windows.firstOrNull { Objc.string(Objc.send(it, "title")) == title }?.let { return it }
        }
        Objc.send(app, "keyWindow")?.takeIf { Pointer.nativeValue(it) != 0L }?.let { return it }
        Objc.send(app, "mainWindow")?.takeIf { Pointer.nativeValue(it) != 0L }?.let { return it }
        return windows.first()
    }

    private fun startFrameTimer() {
        if (frameTimer != null) return
        frameTimer = Timer(FRAME_SYNC_MILLIS) { syncFrame() }.apply {
            isRepeats = true
            start()
        }
    }

    private fun stopFrameTimer() {
        frameTimer?.stop()
        frameTimer = null
    }

    /**
     * Places the native view over the AWT component that Compose laid out.
     *
     * AWT reports the same points as AppKit, and the AWT window bounds give the window's bottom edge
     * in AppKit's bottom-left origin, so the frame is arithmetic instead of a platform query.
     */
    internal fun syncFrame() {
        ensureAttached()
        val awtWindow = SwingUtilities.getWindowAncestor(container)
        val visible = attached && awtWindow != null && container.isShowing && container.width > 0 && container.height > 0
        Objc.sendBoolean(webView, "setHidden:", !visible)
        if (!visible || awtWindow == null) return
        val location = container.locationOnScreen ?: return
        val frame = desktopFrame(
            windowX = awtWindow.x,
            windowY = awtWindow.y,
            windowHeight = awtWindow.height,
            screenHeight = Toolkit.getDefaultToolkit().screenSize.height,
            componentX = location.x,
            componentY = location.y,
            componentWidth = container.width,
            componentHeight = container.height,
        )
        Objc.sendRect(webView, "setFrame:", NSRect(frame.x, frame.y, frame.width, frame.height))
    }

    override fun reattach(container: Component) {
        if (destroyed) return
        ensureAttached()
        startFrameTimer()
        syncFrame()
    }

    // MARK: - WeftWebViewController

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        val request = request(url) ?: return
        additionalHttpHeaders.forEach { (name, value) ->
            Objc.send(request, "setValue:forHTTPHeaderField:", Objc.str(value), Objc.str(name))
        }
        Objc.send(webView, "loadRequest:", request)
    }

    override fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String) {
        // WKWebView has no encoding or MIME argument; `loadHTMLString` assumes UTF-8 HTML.
        Objc.send(webView, "loadHTMLString:baseURL:", Objc.str(data), baseUrl?.let { Objc.str(it) })
    }

    override fun postUrl(url: String, postData: ByteArray?) {
        val request = Objc.send(
            Objc.alloc("NSMutableURLRequest") ?: return,
            "initWithURL:",
            urlPointer(url) ?: return,
        ) ?: return
        Objc.sendString(request, "setHTTPMethod:", "POST")
        val body = postData ?: ByteArray(0)
        Objc.send(request, "setHTTPBody:", Objc.data(body))
        Objc.send(request, "setValue:forHTTPHeaderField:", Objc.str("application/x-www-form-urlencoded"), Objc.str("Content-Type"))
        Objc.send(webView, "loadRequest:", request)
    }

    override fun reload() {
        Objc.send(webView, "reload")
    }

    override fun stopLoading() {
        Objc.send(webView, "stopLoading")
    }

    override fun goBack() {
        Objc.send(webView, "goBack")
    }

    override fun goForward() {
        Objc.send(webView, "goForward")
    }

    override fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)?) {
        if (!settings.javaScriptEnabled) {
            callback?.invoke(null, IllegalStateException("JavaScript is disabled by WeftWebSettings"))
            return
        }
        if (callback == null) {
            Objc.send(webView, "evaluateJavaScript:completionHandler:", Objc.str(script), null)
            return
        }
        val token = "eval" + evaluationCounter.incrementAndGet()
        pendingEvaluations[token] = callback
        val wrapped = buildString {
            append("(function(){try{var value=(")
            append(script)
            append(");window.webkit.messageHandlers.").append(EVAL_HANDLER)
            append(".postMessage('").append(token).append("\\u0001ok\\u0001'+encodeURIComponent(value==null?'':String(value)))}")
            append("catch(error){window.webkit.messageHandlers.").append(EVAL_HANDLER)
            append(".postMessage('").append(token).append("\\u0001error\\u0001'+encodeURIComponent(String(error)))}})()")
        }
        Objc.send(webView, "evaluateJavaScript:completionHandler:", Objc.str(wrapped), null)
    }

    override fun saveSnapshot(): WeftWebViewSnapshot? {
        val interaction = Objc.send(webView, "interactionState") ?: return null
        val bytes = Objc.dataBytes(interaction) ?: return null
        return WeftWebViewSnapshot(PLATFORM, bytes)
    }

    override fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean {
        if (snapshot.platform != PLATFORM) return false
        runCatching { Objc.send(webView, "setInteractionState:", Objc.data(snapshot.payload)) }
            .onFailure { return false }
        return true
    }

    override fun detach() {
        if (destroyed) return
        attached = false
        stopFrameTimer()
        runCatching { Objc.void(webView, "removeFromSuperview") }
    }

    override fun destroy() {
        if (destroyed) return
        destroyed = true
        detach()
        OBSERVED_KEYS.forEach { key ->
            runCatching { Objc.removeObserver(webView, delegate.instance, key) }
        }
        Objc.send(webView, "setNavigationDelegate:", null)
        Objc.send(webView, "setUIDelegate:", null)
        val configuration = Objc.send(webView, "configuration")
        val contentController = configuration?.let { Objc.send(it, "userContentController") }
        if (contentController != null) {
            if (bridgeEnabled) jsBridge?.let { Objc.send(contentController, "removeScriptMessageHandlerForName:", Objc.str(it.name)) }
            Objc.send(contentController, "removeScriptMessageHandlerForName:", Objc.str(EVAL_HANDLER))
            Objc.send(contentController, "removeScriptMessageHandlerForName:", Objc.str(CONSOLE_HANDLER))
        }
        pendingEvaluations.clear()
        MacOsDelegate.release(delegate)
        Objc.release(webView)
    }

    // MARK: - MacOsWebViewTarget

    override fun webViewDidStart(url: String?) {
        dispatcher.pageStarted(url ?: dispatcherCurrentUrl() ?: "about:blank")
        publishNavigationState()
    }

    override fun webViewDidFinish(url: String?) {
        dispatcher.pageFinished(url ?: dispatcherCurrentUrl() ?: "about:blank")
        publishNavigationState()
    }

    override fun webViewDidFail(url: String?, description: String?, provisional: Boolean) {
        val failing = url ?: dispatcherCurrentUrl()
        val message = description ?: "The page could not be loaded"
        dispatcher.error(
            WeftWebResourceRequest(failing.orEmpty(), isForMainFrame = true),
            WeftWebError(
                description = message,
                category = if (message.contains("timeout", ignoreCase = true)) {
                    WeftWebErrorCategory.Timeout
                } else {
                    WeftWebErrorCategory.Network
                },
                failingUrl = failing,
            ),
        )
    }

    override fun webViewDecideNavigation(action: Pointer?): Int {
        val request = WeftWebResourceRequest(
            url = NavigationAction.url(action).orEmpty(),
            isForMainFrame = NavigationAction.isForMainFrame(action),
            method = NavigationAction.method(action).ifBlank { "GET" },
        )
        if (request.url.isBlank()) return ALLOW
        return when (dispatcher.shouldOverride(request)) {
            WeftNavigationDecision.Allow -> ALLOW
            WeftNavigationDecision.Cancel, WeftNavigationDecision.OpenExternal -> CANCEL
        }
    }

    override fun webViewObserved(keyPath: String?) {
        when (keyPath) {
            "estimatedProgress" -> dispatcher.progress((Objc.double(webView, "estimatedProgress") * 100).toInt())
            "title" -> dispatcher.title(Objc.string(Objc.send(webView, "title")))
            "canGoBack", "canGoForward" -> publishNavigationState()
            "URL" -> dispatcher.urlChanged(dispatcherCurrentUrl())
        }
    }

    override fun webViewScriptMessage(name: String, body: String?) {
        when (name) {
            EVAL_HANDLER -> handleEvaluationMessage(body)
            CONSOLE_HANDLER -> handleConsoleMessage(body)
            else -> dispatcher.jsMessage(body.orEmpty())
        }
    }

    override fun webViewAlert(message: String?, completion: Pointer?) {
        // A screen answers through onJsAlert; the page resumes either way, which is what WKWebView
        // does when no UI delegate presents a dialog.
        dispatcher.jsAlert(dispatcherCurrentUrl(), message)
        completion?.let { Objc.invokeBlock(it, Void.TYPE) }
    }

    override fun webViewConfirm(message: String?, completion: Pointer?) {
        val block = completion?.let { Objc.copyBlock(it) } ?: return
        var answered = false
        val answeredBlock: (Boolean) -> Unit = { confirmed ->
            if (!answered) {
                answered = true
                Objc.invokeBlock(block, Void.TYPE, if (confirmed) 1.toByte() else 0.toByte())
                Objc.releaseBlock(block)
            }
        }
        val handled = dispatcher.jsConfirm(dispatcherCurrentUrl(), message, answeredBlock)
        if (!handled) answeredBlock(false)
    }

    override fun webViewPrompt(prompt: String?, defaultText: String?, completion: Pointer?) {
        val block = completion?.let { Objc.copyBlock(it) } ?: return
        var answered = false
        val answeredBlock: (String?) -> Unit = { text ->
            if (!answered) {
                answered = true
                Objc.invokeBlock(block, Void.TYPE, text?.let { Objc.str(it) })
                Objc.releaseBlock(block)
            }
        }
        val handled = dispatcher.jsPrompt(dispatcherCurrentUrl(), prompt, defaultText, answeredBlock)
        if (!handled) answeredBlock(defaultText)
    }

    // MARK: - Helpers

    private fun handleEvaluationMessage(body: String?) {
        val parts = body.orEmpty().split('\u0001')
        if (parts.size < 3) return
        val callback = pendingEvaluations.remove(parts[0]) ?: return
        val text = runCatching { URLDecoder.decode(parts[2], "UTF-8") }.getOrDefault(parts[2])
        if (parts[1] == "ok") callback(text, null) else callback(null, IllegalStateException(text))
    }

    private fun handleConsoleMessage(body: String?) {
        val parts = body.orEmpty().split('\u0001')
        if (parts.size < 2) return
        val text = runCatching { URLDecoder.decode(parts[1], "UTF-8") }.getOrDefault(parts[1])
        val level = when (parts[0]) {
            "debug" -> run.thespot.weft.webview.WeftWebConsoleLevel.Debug
            "warn" -> run.thespot.weft.webview.WeftWebConsoleLevel.Warning
            "error" -> run.thespot.weft.webview.WeftWebConsoleLevel.Error
            "info" -> run.thespot.weft.webview.WeftWebConsoleLevel.Info
            else -> run.thespot.weft.webview.WeftWebConsoleLevel.Log
        }
        dispatcher.console(level, text, null, 0)
    }

    private fun publishNavigationState() {
        dispatcher.history(
            Objc.boolean(webView, "canGoBack"),
            Objc.boolean(webView, "canGoForward"),
        )
        dispatcher.urlChanged(dispatcherCurrentUrl())
    }

    private fun dispatcherCurrentUrl(): String? {
        val url = Objc.send(webView, "URL") ?: return null
        return Objc.string(Objc.send(url, "absoluteString"))
    }

    private fun urlPointer(url: String): Pointer? =
        Objc.send(Objc.cls("NSURL")!!, "URLWithString:", Objc.str(url))

    private fun request(url: String): Pointer? {
        val address = urlPointer(url) ?: return null
        return Objc.send(Objc.alloc("NSMutableURLRequest") ?: return null, "initWithURL:", address)
    }

    companion object {
        private const val PLATFORM = "desktop-wkwebview"
        private const val EVAL_HANDLER = "__weftEval"
        private const val CONSOLE_HANDLER = "__weftConsole"
        private const val FRAME_SYNC_MILLIS = 120
        private const val ALLOW = 0
        private const val CANCEL = 1

        private val OBSERVED_KEYS = listOf("estimatedProgress", "title", "canGoBack", "canGoForward", "URL")
    }
}

/** Creates `WKUserScript` with the two scalar arguments the class needs. */
private object UserScriptFactory {
    private interface Init : com.sun.jna.Library {
        fun objc_msgSend(
            receiver: Pointer,
            selector: Pointer,
            source: Pointer?,
            injectionTime: Long,
            forMainFrameOnly: Byte,
        ): Pointer?
    }

    private val init: Init = com.sun.jna.Native.load("objc", Init::class.java)

    fun create(source: Pointer?): Pointer? =
        init.objc_msgSend(
            Objc.alloc("WKUserScript") ?: return null,
            Objc.sel("initWithSource:injectionTime:forMainFrameOnly:"),
            source,
            0L,
            1,
        )
}
