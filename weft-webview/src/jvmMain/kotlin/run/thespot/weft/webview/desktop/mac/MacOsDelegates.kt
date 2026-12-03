package run.thespot.weft.webview.desktop.mac

import com.sun.jna.Callback
import com.sun.jna.Pointer
import run.thespot.weft.webview.desktop.objc.Objc
import run.thespot.weft.webview.desktop.objc.ObjcHostRegistry

/** What the Objective-C delegate class reports back to one controller. */
internal interface MacOsWebViewTarget {
    fun webViewDidStart(url: String?)

    fun webViewDidFinish(url: String?)

    fun webViewDidFail(url: String?, description: String?, provisional: Boolean)

    /** @return `0` to allow the navigation, `1` to cancel it (`WKNavigationActionPolicy`). */
    fun webViewDecideNavigation(action: Pointer?): Int

    fun webViewObserved(keyPath: String?)

    fun webViewScriptMessage(name: String, body: String?)

    fun webViewAlert(message: String?, completion: Pointer?)

    fun webViewConfirm(message: String?, completion: Pointer?)

    fun webViewPrompt(prompt: String?, defaultText: String?, completion: Pointer?)
}

/**
 * The `WKNavigationDelegate`, `WKUIDelegate`, `WKScriptMessageHandler`, and key-value observer one
 * `WKWebView` needs.
 *
 * Objective-C protocol conformance cannot be declared from the JVM, so the class is created in the
 * Objective-C runtime once and every instance registers its target by address. That is the same
 * mechanism Tauri's macOS shell uses for its own delegate, without a native shim library.
 */
internal class MacOsDelegate private constructor(val instance: Pointer) {

    companion object {
        private const val CLASS_NAME = "WeftWebViewControllerDelegate"

        fun create(target: MacOsWebViewTarget): MacOsDelegate {
            val clazz = DelegateClass.clazz
            val instance = clazz.instantiate()
            ObjcHostRegistry.register(instance, target)
            return MacOsDelegate(instance)
        }

        fun release(delegate: MacOsDelegate) {
            ObjcHostRegistry.unregister(delegate.instance)
            Objc.release(delegate.instance)
        }
    }

