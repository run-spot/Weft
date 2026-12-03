package run.thespot.weft.webview

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.cValue
import kotlinx.cinterop.interpretObjCPointerOrNull
import kotlinx.cinterop.readValue
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectZero
import platform.Foundation.HTTPMethod
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSKeyValueObservingOptionNew
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSOperatingSystemVersion
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSThread
import platform.Foundation.NSURL
import platform.Foundation.NSURLErrorCancelled
import platform.Foundation.NSURLErrorCannotConnectToHost
import platform.Foundation.NSURLErrorCannotFindHost
import platform.Foundation.NSURLErrorClientCertificateRejected
import platform.Foundation.NSURLErrorClientCertificateRequired
import platform.Foundation.NSURLErrorDNSLookupFailed
import platform.Foundation.NSURLErrorDataNotAllowed
import platform.Foundation.NSURLErrorDomain
import platform.Foundation.NSURLErrorFailingURLErrorKey
import platform.Foundation.NSURLErrorFailingURLStringErrorKey
import platform.Foundation.NSURLErrorInternationalRoamingOff
import platform.Foundation.NSURLErrorNetworkConnectionLost
import platform.Foundation.NSURLErrorNotConnectedToInternet
import platform.Foundation.NSURLErrorSecureConnectionFailed
import platform.Foundation.NSURLErrorServerCertificateHasBadDate
import platform.Foundation.NSURLErrorServerCertificateHasUnknownRoot
import platform.Foundation.NSURLErrorServerCertificateNotYetValid
import platform.Foundation.NSURLErrorServerCertificateUntrusted
import platform.Foundation.NSURLErrorTimedOut
import platform.Foundation.addObserver
import platform.Foundation.allHTTPHeaderFields
import platform.Foundation.dataWithBytes
import platform.Foundation.removeObserver
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleCancel
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIApplication
import platform.UIKit.UITextField
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.WebKit.WKAudiovisualMediaTypeAll
import platform.WebKit.WKAudiovisualMediaTypeNone
import platform.WebKit.WKFrameInfo
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKNavigationResponse
import platform.WebKit.WKNavigationResponsePolicy
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUIDelegateProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.objc.class_addMethod
import platform.objc.object_getClass
import platform.objc.sel_registerName
import platform.posix.memcpy

/**
 * Mutable indirection between a long-lived pooled [WKWebView] and the currently attached screen.
 *
 * Delegates retain only this holder rather than the [WKWebView] or controller, preventing retain
 * cycles with [WKUserContentController] and ensuring pooled views hold no screen references.
 */
internal class IosWebViewHolder {
    internal var dispatcher: WeftWebEventDispatcher? = null
}

/**
 * iOS [WeftWebViewController] backed by [WKWebView].
 *
 * Platform notes for [WeftWebSettings]:
 * - [WeftWebSettings.geolocationEnabled] is a documented no-op on iOS: `WKWebView` delegates
 *   location prompts directly to CoreLocation and the operating system's permission sheet.
 * - [WeftWebSettings.mixedContentAllowed] is a documented no-op on iOS: App Transport Security
 *   and WebKit enforce mixed-content rules at the OS/Info.plist level without a per-view toggle.
 * - [WeftWebSettings.allowFileAccess], [WeftWebSettings.allowContentAccess],
 *   [WeftWebSettings.safeBrowsingEnabled], and [WeftWebSettings.overviewModeEnabled] are
 *   Android-specific settings and have no equivalent `WKWebView` configuration.
 */
