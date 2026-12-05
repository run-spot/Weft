package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameException
import run.thespot.weft.core.game.WeftGameMessage
import run.thespot.weft.core.game.WeftGameState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UnityWebConfigTest {
    @Test
    fun anEmptyBlockNamesTheFirstMissingBuildFile() {
        val web = UnityWebConfig()

        assertEquals("loaderUrl", web.missingBuildSetting())
        assertTrue(!web.isConfigured())
        assertTrue(!web.hasHostingPage)
    }

    @Test
    fun eachBuildFileIsReportedInOrder() {
        val web = UnityWebConfig()
        web.loaderUrl = "https://cdn/Build/game.loader.js"
        assertEquals("dataUrl", web.missingBuildSetting())

        web.dataUrl = "https://cdn/Build/game.data"
        assertEquals("frameworkUrl", web.missingBuildSetting())

        web.frameworkUrl = "https://cdn/Build/game.framework.js"
        assertEquals("codeUrl", web.missingBuildSetting())

        web.codeUrl = "https://cdn/Build/game.wasm"
        assertNull(web.missingBuildSetting())
        assertTrue(web.isConfigured())
    }

    @Test
    fun aHostingPageAloneConfiguresTheTarget() {
        val web = UnityWebConfig()
        web.hostingUrl = "http://localhost:8080/index.html"

        assertTrue(web.hasHostingPage)
        assertTrue(web.isConfigured())
    }

    @Test
    fun theDocumentBaseFollowsTheLoaderDirectory() {
        val web = UnityWebConfig()
        web.loaderUrl = "https://cdn.example.com/game/Build/game.loader.js"
        assertEquals("https://cdn.example.com/game/Build/", web.documentBaseUrl())

        web.loaderUrl = "http://localhost:8080"
        assertEquals("http://localhost:8080/", web.documentBaseUrl())

        web.loaderUrl = "Build/game.loader.js"
        assertNull(web.documentBaseUrl())
    }

    @Test
    fun aDeclaredBaseWinsOverTheLoaderDirectory() {
        val web = UnityWebConfig()
        web.loaderUrl = "https://cdn.example.com/game/Build/game.loader.js"
        web.webBaseUrl = "https://game.example.com/"

        assertEquals("https://game.example.com/", web.documentBaseUrl())
    }

    @Test
    fun theCreateInstanceConfigCarriesOnlyWhatUnityNeeds() {
        val web = UnityWebConfig()
        web.loaderUrl = "https://cdn/Build/game.loader.js"
        web.dataUrl = "https://cdn/Build/game.data"
        web.frameworkUrl = "https://cdn/Build/game.framework.js"
        web.codeUrl = "https://cdn/Build/game.wasm"
        web.productName = "My \"quoted\" game"

        val json = web.createInstanceConfigJson()

        assertTrue(json.contains("\"loaderUrl\":\"https://cdn/Build/game.loader.js\""), json)
        assertTrue(json.contains("\"productName\":\"My \\\"quoted\\\" game\""), json)
        // An unset product field must not reach Unity as an empty string.
        assertTrue(!json.contains("companyName"), json)
    }
}

class UnityWebScriptTest {
    @Test
    fun stringLiteralsEscapeEverythingThatCouldEndThem() {
        val literal = UnityWebRuntime.jsStringLiteral("a\"b\\c\nd\te</script>\u2028f")

        assertEquals("\"a\\\"b\\\\c\\nd\\te\\u003C/script\\u003E\\u2028f\"", literal)
    }

    @Test
    fun aMessagePayloadCannotLeaveItsArgument() {
        val message = WeftGameMessage(
            target = "Hud",
            method = "chat",
            payload = "he said \"hi\"\n); window.hacked = true; //",
        )

        val script = UnityWebRuntime.sendMessageScript(message)

        assertTrue(script.startsWith("window.__weftUnity ? window.__weftUnity.send(\"Hud\", \"chat\", "), script)
        assertTrue(script.contains("\\\"hi\\\""), script)
        assertTrue(!script.contains("\n"), script)
        assertTrue(script.endsWith(") : false"), script)
    }