    private object DelegateClass {
        val clazz: Objc.ObjcClass by lazy {
            Objc.createClass(
                CLASS_NAME,
                listOf(
                    Objc.ObjcMethod(
                        selector = "webView:didStartProvisionalNavigation:",
                        types = "v@:@@",
                        implementation = TwoArg { self, _, webView, _ ->
                            target(self)?.webViewDidStart(UrlReader.url(webView))
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:didCommitNavigation:",
                        types = "v@:@@",
                        implementation = TwoArg { self, _, webView, _ ->
                            target(self)?.webViewDidStart(UrlReader.url(webView))
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:didFinishNavigation:",
                        types = "v@:@@",
                        implementation = TwoArg { self, _, webView, _ ->
                            target(self)?.webViewDidFinish(UrlReader.url(webView))
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:didFailNavigation:withError:",
                        types = "v@:@@@",
                        implementation = ThreeArg { self, _, webView, _, error ->
                            target(self)?.webViewDidFail(UrlReader.url(webView), UrlReader.error(error), provisional = false)
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:didFailProvisionalNavigation:withError:",
                        types = "v@:@@@",
                        implementation = ThreeArg { self, _, webView, _, error ->
                            target(self)?.webViewDidFail(UrlReader.url(webView), UrlReader.error(error), provisional = true)
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:decidePolicyForNavigationAction:decisionHandler:",
                        types = "v@:@@@?",
                        implementation = PolicyArg { self, _, _, action, handler ->
                            val decision = target(self)?.webViewDecideNavigation(action) ?: 0
                            if (handler != null) {
                                Objc.invokeBlock(handler, Void.TYPE, decision.toLong())
                            }
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "observeValueForKeyPath:ofObject:change:context:",
                        types = "v@:@@@^v",
                        implementation = ObserveArg { self, _, keyPath, _, _, _ ->
                            target(self)?.webViewObserved(Objc.string(keyPath))
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "userContentController:didReceiveScriptMessage:",
                        types = "v@:@@",
                        implementation = TwoArg { self, _, _, message ->
                            val body = message?.let { Objc.string(MessageReader.body(it)) }
                            val name = message?.let { Objc.string(MessageReader.name(it)) }.orEmpty()
                            target(self)?.webViewScriptMessage(name, body)
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:runJavaScriptAlertPanelWithMessage:initiatedByFrame:completionHandler:",
                        types = "v@:@@@?",
                        implementation = AlertArg { self, _, _, message, _, handler ->
                            target(self)?.webViewAlert(Objc.string(message), handler)
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:runJavaScriptConfirmPanelWithMessage:initiatedByFrame:completionHandler:",
                        types = "v@:@@@?",
                        implementation = AlertArg { self, _, _, message, _, handler ->
                            target(self)?.webViewConfirm(Objc.string(message), handler)
                        },
                    ),
                    Objc.ObjcMethod(
                        selector = "webView:runJavaScriptTextInputPanelWithPrompt:defaultText:initiatedByFrame:completionHandler:",
                        types = "v@:@@@@?",
                        implementation = PromptArg { self, _, _, prompt, defaultText, _, handler ->
                            target(self)?.webViewPrompt(Objc.string(prompt), Objc.string(defaultText), handler)
                        },
                    ),
                ),
            )
        }

        private fun target(self: Pointer?): MacOsWebViewTarget? =
            self?.let { ObjcHostRegistry.lookup(it) as? MacOsWebViewTarget }
    }
}

/** Reads the small parts of WebKit model objects the callbacks need. */
private object UrlReader {
    fun url(webView: Pointer?): String? {
        if (webView == null) return null
        val url = Objc.send(webView, "URL") ?: return null
        return Objc.string(Objc.send(url, "absoluteString"))
    }

    fun error(error: Pointer?): String? {
        if (error == null) return null
        return Objc.string(Objc.send(error, "localizedDescription"))
    }
}

private object MessageReader {
    fun body(message: Pointer): Pointer? = Objc.send(message, "body")

    fun name(message: Pointer): Pointer? = Objc.send(message, "name")
}

/**
 * Navigation action details: `WKNavigationAction.request.URL.absoluteString` identifies the target,
 * and `targetFrame == nil` marks a window the page would open rather than the main frame.
 */
internal object NavigationAction {
    fun url(action: Pointer?): String? {
        if (action == null) return null
        val request = Objc.send(action, "request") ?: return null
        val url = Objc.send(request, "URL") ?: return null
        return Objc.string(Objc.send(url, "absoluteString"))
    }

    fun method(action: Pointer?): String {
        if (action == null) return ""
        val request = Objc.send(action, "request") ?: return ""
        return Objc.string(Objc.send(request, "HTTPMethod")).orEmpty()
    }

    fun isForMainFrame(action: Pointer?): Boolean {
        if (action == null) return true
        val frame = Objc.send(action, "targetFrame") ?: return false
        return Objc.boolean(frame, "isMainFrame")
    }
}

// JNA callback shapes. Objective-C passes `self` and `_cmd` before the method arguments, so every
// implementation starts with two pointers.

private fun interface TwoArg : Callback {
    fun invoke(self: Pointer?, cmd: Pointer?, first: Pointer?, second: Pointer?)
}

private fun interface ThreeArg : Callback {
    fun invoke(self: Pointer?, cmd: Pointer?, first: Pointer?, second: Pointer?, third: Pointer?)
}

private fun interface PolicyArg : Callback {
    fun invoke(
        self: Pointer?,
        cmd: Pointer?,
        webView: Pointer?,
        action: Pointer?,
        handler: Pointer?,
    )
}

private fun interface ObserveArg : Callback {
    fun invoke(
        self: Pointer?,
        cmd: Pointer?,
        keyPath: Pointer?,
        observed: Pointer?,
        change: Pointer?,
        context: Pointer?,
    )
}

private fun interface AlertArg : Callback {
    fun invoke(
        self: Pointer?,
        cmd: Pointer?,
        webView: Pointer?,
        message: Pointer?,
        frame: Pointer?,
        handler: Pointer?,
    )
}

private fun interface PromptArg : Callback {
    fun invoke(
        self: Pointer?,
        cmd: Pointer?,
        webView: Pointer?,
        prompt: Pointer?,
        defaultText: Pointer?,
        frame: Pointer?,
        handler: Pointer?,
    )
}
