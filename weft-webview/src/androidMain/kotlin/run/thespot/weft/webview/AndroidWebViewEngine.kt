package run.thespot.weft.webview

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.content.res.Configuration
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Parcel
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient

/**
 * Mutable indirection between a long-lived pooled [WebView] and the currently attached screen.
 *
 * Clearing [dispatcher] on detach ensures a pooled view holds no reference to a departed screen's
 * state, callbacks, or JavaScript bridge.
 */
internal class AndroidWebViewHolder(
    internal val mainHandler: Handler = Handler(Looper.getMainLooper()),
) {
    @Volatile
    internal var dispatcher: WeftWebEventDispatcher? = null

    @Volatile
    internal var settings: WeftWebSettings = WeftWebSettings()
}

/**
 * Android [WeftWebViewController] backed by [android.webkit.WebView].
 *
 * The underlying [webView] is always constructed with a [MutableContextWrapper] around
 * [Context.getApplicationContext]. While attached, the wrapper's base context is switched to the
 * host [Activity] (when available) so platform dialogs work, and switched back to the application
 * context on [detach] so pooled views never leak an `Activity`.
 */
internal class AndroidWebViewController private constructor(
    internal val webView: WebView,
    private val appContext: Context,
    private val contextWrapper: MutableContextWrapper,
    private val holder: AndroidWebViewHolder,
) : WeftWebViewController {
    override val platform: String = PLATFORM_ID

    private val defaultUserAgent: String? = webView.settings.userAgentString
    private val jsBridgeReceiver = AndroidJsBridgeReceiver(holder)
    private var attachedJsBridgeName: String? = null
    private var memoryCallbacksRegistered: Boolean = false
    private val memoryCallbacks = AndroidWebViewMemoryCallbacks {
        if (!isDestroyed) {
            @Suppress("DEPRECATION")
            webView.freeMemory()
        }
    }

    internal var isDestroyed: Boolean = false
        private set

    internal fun attach(
        compositionContext: Context,
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ) {
        if (isDestroyed) return
        contextWrapper.baseContext = findActivityContext(compositionContext) ?: appContext
        updateBinding(dispatcher = dispatcher, settings = settings, jsBridge = jsBridge)
        registerMemoryCallbacks()
    }

    internal fun updateBinding(
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ) {
        if (isDestroyed) return
        holder.dispatcher = dispatcher
        holder.settings = settings
        applySettings(settings)
        syncJsBridge(settings = settings, jsBridge = jsBridge)
    }

    internal fun syncStateTo(state: WeftWebViewState) {
        if (isDestroyed) return
        state.onUrlChanged(webView.url)
        state.onTitleChanged(webView.title)
        state.onHistoryChanged(webView.canGoBack(), webView.canGoForward())
        val progress = webView.progress
        if (progress >= 100) {
            state.onProgressChanged(1f)
        } else if (progress > 0) {
            state.onProgressChanged(progress / 100f)
        }
    }

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        if (isDestroyed) return
        if (additionalHttpHeaders.isEmpty()) {
            webView.loadUrl(url)
        } else {
            webView.loadUrl(url, additionalHttpHeaders)
        }
    }

    override fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String) {
        if (isDestroyed) return
        webView.loadDataWithBaseURL(baseUrl, data, mimeType, encoding, null)
    }

    override fun postUrl(url: String, postData: ByteArray?) {
        if (isDestroyed) return
        webView.postUrl(url, postData ?: ByteArray(0))
    }

    override fun reload() {
        if (isDestroyed) return
        webView.reload()
    }

    override fun stopLoading() {
        if (isDestroyed) return
        webView.stopLoading()
    }

    override fun goBack() {
        if (isDestroyed) return
        webView.goBack()
    }

    override fun goForward() {
        if (isDestroyed) return
        webView.goForward()
    }

    override fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)?) {
        if (isDestroyed) {
            callback?.invoke(null, IllegalStateException("Android WebView has been destroyed."))
            return
        }
        webView.evaluateJavascript(script) { value ->
            callback?.invoke(value, null)
        }
    }

    override fun saveSnapshot(): WeftWebViewSnapshot? {
        if (isDestroyed) return null
        val bundle = Bundle()
        if (webView.saveState(bundle) == null) return null
        val parcel = Parcel.obtain()
        val bytes = try {
            parcel.writeBundle(bundle)
            parcel.marshall()
        } finally {
            parcel.recycle()
        }
        if (bytes.isEmpty()) return null
        return WeftWebViewSnapshot(platform = platform, payload = bytes)
    }

    override fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean {
        if (isDestroyed) return false
        if (snapshot.platform != platform || snapshot.payload.isEmpty()) return false
        val parcel = Parcel.obtain()
        val bundle = try {
            parcel.unmarshall(snapshot.payload, 0, snapshot.payload.size)
            parcel.setDataPosition(0)
            parcel.readBundle(WebView::class.java.classLoader)
        } catch (_: RuntimeException) {
            null
        } finally {
            parcel.recycle()
        }
        if (bundle == null) return false
        return webView.restoreState(bundle) != null
    }

    override fun detach() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        removeJsBridge()
        unregisterMemoryCallbacks()
        holder.dispatcher = null
        contextWrapper.baseContext = appContext
    }

    override fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        detach()
        webView.webChromeClient = null
        webView.stopLoading()
        webView.destroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun applySettings(settings: WeftWebSettings) {
        val webSettings = webView.settings
        webSettings.javaScriptEnabled = settings.javaScriptEnabled
        webSettings.domStorageEnabled = settings.domStorageEnabled
        webSettings.setSupportZoom(settings.supportZoom)
        webSettings.builtInZoomControls = settings.supportZoom
        webSettings.displayZoomControls = false
        webSettings.allowFileAccess = settings.allowFileAccess
        webSettings.allowContentAccess = settings.allowContentAccess
        webSettings.mixedContentMode = if (settings.mixedContentAllowed) {
            WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        } else {
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }
        webSettings.mediaPlaybackRequiresUserGesture = settings.mediaPlaybackRequiresUserGesture
        webSettings.userAgentString = settings.userAgent ?: defaultUserAgent
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            webSettings.safeBrowsingEnabled = settings.safeBrowsingEnabled
        }
        @Suppress("DEPRECATION")
        webSettings.setGeolocationEnabled(settings.geolocationEnabled)
        webSettings.loadWithOverviewMode = settings.overviewModeEnabled
        webSettings.useWideViewPort = settings.overviewModeEnabled
        webSettings.javaScriptCanOpenWindowsAutomatically = false
        webSettings.setSupportMultipleWindows(false)
    }

    private fun syncJsBridge(settings: WeftWebSettings, jsBridge: WeftWebJsBridge?) {
        val desiredName = if (settings.javaScriptEnabled) jsBridge?.name else null
        if (attachedJsBridgeName == desiredName) return
        removeJsBridge()
        if (desiredName != null) {
            webView.addJavascriptInterface(jsBridgeReceiver, desiredName)
            attachedJsBridgeName = desiredName
        }
    }

    private fun removeJsBridge() {
        val name = attachedJsBridgeName ?: return
        webView.removeJavascriptInterface(name)
        attachedJsBridgeName = null
    }

    private fun registerMemoryCallbacks() {
        if (memoryCallbacksRegistered) return
        appContext.registerComponentCallbacks(memoryCallbacks)
        memoryCallbacksRegistered = true
    }

    private fun unregisterMemoryCallbacks() {
        if (!memoryCallbacksRegistered) return
        appContext.unregisterComponentCallbacks(memoryCallbacks)
        memoryCallbacksRegistered = false
    }

    internal companion object {
        internal const val PLATFORM_ID: String = "android-webview"

        internal fun create(
            context: Context,
            settings: WeftWebSettings,
        ): AndroidWebViewController {
            val appContext = context.applicationContext
            val contextWrapper = MutableContextWrapper(appContext)
            val webView = WebView(contextWrapper).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
            }
            val holder = AndroidWebViewHolder()
            holder.settings = settings
            webView.webViewClient = WeftAndroidWebViewClient(holder)
            webView.webChromeClient = WeftAndroidWebChromeClient(holder)
            return AndroidWebViewController(
                webView = webView,
                appContext = appContext,
                contextWrapper = contextWrapper,
                holder = holder,
            )
        }
    }
}