    @Test
    fun theBootScriptPassesTheConfigurationAsAQuotedValue() {
        val web = UnityWebConfig()
        web.loaderUrl = "https://cdn/Build/game.loader.js"
        web.dataUrl = "https://cdn/Build/game.data"
        web.frameworkUrl = "https://cdn/Build/game.framework.js"
        web.codeUrl = "https://cdn/Build/game.wasm"

        val script = UnityWebRuntime.bootScript(web.createInstanceConfigJson())

        assertTrue(script.startsWith("if (window.__weftUnity) { window.__weftUnity.boot(\""), script)
        assertTrue(script.contains("\\\"loaderUrl\\\""), script)
        assertTrue(!script.contains("\n"), script)
    }

    @Test
    fun theGeneratedPageBootsTheBuildOnItsOwnCanvas() {
        val web = UnityWebConfig()
        web.loaderUrl = "https://cdn/Build/game.loader.js"
        web.dataUrl = "https://cdn/Build/game.data"
        web.frameworkUrl = "https://cdn/Build/game.framework.js"
        web.codeUrl = "https://cdn/Build/game.wasm"

        val page = UnityWebRuntime.page(web)

        assertTrue(page.contains("<canvas id=\"${UnityWebRuntime.CANVAS_ID}\"></canvas>"), page)
        assertTrue(page.contains("createUnityInstance"), page)
        assertTrue(page.contains("window.__weftUnity.boot("), page)
    }
}

class UnityWebProtocolTest {
    @Test
    fun everyReportTypeDecodes() {
        val events = UnityWebProtocol.decode(
            """
            {"type":"loading","progress":0.25}
            {"type":"ready"}
            {"type":"message","target":"Hud","method":"score","payload":"7"}
            {"type":"error","message":"The build failed."}
            """.trimIndent(),
        )

        assertEquals(4, events.size)
        assertEquals(UnityBridgeEvent.Loading(0.25f), events[0])
        assertEquals(UnityBridgeEvent.Ready, events[1])
        assertEquals(UnityBridgeEvent.Message("Hud", "score", "7"), events[2])
        assertEquals(UnityBridgeEvent.Failed("The build failed."), events[3])
    }

    @Test
    fun progressIsClampedAndMissingProgressStaysNull() {
        val events = UnityWebProtocol.decode(
            """
            {"type":"loading","progress":4.5}
            {"type":"loading"}
            """.trimIndent(),
        )

        assertEquals(UnityBridgeEvent.Loading(1f), events[0])
        assertEquals(UnityBridgeEvent.Loading(null), events[1])
    }

    @Test
    fun malformedAndUnroutableRecordsAreDropped() {
        val events = UnityWebProtocol.decode(
            """
            not json
            {"type":"dance"}
            {"type":"message","target":"","method":"score"}
            {"type":"message","target":"Hud"}
            """.trimIndent(),
        )

        assertTrue(events.isEmpty(), events.toString())
    }

    @Test
    fun anEmptyQueueDecodesToNothing() {
        assertTrue(UnityWebProtocol.decode("").isEmpty())
    }

    @Test
    fun aMessageRoundTripsThroughTheWireFormat() {
        val message = WeftGameMessage("Hud", "score", "42")

        val decoded = UnityWebProtocol.decode(UnityWebProtocol.encodeMessage(message))

        assertEquals(listOf<UnityBridgeEvent>(UnityBridgeEvent.Message("Hud", "score", "42")), decoded)
    }
}

class UnityWebBridgeSessionTest {
    @Test
    fun aReadyReportMovesTheControllerToRunning() {
        val controller = WeftGameController()
        val session = UnityWebBridgeSession(controller)

        session.handle("""{"type":"ready"}""")

        assertEquals(WeftGameState.Running, controller.state.value)
    }