@OptIn(ExperimentalForeignApi::class)
internal class IosWebViewController private constructor(
    internal val webView: WKWebView,
    private val holder: IosWebViewHolder,
    private val delegate: IosWebViewDelegate,
) : WeftWebViewController {
    override val platform: String = PLATFORM_ID

    private var attachedJsBridgeName: String? = null
    private val kvoTokens = mutableListOf<Pair<String, StableRef<KvoObservation>>>()

    internal var isDestroyed: Boolean = false
        private set

    init {
        registerObservers()
    }

    internal fun attach(
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ) {
        if (isDestroyed) return
        updateBinding(dispatcher = dispatcher, settings = settings, jsBridge = jsBridge)
    }

    internal fun updateBinding(
        dispatcher: WeftWebEventDispatcher,
        settings: WeftWebSettings,
        jsBridge: WeftWebJsBridge?,
    ) {
        if (isDestroyed) return
        holder.dispatcher = dispatcher
        applyLiveSettings(settings)
        syncJsBridge(settings = settings, jsBridge = jsBridge)
    }

    internal fun syncStateTo(state: WeftWebViewState) {
        if (isDestroyed) return
        state.onUrlChanged(webView.URL?.absoluteString)
        state.onTitleChanged(webView.title)
        state.onHistoryChanged(webView.canGoBack, webView.canGoForward)
        val progress = webView.estimatedProgress.toFloat()
        if (progress >= 1f) {
            state.onProgressChanged(1f)
        } else if (progress > 0f) {
            state.onProgressChanged(progress)
        }
    }

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        if (isDestroyed) return
        val nsUrl = NSURL.URLWithString(url) ?: return
        val request = NSMutableURLRequest.requestWithURL(nsUrl)
        additionalHttpHeaders.forEach { (header, value) ->
            request.setValue(value, forHTTPHeaderField = header)
        }
        webView.loadRequest(request)
    }

    override fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String) {
        if (isDestroyed) return
        val nsBaseUrl = baseUrl?.let { NSURL.URLWithString(it) }
        webView.loadHTMLString(data, baseURL = nsBaseUrl)
    }

    override fun postUrl(url: String, postData: ByteArray?) {
        if (isDestroyed) return
        val nsUrl = NSURL.URLWithString(url) ?: return
        val request = NSMutableURLRequest.requestWithURL(nsUrl)
        request.setHTTPMethod("POST")
        request.setHTTPBody((postData ?: ByteArray(0)).toNSData())
        webView.loadRequest(request)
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
            callback?.invoke(null, IllegalStateException("iOS WKWebView has been destroyed."))
            return
        }
        webView.evaluateJavaScript(script) { result, error ->
            if (error != null) {
                callback?.invoke(null, IllegalStateException(error.localizedDescription))
            } else {
                callback?.invoke(result?.toString(), null)
            }
        }
    }

    override fun saveSnapshot(): WeftWebViewSnapshot? {
        if (isDestroyed) return null
        if (!isIos15OrLater()) return null
        val data = webView.interactionState as? NSData ?: return null
        val bytes = data.toByteArray()
        if (bytes.isEmpty()) return null
        return WeftWebViewSnapshot(platform = platform, payload = bytes)
    }

    override fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean {
        if (isDestroyed) return false
        if (snapshot.platform != platform || snapshot.payload.isEmpty()) return false
        if (!isIos15OrLater()) return false
        webView.interactionState = snapshot.payload.toNSData()
        return true
    }

    override fun detach() {
        removeJsBridge()
        holder.dispatcher = null
        webView.removeFromSuperview()
    }

    override fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        detach()
        unregisterObservers()
        webView.stopLoading()
        webView.navigationDelegate = null
        webView.UIDelegate = null
    }

    private fun applyLiveSettings(settings: WeftWebSettings) {
        webView.configuration.defaultWebpagePreferences.allowsContentJavaScript =
            settings.javaScriptEnabled
        webView.customUserAgent = settings.userAgent
        webView.scrollView.pinchGestureRecognizer?.enabled = settings.supportZoom
        // Documented no-ops on iOS:
        // - `geolocationEnabled`: WKWebView relies on iOS CoreLocation system permission prompts.
        // - `mixedContentAllowed`: iOS ATS and WebKit enforce mixed-content policy at the OS level.
    }

    private fun syncJsBridge(settings: WeftWebSettings, jsBridge: WeftWebJsBridge?) {
        val desiredName = if (settings.javaScriptEnabled) jsBridge?.name else null
        if (attachedJsBridgeName == desiredName) return
        removeJsBridge()
        if (desiredName != null) {
            webView.configuration.userContentController.addScriptMessageHandler(
                scriptMessageHandler = delegate,
                name = desiredName,
            )
            attachedJsBridgeName = desiredName
        }
    }

    private fun removeJsBridge() {
        val name = attachedJsBridgeName ?: return
        webView.configuration.userContentController.removeScriptMessageHandlerForName(name)
        attachedJsBridgeName = null
    }

    private fun registerObservers() {
        if (kvoTokens.isNotEmpty()) return
        ensureKvoSelectorRegistered(delegate)
        OBSERVED_KEY_PATHS.forEach { keyPath ->
            val token = StableRef.create(KvoObservation(delegate = delegate, keyPath = keyPath))
            kvoTokens.add(keyPath to token)
            webView.addObserver(
                observer = delegate,
                forKeyPath = keyPath,
                options = NSKeyValueObservingOptionNew,
                context = token.asCPointer(),
            )
        }
    }

    private fun unregisterObservers() {
        if (kvoTokens.isEmpty()) return
        kvoTokens.forEach { (keyPath, token) ->
            webView.removeObserver(
                observer = delegate,
                forKeyPath = keyPath,
                context = token.asCPointer(),
            )
            token.dispose()
        }
        kvoTokens.clear()
    }

    internal companion object {
        internal const val PLATFORM_ID: String = "ios-wkwebview"

        private val OBSERVED_KEY_PATHS = listOf(
            KEY_ESTIMATED_PROGRESS,
            KEY_TITLE,
            KEY_CAN_GO_BACK,
            KEY_CAN_GO_FORWARD,
            KEY_URL,
        )

        internal fun create(settings: WeftWebSettings): IosWebViewController {
            val configuration = WKWebViewConfiguration().apply {
                defaultWebpagePreferences.allowsContentJavaScript = settings.javaScriptEnabled
                preferences.javaScriptCanOpenWindowsAutomatically = false
                allowsInlineMediaPlayback = true
                mediaTypesRequiringUserActionForPlayback =
                    if (settings.mediaPlaybackRequiresUserGesture) {
                        WKAudiovisualMediaTypeAll
                    } else {
                        WKAudiovisualMediaTypeNone
                    }
                websiteDataStore = if (settings.domStorageEnabled) {
                    WKWebsiteDataStore.defaultDataStore()
                } else {
                    WKWebsiteDataStore.nonPersistentDataStore()
                }
            }

            val holder = IosWebViewHolder()
            val delegate = IosWebViewDelegate(holder)
            val webView = WKWebView(
                frame = CGRectZero.readValue(),
                configuration = configuration,
            ).apply {
                customUserAgent = settings.userAgent
                scrollView.pinchGestureRecognizer?.enabled = settings.supportZoom
                navigationDelegate = delegate
                UIDelegate = delegate
            }

            return IosWebViewController(
                webView = webView,
                holder = holder,
                delegate = delegate,
            )
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class IosWebViewDelegate(
    private val holder: IosWebViewHolder,
) : NSObject(),
    WKNavigationDelegateProtocol,
    WKUIDelegateProtocol,
    WKScriptMessageHandlerProtocol {

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didStartProvisionalNavigation: WKNavigation?) {
        val url = webView.URL?.absoluteString ?: return
        holder.dispatcher?.pageStarted(url)
    }

    @ObjCSignatureOverride
    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        val dispatcher = holder.dispatcher ?: return
        val url = webView.URL?.absoluteString
        if (url != null) {
            dispatcher.pageFinished(url)
        }
        dispatcher.history(webView.canGoBack, webView.canGoForward)
    }

    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        didFailNavigation: WKNavigation?,
        withError: NSError,
    ) {
        dispatchNavigationError(webView, withError)
    }

    @ObjCSignatureOverride
    override fun webView(
        webView: WKWebView,
        didFailProvisionalNavigation: WKNavigation?,
        withError: NSError,
    ) {
        dispatchNavigationError(webView, withError)
    }

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val nsRequest = decidePolicyForNavigationAction.request
        val url = nsRequest.URL?.absoluteString.orEmpty()
        val isMainFrame = decidePolicyForNavigationAction.targetFrame?.isMainFrame() ?: true
        val method = (nsRequest.HTTPMethod ?: "GET").uppercase()
        val headers = buildMap<String, String> {
            nsRequest.allHTTPHeaderFields?.forEach { (rawKey, rawValue) ->
                val key = rawKey as? String
                val value = rawValue as? String
                if (key != null && value != null) {
                    put(key, value)
                }
            }
        }
        val weftRequest = WeftWebResourceRequest(
            url = url,
            isForMainFrame = isMainFrame,
            method = method,
            additionalHttpHeaders = headers,
            isRedirect = false,
        )
        val decision = holder.dispatcher?.shouldOverride(weftRequest) ?: WeftNavigationDecision.Allow
        val policy = when (decision) {
            WeftNavigationDecision.Allow -> WKNavigationActionPolicy.WKNavigationActionPolicyAllow
            WeftNavigationDecision.Cancel,
            WeftNavigationDecision.OpenExternal,
            -> WKNavigationActionPolicy.WKNavigationActionPolicyCancel
        }
        invokeOnMainQueue { decisionHandler(policy) }
    }

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationResponse: WKNavigationResponse,
        decisionHandler: (WKNavigationResponsePolicy) -> Unit,
    ) {
        val httpResponse = decidePolicyForNavigationResponse.response as? NSHTTPURLResponse
        if (httpResponse != null && httpResponse.statusCode >= 400L) {
            val url = httpResponse.URL?.absoluteString.orEmpty()
            val request = WeftWebResourceRequest(
                url = url,
                isForMainFrame = decidePolicyForNavigationResponse.isForMainFrame(),
            )
            val response = WeftWebHttpResponse(
                statusCode = httpResponse.statusCode.toInt(),
                description = NSHTTPURLResponse.localizedStringForStatusCode(httpResponse.statusCode),
                url = url.ifEmpty { null },
            )
            holder.dispatcher?.httpError(request, response)
        }
        invokeOnMainQueue {
            decisionHandler(WKNavigationResponsePolicy.WKNavigationResponsePolicyAllow)
        }
    }

    override fun webView(
        webView: WKWebView,
        runJavaScriptAlertPanelWithMessage: String,
        initiatedByFrame: WKFrameInfo,
        completionHandler: () -> Unit,
    ) {
        val url = initiatedByFrame.request.URL?.absoluteString
        val handled = holder.dispatcher?.jsAlert(url, runJavaScriptAlertPanelWithMessage) ?: false
        if (handled) {
            completionHandler()
            return
        }
        presentAlert(
            message = runJavaScriptAlertPanelWithMessage,
            configure = { alert ->
                alert.addAction(
                    UIAlertAction.actionWithTitle(
                        title = "OK",
                        style = UIAlertActionStyleDefault,
                        handler = { _ -> completionHandler() },
                    ),
                )
            },
            onUnableToPresent = { completionHandler() },
        )
    }

    override fun webView(
        webView: WKWebView,
        runJavaScriptConfirmPanelWithMessage: String,
        initiatedByFrame: WKFrameInfo,
        completionHandler: (Boolean) -> Unit,
    ) {
        val url = initiatedByFrame.request.URL?.absoluteString
        var resolved = false
        val resolveOnce: (Boolean) -> Unit = { confirmed ->
            if (!resolved) {
                resolved = true
                completionHandler(confirmed)
            }
        }
        val handled = holder.dispatcher?.jsConfirm(
            url = url,
            message = runJavaScriptConfirmPanelWithMessage,
            result = resolveOnce,
        ) ?: false
        if (handled) return

        presentAlert(
            message = runJavaScriptConfirmPanelWithMessage,
            configure = { alert ->
                alert.addAction(
                    UIAlertAction.actionWithTitle(
                        title = "Cancel",
                        style = UIAlertActionStyleCancel,
                        handler = { _ -> resolveOnce(false) },
                    ),
                )
                alert.addAction(
                    UIAlertAction.actionWithTitle(
                        title = "OK",
                        style = UIAlertActionStyleDefault,
                        handler = { _ -> resolveOnce(true) },
                    ),
                )
            },
            onUnableToPresent = { resolveOnce(false) },
        )
    }

    override fun webView(
        webView: WKWebView,
        runJavaScriptTextInputPanelWithPrompt: String,
        defaultText: String?,
        initiatedByFrame: WKFrameInfo,
        completionHandler: (String?) -> Unit,
    ) {
        val url = initiatedByFrame.request.URL?.absoluteString
        var resolved = false
        val resolveOnce: (String?) -> Unit = { input ->
            if (!resolved) {
                resolved = true
                completionHandler(input)
            }
        }
        val handled = holder.dispatcher?.jsPrompt(
            url = url,
            message = runJavaScriptTextInputPanelWithPrompt,
            defaultValue = defaultText,
            result = resolveOnce,
        ) ?: false
        if (handled) return

        presentAlert(
            message = runJavaScriptTextInputPanelWithPrompt,
            configure = { alert ->
                alert.addTextFieldWithConfigurationHandler { textField ->
                    textField?.text = defaultText
                }
                alert.addAction(
                    UIAlertAction.actionWithTitle(
                        title = "Cancel",
                        style = UIAlertActionStyleCancel,
                        handler = { _ -> resolveOnce(null) },
                    ),
                )
                alert.addAction(
                    UIAlertAction.actionWithTitle(
                        title = "OK",
                        style = UIAlertActionStyleDefault,
                        handler = { _ ->
                            val input = (alert.textFields?.firstOrNull() as? UITextField)?.text
                            resolveOnce(input ?: "")
                        },
                    ),
                )
            },
            onUnableToPresent = { resolveOnce(null) },
        )
    }

    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage,
    ) {
        val payload = didReceiveScriptMessage.body as? String ?: ""
        holder.dispatcher?.jsMessage(payload)
    }

    internal fun onObservedKeyPathChanged(keyPath: String, view: WKWebView) {
        val dispatcher = holder.dispatcher ?: return
        when (keyPath) {
            KEY_ESTIMATED_PROGRESS -> {
                val percent = (view.estimatedProgress * 100.0).toInt().coerceIn(0, 100)
                dispatcher.progress(percent)
            }
            KEY_TITLE -> dispatcher.title(view.title)
            KEY_CAN_GO_BACK, KEY_CAN_GO_FORWARD ->
                dispatcher.history(view.canGoBack, view.canGoForward)
            KEY_URL -> dispatcher.urlChanged(view.URL?.absoluteString)
        }
    }

    private fun dispatchNavigationError(webView: WKWebView, error: NSError) {
        if (error.domain == NSURLErrorDomain && error.code == NSURLErrorCancelled) return
        val dispatcher = holder.dispatcher ?: return
        val failingUrl = (error.userInfo[NSURLErrorFailingURLStringErrorKey] as? String)
            ?: (error.userInfo[NSURLErrorFailingURLErrorKey] as? NSURL)?.absoluteString
            ?: webView.URL?.absoluteString
        val request = WeftWebResourceRequest(
            url = failingUrl.orEmpty(),
            isForMainFrame = true,
        )
        val category = mapErrorCategory(error)
        if (category == WeftWebErrorCategory.Ssl) {
            dispatcher.sslError(
                request = request,
                error = WeftWebSslError(
                    description = error.localizedDescription,
                    failingUrl = failingUrl,
                ),
            )
        } else {
            dispatcher.error(
                request = request,
                error = WeftWebError(
                    description = error.localizedDescription,
                    errorCode = error.code.toInt(),
                    category = category,
                    failingUrl = failingUrl,
                ),
            )
        }
    }
}

