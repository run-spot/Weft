@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.game.unity

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameException
import run.thespot.weft.core.game.WeftGameMessage
import run.thespot.weft.core.game.WeftGameState
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Browser surface for a Unity WebGL build.
 *
 * Compose for Web paints the whole app onto one canvas, so the game gets its own sticky DOM
 * `<canvas>` positioned over the surface's layout bounds, and the Unity build renders into it. The
 * report queue the runtime fills is drained on a coroutine and applied through
 * [UnityWebBridgeSession], which keeps the state machine identical to the Desktop one.
 *
 * A surface whose [UnityGameConfig.web] names no build draws [UnityGameUnsupportedSurface], the
 * same placeholder a preview or a target without a player sees.
 */
@Composable
internal actual fun UnityGamePlatformSurface(
    controller: WeftGameController,
    config: UnityGameConfig,
    modifier: Modifier,
) {
    val web = config.web
    if (web.hasHostingPage || web.missingBuildSetting() != null) {
        UnityGameUnsupportedSurface(controller = controller, modifier = modifier)
        return
    }

    UnityWebCanvasSurface(controller = controller, web = web, modifier = modifier)
}

internal actual fun unityGamePlatformInitialState(config: UnityGameConfig): WeftGameState {
    val web = config.web
    if (web.hasHostingPage) {
        return WeftGameState.Unsupported(
            "The Web target mounts a Unity WebGL build on its own canvas: set loaderUrl, dataUrl, " +
                "frameworkUrl, and codeUrl instead of web.hostingUrl, which is a Desktop option.",
        )
    }
    val reason = unityWebUnconfiguredReason(platform = "Web", web = web)
    return if (reason == null) WeftGameState.Initializing else WeftGameState.Unsupported(reason)
}

@Composable
private fun UnityWebCanvasSurface(
    controller: WeftGameController,
    web: UnityWebConfig,
    modifier: Modifier,
) {
    val density = LocalDensity.current.density
    val canvasId = remember { UnityWebRuntime.CANVAS_ID + "-" + nextUnityCanvasId() }
    val bridge = remember(canvasId) { WebUnityBridge() }
    val session = remember(controller, bridge) { UnityWebBridgeSession(controller) { bridge.markReady() } }
    var bounds by remember { mutableStateOf<UnitySurfaceBounds?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                if (!coordinates.isAttached) return@onGloballyPositioned
                // `boundsInWindow()` reports physical Compose pixels; CSS positioning needs them
                // divided by the window density.
                val window = coordinates.boundsInWindow()
                bounds = UnitySurfaceBounds(
                    left = (window.left / density).toDouble(),
                    top = (window.top / density).toDouble(),
                    width = (window.width / density).toDouble(),
                    height = (window.height / density).toDouble(),
                )
            },
    )

    DisposableEffect(canvasId, web) {
        // Attach before booting: the controller flushes every message it held into the bridge,
        // which holds them again until the build reports readiness.
        try {
            controller.attachBridge(bridge)
        } catch (_: WeftGameException) {
            // The surface lost its controller before the canvas existed; nothing to boot for it.
        }
        injectUnityWebRuntime(UnityWebRuntime.source)
        createUnityWebCanvas(canvasId)
        bootUnityWeb(canvasId, web.createInstanceConfigJson())
        onDispose {
            disposeUnityWeb(canvasId)
        }
    }

    LaunchedEffect(canvasId, bounds) {
        val current = bounds ?: return@LaunchedEffect
        placeUnityWebCanvas(
            id = canvasId,
            left = current.left,
            top = current.top,
            width = current.width,
            height = current.height,
        )
    }

    LaunchedEffect(canvasId, session) {
        while (true) {
            delay(UnityWebRuntime.EVENT_POLL_MILLIS)
            val raw = popUnityWebEvents()
            if (raw.isNotEmpty()) session.handle(raw)
        }
    }
}

/** CSS-pixel rectangle the DOM canvas is placed at. */
private data class UnitySurfaceBounds(
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
)

/**
 * Bridge from the Compose HUD to the WebGL build.
 *
 * Delivery is strict: a message the runtime rejects becomes `WeftGameState.Error` instead of
 * disappearing. Pause and resume stay best effort because Unity WebGL exposes no portable pause.
 */
private class WebUnityBridge : QueuedUnityBridge() {
    override fun deliver(message: WeftGameMessage) {
        if (!sendUnityWebMessage(message.target, message.method, message.payload)) {
            throw UnityGameException(
                "Unity WebGL could not deliver '${message.method}' to '${message.target}'.",
            )
        }
    }

    override fun evaluatePaused(paused: Boolean) {
        if (paused) pauseUnityWeb() else resumeUnityWeb()
    }

    override fun release() {
        // `disposeUnityWeb` quits the instance as well; quitting here releases the build as soon as
        // the controller unloads, before the DOM element is removed. Both `quit()` calls are no-ops
        // after the first, so a surface released twice cannot throw.
        quitUnityWeb()
    }
}

/** Quits the build without touching the canvas; the surface removes that on its own. */
private fun quitUnityWeb(): Unit = js("{ if (window.__weftUnity) window.__weftUnity.quit(); }")
