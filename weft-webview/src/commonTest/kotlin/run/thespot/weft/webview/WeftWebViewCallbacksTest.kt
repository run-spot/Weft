package run.thespot.weft.webview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WeftWebViewCallbacksTest {
    @Test
    fun defaultsAllowNavigationAndKeepPlatformDialogs() {
        val callbacks = WeftWebViewCallbacks.Default
        val request = WeftWebResourceRequest("https://example.com")

        assertEquals(WeftNavigationDecision.Allow, callbacks.shouldOverrideUrlLoading(request))
        assertFalse(callbacks.onJsAlert(null, "hi"))
        assertFalse(callbacks.onJsConfirm(null, "hi") {})
        assertFalse(callbacks.onJsPrompt(null, "hi", null) {})
        assertFalse(callbacks.onPermissionRequest(WeftWebPermissionRequest.GeoLocation(null)) {})
    }

    @Test
    fun theJsBridgeNameMustBeAnIdentifier() {
        assertTrue(runCatching { WeftWebJsBridge("weftBridge", {}) }.isSuccess)
        assertTrue(runCatching { WeftWebJsBridge("_bridge1", {}) }.isSuccess)
        listOf("", "1bridge", "weft bridge", "bridge-name", "bridge()").forEach { name ->
            assertTrue(
                runCatching { WeftWebJsBridge(name, {}) }.exceptionOrNull() is IllegalArgumentException,
                "expected \"$name\" to be rejected",
            )
        }
    }

    @Test
    fun aDispatcherForwardsEventsToBothTheStateAndTheScreen() {
        val state = testState()
        val events = mutableListOf<String>()
        val callbacks = object : WeftWebViewCallbacks {
            override fun onPageStarted(url: String) {
                events += "started:$url"
            }

            override fun onPageFinished(url: String) {
                events += "finished:$url"
            }

            override fun onReceivedTitle(title: String?) {
                events += "title:$title"
            }

            override fun onProgressChanged(progress: Int) {
                events += "progress:$progress"
            }
        }
        var bridged: String? = null
        val dispatcher = WeftWebEventDispatcher(
            state,
            callbacks,
            WeftWebSettings(consoleLoggingEnabled = true),
            WeftWebJsBridge("bridge", { bridged = it }),
        )

        dispatcher.pageStarted("https://example.com")
        dispatcher.progress(50)
        dispatcher.title("Example")
        dispatcher.pageFinished("https://example.com")
        dispatcher.jsMessage("{\"type\":\"ready\"}")

        assertEquals(
            listOf(
                "started:https://example.com",
                "progress:50",
                "title:Example",
                "finished:https://example.com",
            ),
            events,
        )
        assertEquals(WeftWebLoadingState.Finished, state.loadingState)
        assertEquals("Example", state.pageTitle)
        assertEquals("{\"type\":\"ready\"}", bridged)
    }

    @Test
    fun subresourceFailuresDoNotCollectAsPageErrors() {
        val state = testState()
        val dispatcher = WeftWebEventDispatcher(state, WeftWebViewCallbacks.Default, WeftWebSettings(), null)

        dispatcher.error(
            WeftWebResourceRequest("https://example.com/style.css", isForMainFrame = false),
            WeftWebError("missing", errorCode = 404, category = WeftWebErrorCategory.Http),
        )
        assertEquals(emptyList(), state.errorsForCurrentRequest)

        dispatcher.error(
            WeftWebResourceRequest("https://example.com/"),
            WeftWebError("offline", category = WeftWebErrorCategory.Network),
        )
        assertEquals(1, state.errorsForCurrentRequest.size)
    }

    @Test
    fun anSslFailureBecomesAPageErrorAndKeepsTheCallback() {
        val state = testState()
        var reported: WeftWebSslError? = null
        val callbacks = object : WeftWebViewCallbacks {
            override fun onReceivedSslError(request: WeftWebResourceRequest, error: WeftWebSslError) {
                reported = error
            }
        }
        val dispatcher = WeftWebEventDispatcher(state, callbacks, WeftWebSettings(), null)

        dispatcher.sslError(
            WeftWebResourceRequest("https://example.com/"),
            WeftWebSslError("certificate expired", "https://example.com/"),
        )
        assertEquals(WeftWebErrorCategory.Ssl, state.errorsForCurrentRequest.single().category)
        assertEquals("certificate expired", reported?.description)
    }

    @Test
    fun consoleOutputIsDroppedUnlessEnabled() {
        val received = mutableListOf<WeftWebConsoleMessage>()
        val callbacks = object : WeftWebViewCallbacks {
            override fun onConsoleMessage(message: WeftWebConsoleMessage) {
                received += message
            }
        }
        val enabled = WeftWebEventDispatcher(testState(), callbacks, WeftWebSettings(consoleLoggingEnabled = true), null)
        enabled.console(WeftWebConsoleLevel.Warning, "slow", "app.js", 12)
        assertEquals(1, received.size)

        val disabled = WeftWebEventDispatcher(testState(), callbacks, WeftWebSettings(), null)
        disabled.console(WeftWebConsoleLevel.Error, "boom", "app.js", 3)
        assertEquals(1, received.size)
    }

    @Test
    fun urlRulesSeparateWebFromExternalAndScript() {
        assertTrue(WeftWebUrls.isWeb("https://example.com"))
        assertTrue(WeftWebUrls.isWeb("HTTP://example.com"))
        assertFalse(WeftWebUrls.isWeb("mailto:hi@example.com"))
        assertTrue(WeftWebUrls.isExternalScheme("mailto:hi@example.com"))
        assertTrue(WeftWebUrls.isExternalScheme("intent://scan"))
        assertFalse(WeftWebUrls.isExternalScheme("https://example.com"))
        assertFalse(WeftWebUrls.isExternalScheme("about:blank"))
        assertFalse(WeftWebUrls.isNavigable("javascript:alert(1)"))
        assertFalse(WeftWebUrls.isNavigable("  JAVASCRIPT:alert(1)"))
        assertTrue(WeftWebUrls.isNavigable("https://example.com"))
        assertTrue(runCatching { WeftWebUrls.requireNavigable("javascript:alert(1)") }.isFailure)
    }
}