private class AndroidJsBridgeReceiver(
    private val holder: AndroidWebViewHolder,
) {
    @JavascriptInterface
    fun postMessage(payload: String) {
        holder.mainHandler.post {
            holder.dispatcher?.jsMessage(payload)
        }
    }
}

private class AndroidWebViewMemoryCallbacks(
    private val onLowMemorySignal: () -> Unit,
) : ComponentCallbacks2 {
    override fun onTrimMemory(level: Int) {
        @Suppress("DEPRECATION")
        val threshold = ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        if (level >= threshold) {
            onLowMemorySignal()
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) = Unit

    @Deprecated("Deprecated in Android API 34")
    override fun onLowMemory() {
        onLowMemorySignal()
    }
}

private class WeftAndroidWebViewClient(
    private val holder: AndroidWebViewHolder,
) : WebViewClient() {
    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        if (url != null) {
            holder.dispatcher?.pageStarted(url)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        val dispatcher = holder.dispatcher ?: return
        if (url != null) {
            dispatcher.pageFinished(url)
        }
        if (view != null) {
            dispatcher.history(view.canGoBack(), view.canGoForward())
        }
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val req = request ?: return false
        val weftRequest = req.toWeftRequest() ?: return false
        val decision = holder.dispatcher?.shouldOverride(weftRequest) ?: WeftNavigationDecision.Allow
        return when (decision) {
            WeftNavigationDecision.Allow -> false
            WeftNavigationDecision.Cancel,
            WeftNavigationDecision.OpenExternal,
            -> true
        }
    }

    override fun onReceivedError(
        view: WebView?,
        request: WebResourceRequest?,
        error: WebResourceError?,
    ) {
        val req = request ?: return
        val err = error ?: return
        val weftRequest = req.toWeftRequest() ?: return
        val category = when (err.errorCode) {
            ERROR_TIMEOUT -> WeftWebErrorCategory.Timeout
            ERROR_HOST_LOOKUP,
            ERROR_CONNECT,
            ERROR_IO,
            -> WeftWebErrorCategory.Network
            else -> WeftWebErrorCategory.Unknown
        }
        holder.dispatcher?.error(
            request = weftRequest,
            error = WeftWebError(
                description = err.description?.toString().orEmpty(),
                errorCode = err.errorCode,
                category = category,
                failingUrl = req.url?.toString(),
            ),
        )
    }

    override fun onReceivedHttpError(
        view: WebView?,
        request: WebResourceRequest?,
        errorResponse: WebResourceResponse?,
    ) {
        val req = request ?: return
        val response = errorResponse ?: return
        val weftRequest = req.toWeftRequest() ?: return
        holder.dispatcher?.httpError(
            request = weftRequest,
            response = WeftWebHttpResponse(
                statusCode = response.statusCode,
                description = response.reasonPhrase.orEmpty(),
                url = req.url?.toString(),
            ),
        )
    }

    override fun onReceivedSslError(
        view: WebView?,
        handler: SslErrorHandler?,
        error: SslError?,
    ) {
        handler?.cancel()
        val failingUrl = error?.url ?: view?.url
        val weftRequest = WeftWebResourceRequest(
            url = failingUrl.orEmpty(),
            isForMainFrame = true,
        )
        holder.dispatcher?.sslError(
            request = weftRequest,
            error = WeftWebSslError(
                description = describeSslError(error),
                failingUrl = failingUrl,
            ),
        )
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        val dispatcher = holder.dispatcher ?: return
        if (view != null) {
            dispatcher.history(view.canGoBack(), view.canGoForward())
        }
        dispatcher.urlChanged(view?.url ?: url)
    }
}

private class WeftAndroidWebChromeClient(
    private val holder: AndroidWebViewHolder,
) : WebChromeClient() {
    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        holder.dispatcher?.progress(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        holder.dispatcher?.title(title)
    }

    override fun onJsAlert(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?,
    ): Boolean {
        val handled = holder.dispatcher?.jsAlert(url, message) ?: false
        if (handled) {
            result?.confirm()
            return true
        }
        return false
    }

    override fun onJsConfirm(
        view: WebView?,
        url: String?,
        message: String?,
        result: JsResult?,
    ): Boolean {
        var resolved = false
        val handled = holder.dispatcher?.jsConfirm(url, message) { confirmed ->
            if (!resolved) {
                resolved = true
                if (confirmed) result?.confirm() else result?.cancel()
            }
        } ?: false
        return handled
    }

    override fun onJsPrompt(
        view: WebView?,
        url: String?,
        message: String?,
        defaultValue: String?,
        result: JsPromptResult?,
    ): Boolean {
        var resolved = false
        val handled = holder.dispatcher?.jsPrompt(url, message, defaultValue) { input ->
            if (!resolved) {
                resolved = true
                if (input != null) result?.confirm(input) else result?.cancel()
            }
        } ?: false
        return handled
    }

    override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
        val msg = consoleMessage ?: return false
        val level = when (msg.messageLevel()) {
            ConsoleMessage.MessageLevel.TIP -> WeftWebConsoleLevel.Info
            ConsoleMessage.MessageLevel.LOG -> WeftWebConsoleLevel.Log
            ConsoleMessage.MessageLevel.WARNING -> WeftWebConsoleLevel.Warning
            ConsoleMessage.MessageLevel.ERROR -> WeftWebConsoleLevel.Error
            ConsoleMessage.MessageLevel.DEBUG -> WeftWebConsoleLevel.Debug
            null -> WeftWebConsoleLevel.Log
        }
        holder.dispatcher?.console(
            level = level,
            message = msg.message().orEmpty(),
            sourceId = msg.sourceId(),
            lineNumber = msg.lineNumber(),
        )
        return false
    }

    override fun onPermissionRequest(request: PermissionRequest?) {
        val req = request ?: return
        val resources = req.resources.orEmpty()
        val origin = req.origin?.toString()
        val wantsAudio = PermissionRequest.RESOURCE_AUDIO_CAPTURE in resources
        val wantsVideo = PermissionRequest.RESOURCE_VIDEO_CAPTURE in resources

        val weftPermission = if (wantsAudio || wantsVideo) {
            WeftWebPermissionRequest.Media(
                origin = origin,
                audio = wantsAudio,
                video = wantsVideo,
            )
        } else {
            WeftWebPermissionRequest.Other(
                origin = origin,
                resource = resources.joinToString(separator = ","),
            )
        }

        var resolved = false
        val handled = holder.dispatcher?.permission(weftPermission) { decision ->
            if (!resolved) {
                resolved = true
                when (decision) {
                    WeftWebPermissionDecision.Allow -> req.grant(resources)
                    WeftWebPermissionDecision.Deny -> req.deny()
                }
            }
        } ?: false

        if (!handled && !resolved) {
            resolved = true
            req.deny()
        }
    }

    override fun onGeolocationPermissionsShowPrompt(
        origin: String?,
        callback: GeolocationPermissions.Callback?,
    ) {
        val cb = callback ?: return
        if (!holder.settings.geolocationEnabled) {
            cb.invoke(origin, false, false)
            return
        }
        var resolved = false
        val handled = holder.dispatcher?.permission(WeftWebPermissionRequest.GeoLocation(origin)) { decision ->
            if (!resolved) {
                resolved = true
                cb.invoke(origin, decision == WeftWebPermissionDecision.Allow, false)
            }
        } ?: false

        if (!handled && !resolved) {
            resolved = true
            cb.invoke(origin, false, false)
        }
    }
}

private fun WebResourceRequest.toWeftRequest(): WeftWebResourceRequest? {
    val requestUrl = url?.toString() ?: return null
    return WeftWebResourceRequest(
        url = requestUrl,
        isForMainFrame = isForMainFrame,
        method = (method ?: "GET").uppercase(),
        additionalHttpHeaders = requestHeaders?.toMap().orEmpty(),
        isRedirect = isRedirect,
    )
}

private fun findActivityContext(context: Context): Context? {
    var current: Context? = context
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun describeSslError(error: SslError?): String = when (error?.primaryError) {
    SslError.SSL_NOTYETVALID -> "SSL certificate is not yet valid"
    SslError.SSL_EXPIRED -> "SSL certificate has expired"
    SslError.SSL_IDMISMATCH -> "SSL certificate hostname mismatch"
    SslError.SSL_UNTRUSTED -> "SSL certificate authority is not trusted"
    SslError.SSL_DATE_INVALID -> "SSL certificate date is invalid"
    SslError.SSL_INVALID -> "SSL certificate is invalid"
    else -> "SSL certificate error"
}