    @Test
    fun loadingAndFailureReportsReachTheState() {
        val controller = WeftGameController()
        val session = UnityWebBridgeSession(controller)

        session.handle("""{"type":"loading","progress":0.5}""")
        assertEquals(WeftGameState.Loading(0.5f), controller.state.value)

        session.handle("""{"type":"error","message":"The build failed."}""")
        assertEquals(WeftGameState.Error("The build failed."), controller.state.value)
    }

    @Test
    fun anInboundMessageLeavesTheLifecycleAlone() {
        val controller = WeftGameController(WeftGameState.Running)
        val session = UnityWebBridgeSession(controller)

        session.handle("""{"type":"message","target":"Hud","method":"score","payload":"9"}""")

        assertEquals(WeftGameState.Running, controller.state.value)
    }

    @Test
    fun aRejectedFlushOnReadyBecomesAnErrorInsteadOfACrash() {
        val controller = WeftGameController()
        val bridge = object : QueuedUnityBridge() {
            override fun deliver(message: WeftGameMessage) {
                throw UnityGameException("The build rejected '${message.method}'.")
            }

            override fun evaluatePaused(paused: Boolean) = Unit

            override fun release() = Unit
        }
        val session = UnityWebBridgeSession(controller) { bridge.markReady() }
        controller.attachBridge(bridge)
        controller.sendMessage("Hud", "start")

        session.handle("""{"type":"ready"}""")

        val error = assertIs<WeftGameState.Error>(controller.state.value)
        assertTrue(error.message.contains("rejected"), error.message)
    }
}

class QueuedUnityBridgeTest {
    @Test
    fun messagesWaitForReadinessAndKeepTheirOrder() {
        val bridge = RecordingBridge()
        val controller = WeftGameController()
        controller.attachBridge(bridge)

        controller.sendMessage("Hud", "first")
        controller.sendMessage("Hud", "second")
        assertTrue(bridge.delivered.isEmpty())

        bridge.markReady()

        assertEquals(listOf("first", "second"), bridge.delivered.map { it.method })
    }

    @Test
    fun disposeRunsTheReleaseExactlyOnce() {
        val bridge = RecordingBridge()

        bridge.dispose()
        bridge.dispose()
        bridge.markReady()

        assertEquals(1, bridge.released)
    }

    @Test
    fun sendingAfterDisposeFailsInsteadOfLosingTheMessage() {        val bridge = RecordingBridge()
        bridge.dispose()

        assertFailsWith<UnityGameException> { bridge.send(WeftGameMessage("Hud", "score")) }
    }

    @Test
    fun aMessageAfterReadinessIsDeliveredImmediately() {
        val bridge = RecordingBridge()
        bridge.markReady()

        bridge.send(WeftGameMessage("Hud", "score"))

        assertEquals(listOf("score"), bridge.delivered.map { it.method })
    }

    @Test
    fun theQueueIsBounded() {
        val bridge = RecordingBridge()
        repeat(20) { index -> bridge.send(WeftGameMessage("Hud", "message-$index")) }

        bridge.markReady()

        assertEquals(16, bridge.delivered.size)
        assertEquals("message-4", bridge.delivered.first().method)
    }

    private class RecordingBridge : QueuedUnityBridge() {
        val delivered = mutableListOf<WeftGameMessage>()
        var released = 0

        override fun deliver(message: WeftGameMessage) {
            delivered += message
        }

        override fun evaluatePaused(paused: Boolean) = Unit

        override fun release() {
            released += 1
        }
    }
}

class UnityWebBridgeSessionStateTest {
    @Test
    fun aReportAfterUnloadIsDroppedWithoutThrowing() {
        val controller = WeftGameController()
        val session = UnityWebBridgeSession(controller)
        controller.unload()

        session.handle("""{"type":"ready"}""")
        session.handle("""{"type":"error","message":"late"}""")

        assertEquals(WeftGameState.Initializing, controller.state.value)
        assertIs<WeftGameState.Initializing>(controller.state.value)
    }
}
