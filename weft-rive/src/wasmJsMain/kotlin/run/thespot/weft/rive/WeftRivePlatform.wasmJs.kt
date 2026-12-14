@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.rive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import kotlin.js.ExperimentalWasmJsInterop

/** The runtime script is fetched, so a controller starts before anything loads. */
internal actual fun weftRivePlatformInitialState(): WeftRiveState = WeftRiveState.Initializing

/**
 * Browser Rive surface.
 *
 * Compose for Web paints the app onto one canvas, so the artboard gets its own fixed-position DOM
 * `<canvas>` kept over this surface's layout bounds, and `@rive-app/canvas` renders into it. That has
 * two consequences a Web screen should know: an `overlay` passed to [WeftRive] draws *under* the
 * artboard, because the DOM canvas is a separate layer above the Compose canvas, and the artboard
 * never scrolls with the page on its own - [placeRiveCanvas] follows the surface, which is exact
 * inside a scrolling Compose container because the bounds are measured in window coordinates.
 *
 * The lifecycle is a poll, not a callback: the script reports its status and the surface its events
 * into strings, and two coroutines drain them. That keeps the Kotlin side free of external types and
 * keeps a runtime failure - a blocked script, a CSP that refuses `wasm-unsafe-eval` - at the level of
 * [WeftRiveState.Unsupported] instead of a bundle that will not build.
 */
@Composable
internal actual fun WeftRivePlatformSurface(
    controller: WeftRiveController,
    config: WeftRiveConfig,
    modifier: Modifier,
) {
    val density = LocalDensity.current.density
    val canvasId = remember(controller) { "weft-rive-canvas-" + nextRiveCanvasId() }
    val interactive = config.touch != WeftRiveTouch.Passthrough
    var bounds by remember { mutableStateOf<RiveSurfaceBounds?>(null) }
    var scriptFailure by remember { mutableStateOf<String?>(null) }
    val state by controller.state.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                if (!coordinates.isAttached) return@onGloballyPositioned
                // `boundsInWindow()` reports physical Compose pixels; CSS positioning needs them
                // divided by the window density.
                val window = coordinates.boundsInWindow()
                bounds = RiveSurfaceBounds(
                    left = (window.left / density).toDouble(),
                    top = (window.top / density).toDouble(),
                    width = (window.width / density).toDouble(),
                    height = (window.height / density).toDouble(),
                )
            },
    )

    DisposableEffect(canvasId, controller) {
        createRiveCanvas(canvasId, interactive)
        beginRiveScriptLoad(WeftRiveWebRuntime.scriptUrl)
        onDispose { disposeRiveSurface(canvasId) }
    }

    LaunchedEffect(canvasId, controller) {
        while (true) {
            val status = riveScriptStatus()
            when {
                status == "ready" -> break
                status.startsWith(SCRIPT_ERROR_PREFIX) -> {
                    controller.transitionTo(
                        WeftRiveState.Unsupported(
                            "The Rive runtime script could not be loaded: " +
                                status.removePrefix(SCRIPT_ERROR_PREFIX),
                        ),
                    )
                    scriptFailure = status.removePrefix(SCRIPT_ERROR_PREFIX)
                    return@LaunchedEffect
                }
                else -> delay(SCRIPT_POLL_MILLIS)
            }
        }
        createRiveSurface(
            id = canvasId,
            base64 = controller.documentBytes.toRiveWebBase64(),
            artboard = controller.artboard,
            stateMachine = controller.stateMachine,
            autoplay = controller.isPlaying.value,
            fit = config.fit.webName(),
            alignment = config.alignment.webName(),
            interactive = interactive,
        )
        resizeRiveSurface(canvasId)
    }

    LaunchedEffect(canvasId, bounds) {
        val current = bounds ?: return@LaunchedEffect
        placeRiveCanvas(
            id = canvasId,
            left = current.left,
            top = current.top,
            width = current.width,
            height = current.height,
        )
        // `resizeDrawingSurfaceToCanvas` reads the element's box, so it runs after the placement.
        resizeRiveSurface(canvasId)
    }

    LaunchedEffect(canvasId, controller) {
        var attached = false
        while (true) {
            delay(EVENT_POLL_MILLIS)
            val drained = popRiveEvents(canvasId)
            if (drained.isEmpty()) continue
            drained.split('\n').forEach { event ->
                when {
                    event == LOAD_EVENT -> {
                        // The instance exists and the file is decoded, so writes can reach a view
                        // model instance now; earlier ones are still queued in the controller.
                        if (!attached) {
                            attached = true
                            controller.attach(WebRiveBinding(canvasId = canvasId, controller = controller))
                        }
                        controller.transitionTo(WeftRiveState.Ready)
                    }
                    event.startsWith(ERROR_EVENT_PREFIX) -> controller.transitionTo(
                        WeftRiveState.Error(event.removePrefix(ERROR_EVENT_PREFIX)),
                    )
                    event.startsWith(NUMBER_EVENT_PREFIX) -> {
                        val body = event.removePrefix(NUMBER_EVENT_PREFIX)
                        val value = body.substringAfterLast('=').toFloatOrNull()
                        if (value != null) {
                            controller.publishNumber(body.substringBeforeLast('='), value)
                        }
                    }
                }
            }
        }
    }

    if (scriptFailure != null || state is WeftRiveState.Unsupported || state is WeftRiveState.Error) {
        WeftRiveUnsupportedSurface(controller = controller, modifier = Modifier.fillMaxSize())
    }
}

