package run.thespot.weft.game.unity

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import run.thespot.weft.core.Weft
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGameMessage
import run.thespot.weft.core.game.WeftGameState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopUnityPageSessionTest {
    @Test
    fun messagesWaitForTheBuildAndAreDeliveredOnceItIsReady() {
        val controller = configuredController()
        val session = DesktopUnityPageSession(controller, UnityGameConfig().apply { configureWebBuild(web) }.web)
        val host = FakeHost()

        session.attachHost(host)
        controller.sendMessage("Hud", "start")
        assertTrue(!host.hasSend, "A message must not reach a page that has not loaded its build.")

        host.events = """{"type":"ready"}"""
        session.poll()

        assertEquals(WeftGameState.Running, controller.state.value)
        assertTrue(host.hasSend, host.scripts.toString())
        assertTrue(host.scripts.any { it.contains("\"start\"") }, host.scripts.toString())
    }

    @Test
    fun loadingReportsFromThePageReachTheState() {
        val controller = configuredController()
        val session = DesktopUnityPageSession(controller, UnityGameConfig().apply { configureWebBuild(web) }.web)
        val host = FakeHost()

        session.attachHost(host)
        host.events = """{"type":"loading","progress":0.5}"""
        session.poll()

        assertEquals(WeftGameState.Loading(0.5f), controller.state.value)
    }

    @Test
    fun aGeneratedPageBootsItselfAndIsNeverAdopted() {
        val controller = configuredController()
        val session = DesktopUnityPageSession(controller, UnityGameConfig().apply { configureWebBuild(web) }.web)
        val host = FakeHost()

        session.attachHost(host)
        session.onPageFinished()
        repeat(5) { session.poll() }

        assertTrue(host.scripts.none { it == UnityWebRuntime.adoptScript() }, host.scripts.toString())
        assertTrue(host.scripts.none { it.contains("boot(") }, host.scripts.toString())
    }

    @Test
    fun aHostedPageIsAdoptedOnceTheInstanceAppears() {
        val controller = configuredController()
        val web = UnityGameConfig().apply { web.hostingUrl = "http://localhost:8080/index.html" }.web
        val session = DesktopUnityPageSession(controller, web)
        val host = FakeHost()

        session.attachHost(host)
        session.onPageFinished()
        assertTrue(host.scripts.any { it == UnityWebRuntime.adoptScript() }, host.scripts.toString())

        host.adoptResult = "true"
        session.poll()
        host.adoptResult = "false"
        repeat(5) { session.poll() }

        assertTrue(host.scripts.none { it.contains("reportError(") }, host.scripts.toString())
    }

    @Test
    fun aHostedPageThatNeverExposesAnInstanceReportsTheFix() {
        val controller = configuredController()
        val web = UnityGameConfig().apply { web.hostingUrl = "http://localhost:8080/index.html" }.web
        val session = DesktopUnityPageSession(controller, web)
        val host = FakeHost()

        session.attachHost(host)
        session.onPageFinished()
        repeat(102) { session.poll() }

        val errorScripts = host.scripts.filter { it.contains("reportError(") }
        assertEquals(1, errorScripts.size, host.scripts.toString())
        assertTrue(errorScripts.single().contains("unityInstance"), errorScripts.single())
    }

    @Test
    fun anInboundMessageReachesTheScreen() = runBlocking {
        val controller = configuredController()
        val session = DesktopUnityPageSession(controller, UnityGameConfig().apply { configureWebBuild(web) }.web)
        val host = FakeHost()
        session.attachHost(host)

        host.events =
            """{"type":"message","target":"Hud","method":"score","payload":"12"}""" + "\n" +
                """{"type":"ready"}"""
        session.poll()

        val message = withTimeout(1_000) { controller.messages.first() }
        assertEquals(WeftGameMessage("Hud", "score", "12"), message)
    }

    @Test
    fun disposingTheBridgeQuitsTheBuildExactlyOnce() {
        val host = FakeHost()
        val bridge = DesktopUnityBridge(host)

        bridge.dispose()
        bridge.dispose()

        assertEquals(1, host.scripts.count { it == UnityWebRuntime.QUIT_SCRIPT }, host.scripts.toString())
    }

    private fun configuredController(): WeftGameController =
        Weft { install(UnityGame) { configureWebBuild(web) } }.get<WeftGameEngine>().createController()

    /**
     * Stands in for the operating system web view.
     *
     * It records every script and answers the two evaluations the page session awaits, which is
     * exactly the surface the real `WeftWebViewController` exposes to the session.
     */
    private class FakeHost : UnityDesktopHost {
        override val platform: String = "fake-webview"

        val scripts = mutableListOf<String>()
        var events: String? = null
        var adoptResult: String = "false"

        val hasSend: Boolean
            get() = scripts.any { it.startsWith("window.__weftUnity ? window.__weftUnity.send(") }

        override fun evaluate(script: String, onResult: ((String?) -> Unit)?) {
            scripts += script
            when (script) {
                UnityWebRuntime.POP_EVENTS_SCRIPT -> onResult?.invoke(events)
                UnityWebRuntime.adoptScript() -> onResult?.invoke(adoptResult)
            }
        }
    }
}
