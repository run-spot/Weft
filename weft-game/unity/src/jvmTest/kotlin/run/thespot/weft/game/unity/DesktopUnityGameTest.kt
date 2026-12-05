package run.thespot.weft.game.unity

import run.thespot.weft.core.Weft
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGameState
import run.thespot.weft.webview.WeftWebContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DesktopUnityGameTest {
    @Test
    fun theDesktopControllerReportsUnsupportedUntilAWebBuildIsConfigured() {
        val controller = Weft { install(UnityGame) }.get<WeftGameEngine>().createController()

        val unsupported = assertIs<WeftGameState.Unsupported>(controller.state.value)
        assertTrue(unsupported.reason.contains("Desktop"), unsupported.reason)
        assertTrue(unsupported.reason.contains("loaderUrl"), unsupported.reason)
    }

    @Test
    fun theUnsupportedControllerStillAcceptsMessagesWithoutCrashing() {
        val controller = Weft { install(UnityGame) }.get<WeftGameEngine>().createController()

        controller.sendMessage("Hud", "ping")

        assertEquals(WeftGameState.Unsupported::class, controller.state.value::class)
    }

    @Test
    fun aConfiguredDesktopSurfaceStartsLoadingTheBuild() {
        val controller = Weft {
            install(UnityGame) { configureWebBuild(web) }
        }.get<WeftGameEngine>().createController()

        assertEquals(WeftGameState.Initializing, controller.state.value)
    }

    @Test
    fun theGeneratedPageHostsTheBuildOnItsOwnCanvas() {
        val web = UnityWebConfig().apply { configureWebBuild(this) }

        val content = assertIs<WeftWebContent.Data>(web.desktopContent())

        assertTrue(content.html.contains("<canvas id=\"${UnityWebRuntime.CANVAS_ID}\"></canvas>"), content.html)
        assertTrue(content.html.contains("createUnityInstance"), content.html)
        assertEquals("https://cdn.example.com/Build/", content.baseUrl)
    }

    @Test
    fun aHostingPageIsLoadedAsAUrl() {
        val web = UnityWebConfig().apply { hostingUrl = "http://localhost:8080/index.html" }

        assertEquals(
            WeftWebContent.Url("http://localhost:8080/index.html"),
            web.desktopContent(),
        )
    }

    @Test
    fun aHostingPageAloneAlsoStartsLoading() {
        val controller = Weft {
            install(UnityGame) { web.hostingUrl = "http://localhost:8080/index.html" }
        }.get<WeftGameEngine>().createController()

        assertEquals(WeftGameState.Initializing, controller.state.value)
    }
}

/** Fills a WebGL build that points at an imaginary CDN, the shape a real export has. */
internal fun configureWebBuild(web: UnityWebConfig) {
    web.loaderUrl = "https://cdn.example.com/Build/game.loader.js"
    web.dataUrl = "https://cdn.example.com/Build/game.data"
    web.frameworkUrl = "https://cdn.example.com/Build/game.framework.js"
    web.codeUrl = "https://cdn.example.com/Build/game.wasm"
}