/**
 * Forwards the controller's writes to one live browser surface.
 *
 * Every call is a `js` helper that looks the surface up in the page registry, so a write that arrives
 * before the file decoded is a no-op rather than an exception - which is why the binding is attached
 * from the `load` event and not when the canvas is created.
 */
private class WebRiveBinding(
    private val canvasId: String,
    private val controller: WeftRiveController,
) : WeftRiveBinding {
    private val observed = mutableSetOf<String>()

    override fun play() {
        setRivePaused(canvasId, false)
    }

    override fun pause() {
        setRivePaused(canvasId, true)
    }

    override fun reset() {
        resetRiveSurface(canvasId)
    }

    override fun setBoolean(path: String, value: Boolean) {
        setRiveBoolean(canvasId, path, value)
    }

    override fun setNumber(path: String, value: Float) {
        setRiveNumber(canvasId, path, value.toDouble())
    }

    override fun setString(path: String, value: String) {
        setRiveString(canvasId, path, value)
    }

    override fun setEnum(path: String, value: String) {
        setRiveEnum(canvasId, path, value)
    }

    override fun fireTrigger(path: String) {
        fireRiveTrigger(canvasId, path)
    }

    override fun observeNumber(path: String) {
        if (!observed.add(path)) return
        observeRiveNumber(canvasId, path)
    }
}

/** CSS-pixel rectangle the DOM canvas is placed at. */
private data class RiveSurfaceBounds(
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
)

/** How often a loading script is asked whether it can be used yet. */
private const val SCRIPT_POLL_MILLIS: Long = 50

/** How often the page's event queue is drained. */
private const val EVENT_POLL_MILLIS: Long = 50

private const val SCRIPT_ERROR_PREFIX: String = "error:"

private const val LOAD_EVENT: String = "load"

private const val ERROR_EVENT_PREFIX: String = "error:"

private const val NUMBER_EVENT_PREFIX: String = "n:"

/** The fit name `@rive-app/canvas` declares in its `Fit` enum. */
private fun WeftRiveFit.webName(): String =
    when (this) {
        WeftRiveFit.Contain -> "contain"
        WeftRiveFit.Cover -> "cover"
        WeftRiveFit.Fill -> "fill"
        WeftRiveFit.FitWidth -> "fitWidth"
        WeftRiveFit.FitHeight -> "fitHeight"
        WeftRiveFit.None -> "none"
        WeftRiveFit.ScaleDown -> "scaleDown"
    }

/** The alignment name `@rive-app/canvas` declares in its `Alignment` enum. */
private fun WeftRiveAlignment.webName(): String =
    when (this) {
        WeftRiveAlignment.Center -> "center"
        WeftRiveAlignment.TopLeft -> "topLeft"
        WeftRiveAlignment.TopCenter -> "topCenter"
        WeftRiveAlignment.TopRight -> "topRight"
        WeftRiveAlignment.CenterLeft -> "centerLeft"
        WeftRiveAlignment.CenterRight -> "centerRight"
        WeftRiveAlignment.BottomLeft -> "bottomLeft"
        WeftRiveAlignment.BottomCenter -> "bottomCenter"
        WeftRiveAlignment.BottomRight -> "bottomRight"
    }
