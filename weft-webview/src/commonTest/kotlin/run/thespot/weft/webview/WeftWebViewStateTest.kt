package run.thespot.weft.webview

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Records what the state asked its engine to do. */
internal class RecordingController(
    override val platform: String = "recording",
) : WeftWebViewController {
    val calls = mutableListOf<String>()
    var url: String? = null
    var html: String? = null
    var posted: String? = null
    var evaluated: String? = null
    var detached: Boolean = false
    var destroyed: Boolean = false
    var snapshotToSave: WeftWebViewSnapshot? = null

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        calls += "loadUrl:$url"
        this.url = url
    }

    override fun loadHtml(data: String, baseUrl: String?, mimeType: String, encoding: String) {
        calls += "loadHtml:${baseUrl ?: ""}"
        html = data
    }

    override fun postUrl(url: String, postData: ByteArray?) {
        calls += "postUrl:$url"
        posted = postData?.decodeToString()
    }

    override fun reload() {
        calls += "reload"
    }

    override fun stopLoading() {
        calls += "stop"
    }

    override fun goBack() {
        calls += "back"
    }

    override fun goForward() {
        calls += "forward"
    }

    override fun evaluateJavaScript(script: String, callback: ((String?, Throwable?) -> Unit)?) {
        calls += "evaluate:$script"
        evaluated = script
        callback?.invoke("ok", null)
    }

    override fun saveSnapshot(): WeftWebViewSnapshot? = snapshotToSave

    override fun restoreSnapshot(snapshot: WeftWebViewSnapshot): Boolean = true

    override fun detach() {
        detached = true
    }

    override fun destroy() {
        destroyed = true
    }
}

internal fun testState(
    key: String? = null,
    content: WeftWebContent = WeftWebContent.Url("https://example.com"),
): WeftWebViewState = WeftWebViewState(key, content)

class WeftWebViewStateTest {
    @Test
    fun startsInitializingAndReportsLoading() {
        val state = testState()
        assertEquals(WeftWebLoadingState.Initializing, state.loadingState)
        assertTrue(state.isLoading)
        assertNull(state.lastLoadedUrl)
        assertNull(state.currentUrl)
    }

    @Test
    fun loadingMovesFromProgressToFinished() {
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)

        state.onPageStarted("https://example.com")
        assertEquals(WeftWebLoadingState.Loading(0f), state.loadingState)
        assertTrue(state.isLoading)

        state.onProgressChanged(0.4f)
        assertEquals(WeftWebLoadingState.Loading(0.4f), state.loadingState)

        state.onProgressChanged(1f)
        assertEquals(WeftWebLoadingState.Finished, state.loadingState)
        assertFalse(state.isLoading)
        assertEquals("https://example.com", state.currentUrl)
    }

    @Test
    fun progressIsClamped() {
        val state = testState()
        state.onProgressChanged(-1f)
        assertEquals(WeftWebLoadingState.Loading(0f), state.loadingState)
        state.onProgressChanged(4f)
        assertEquals(WeftWebLoadingState.Finished, state.loadingState)
    }

    @Test
    fun requirementsRejectOutOfRangeProgress() {
        val failure = runCatching { WeftWebLoadingState.Loading(1.5f) }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
    }

    @Test
    fun aNewPageClearsErrorsAndRestartsProgress() {
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)

        state.onPageStarted("https://example.com/one")
        state.onError(WeftWebError("offline", category = WeftWebErrorCategory.Network))
        assertEquals(1, state.errorsForCurrentRequest.size)

        state.onPageStarted("https://example.com/two")
        assertEquals(emptyList(), state.errorsForCurrentRequest)
        assertEquals(WeftWebLoadingState.Loading(0f), state.loadingState)
        assertEquals("https://example.com/two", state.currentUrl)
    }

    @Test
    fun historyAndTitleAreObservable() {
        val state = testState()
        state.onHistoryChanged(canGoBack = true, canGoForward = false)
        state.onTitleChanged("Example")
        assertTrue(state.canGoBack)
        assertFalse(state.canGoForward)
        assertEquals("Example", state.pageTitle)
    }

    @Test
    fun contentAssignmentNavigatesAnAttachedView() {
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)

        state.content = WeftWebContent.Url("https://example.com/next", mapOf("Accept-Language" to "ko"))
        assertEquals(listOf("loadUrl:https://example.com/next"), controller.calls)
        assertEquals("https://example.com/next", state.lastLoadedUrl)
        assertEquals(WeftWebLoadingState.Loading(0f), state.loadingState)
    }

    @Test
    fun assigningTheSameContentDoesNotNavigateAgain() {
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)

        state.content = WeftWebContent.Url("https://example.com")
        assertEquals(emptyList(), controller.calls)
    }

    @Test
    fun initialLoadFollowsTheInitialContent() {
        val urlState = testState(content = WeftWebContent.Url("https://example.com"))
        assertEquals(
            WeftWebQueuedCommand.LoadUrl("https://example.com", emptyMap()),
            urlState.initialLoad(),
        )

        val dataState = testState(content = WeftWebContent.Data("<p/>", baseUrl = "https://example.com"))
        assertEquals(
            WeftWebQueuedCommand.LoadHtml("<p/>", "https://example.com", "text/html", "utf-8"),
            dataState.initialLoad(),
        )

        assertNull(testState(content = WeftWebContent.NavigatorOnly).initialLoad())
    }

    @Test
    fun initialLoadIsNotRepeatedOnceSomethingLoaded() {
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)
        state.content = WeftWebContent.Url("https://example.com/again")
        assertNull(state.initialLoad())
    }

    @Test
    fun snapshotIsKeptForAKeyedState() {
        val state = testState(key = "docs")
        val controller = RecordingController()
        val snapshot = WeftWebViewSnapshot("recording", byteArrayOf(1, 2, 3))
        controller.snapshotToSave = snapshot
        state.attachController(controller)

        state.captureSnapshot(controller)
        assertEquals(snapshot, state.pendingSnapshot())
    }

    @Test
    fun anUnkeyedStateKeepsNoSnapshot() {
        val state = testState(key = null)
        val controller = RecordingController()
        controller.snapshotToSave = WeftWebViewSnapshot("recording", byteArrayOf(9))
        state.attachController(controller)

        state.captureSnapshot(controller)
        assertNull(state.pendingSnapshot())
    }

    @Test
    fun releaseDestroysTheAttachedView() {
        val state = testState()
        val controller = RecordingController()
        state.attachController(controller)
        state.release()
        assertTrue(controller.destroyed)
        assertNull(state.attachedController)
    }
}