private const val KEY_ESTIMATED_PROGRESS = "estimatedProgress"
private const val KEY_TITLE = "title"
private const val KEY_CAN_GO_BACK = "canGoBack"
private const val KEY_CAN_GO_FORWARD = "canGoForward"
private const val KEY_URL = "URL"

private class KvoObservation(
    val delegate: IosWebViewDelegate,
    val keyPath: String,
)

private var kvoSelectorRegistered: Boolean = false

@OptIn(ExperimentalForeignApi::class)
private val kvoObserveImp = staticCFunction<
    COpaquePointer?,
    COpaquePointer?,
    COpaquePointer?,
    COpaquePointer?,
    COpaquePointer?,
    COpaquePointer?,
    Unit,
> { _, _, _, objectPtr, _, contextPtr ->
    if (contextPtr == null || objectPtr == null) return@staticCFunction
    val observation = contextPtr.asStableRef<KvoObservation>().get()
    val view = interpretObjCPointerOrNull<WKWebView>(objectPtr.rawValue) ?: return@staticCFunction
    observation.delegate.onObservedKeyPathChanged(observation.keyPath, view)
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ensureKvoSelectorRegistered(delegate: IosWebViewDelegate) {
    if (kvoSelectorRegistered) return
    val targetClass = object_getClass(delegate)
    val selector = sel_registerName("observeValueForKeyPath:ofObject:change:context:")
    class_addMethod(
        targetClass,
        selector,
        kvoObserveImp.reinterpret(),
        "v@:@@@^v",
    )
    kvoSelectorRegistered = true
}

private fun mapErrorCategory(error: NSError): WeftWebErrorCategory {
    if (error.domain != NSURLErrorDomain) return WeftWebErrorCategory.Unknown
    return when (error.code) {
        NSURLErrorTimedOut -> WeftWebErrorCategory.Timeout
        NSURLErrorCannotFindHost,
        NSURLErrorCannotConnectToHost,
        NSURLErrorNetworkConnectionLost,
        NSURLErrorDNSLookupFailed,
        NSURLErrorNotConnectedToInternet,
        NSURLErrorInternationalRoamingOff,
        NSURLErrorDataNotAllowed,
        -> WeftWebErrorCategory.Network
        NSURLErrorSecureConnectionFailed,
        NSURLErrorServerCertificateHasBadDate,
        NSURLErrorServerCertificateUntrusted,
        NSURLErrorServerCertificateHasUnknownRoot,
        NSURLErrorServerCertificateNotYetValid,
        NSURLErrorClientCertificateRejected,
        NSURLErrorClientCertificateRequired,
        -> WeftWebErrorCategory.Ssl
        else -> WeftWebErrorCategory.Unknown
    }
}

private fun invokeOnMainQueue(block: () -> Unit) {
    if (NSThread.isMainThread) {
        block()
    } else {
        dispatch_async(dispatch_get_main_queue(), block)
    }
}

private fun presentAlert(
    message: String,
    configure: (UIAlertController) -> Unit,
    onUnableToPresent: () -> Unit,
) {
    val presenter = topViewController()
    if (presenter == null) {
        onUnableToPresent()
        return
    }
    val alert = UIAlertController.alertControllerWithTitle(
        title = null,
        message = message,
        preferredStyle = UIAlertControllerStyleAlert,
    )
    configure(alert)
    presenter.presentViewController(alert, animated = true, completion = null)
}

private fun topViewController(): UIViewController? {
    val scenes = UIApplication.sharedApplication.connectedScenes
    val keyWindow = scenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
        .firstOrNull { it.isKeyWindow() }
        ?: @Suppress("DEPRECATION") UIApplication.sharedApplication.keyWindow
    var current = keyWindow?.rootViewController ?: return null
    while (true) {
        val presented = current.presentedViewController ?: return current
        current = presented
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun isIos15OrLater(): Boolean = cValue<NSOperatingSystemVersion> {
    majorVersion = 15
    minorVersion = 0
    patchVersion = 0
}.let { version ->
    NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(version)
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.dataWithBytes(bytes = pinned.addressOf(0), length = size.toULong())
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size <= 0) return ByteArray(0)
    val bytes = ByteArray(size)
    val source = this.bytes ?: return ByteArray(0)
    bytes.usePinned { pinned ->
        memcpy(pinned.addressOf(0), source, length)
    }
    return bytes
}
