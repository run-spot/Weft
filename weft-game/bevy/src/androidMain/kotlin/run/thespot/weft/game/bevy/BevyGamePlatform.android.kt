package run.thespot.weft.game.bevy

import android.content.Context
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Android Bevy surface.
 *
 * A plain `SurfaceView` is used instead of a Compose external surface because the native ABI is
 * defined in terms of exactly three holder transitions - `surfaceCreated`, `surfaceChanged`, and
 * `surfaceDestroyed` - and the holder exposes them directly. The view is created once per
 * composition, the loop follows the host lifecycle, and releasing the screen stops the loop and
 * returns the `ANativeWindow` to the window manager.
 */
@Composable
internal actual fun BevyGamePlatformSurface(
    controller: WeftGameController,
    config: BevyGameConfig,
    modifier: Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    key(lifecycleOwner) {
        val surface = remember(controller, config) {
            AndroidBevyGameSurface(controller = controller, config = config)
        }

        DisposableEffect(lifecycleOwner, surface) {
            val observer = LifecycleEventObserver { _, event -> surface.onLifecycleEvent(event) }
            lifecycleOwner.lifecycle.addObserver(observer)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                surface.release()
            }
        }

        AndroidView(
            factory = surface::createView,
            modifier = modifier,
            onRelease = { surface.release() },
        )
    }
}

/** The native runtime is created with the surface, so a controller starts before anything loads. */
internal actual fun bevyGamePlatformInitialState(
    @Suppress("UNUSED_PARAMETER") config: BevyGameConfig,
): WeftGameState = WeftGameState.Initializing

private class AndroidBevyGameSurface(
    private val controller: WeftGameController,
    private val config: BevyGameConfig,
) : SurfaceHolder.Callback {
    private val bridge = BevyGameBridge()
    private val callback = BevyNativeCallback(
        onReadyState = { publishState(WeftGameState.Running) },
        onFrameState = { framesPerSecond, frameCount ->
            if (!released) {
                BevyRuntime.reportFrame(
                    BevyFrameStats(framesPerSecond = framesPerSecond, frameCount = frameCount),
                )
            }
        },
        onMessageState = { target, method, payload ->
            if (!released) controller.receiveMessage(target = target, method = method, payload = payload)
        },
        onErrorState = { message -> publishState(WeftGameState.Error(message)) },
    )

    private var surfaceView: SurfaceView? = null
    private var density: Float = 1f
    private var bridgeAttached: Boolean = false
    private var loopStarted: Boolean = false

    @Volatile
    private var released: Boolean = false

    fun createView(context: Context): View {
        val loadError = BevyNative.load()
        if (loadError != null) {
            BevyRuntime.reportLoadError(loadError)
            publishState(WeftGameState.Error(loadError))
            return FrameLayout(context)
        }

        density = context.resources.displayMetrics.density.takeIf { it > 0f } ?: 1f
        BevyRuntime.reportVersion(runCatching { BevyNative.nativeVersion() }.getOrNull())
        BevyNative.nativePrepare(context.applicationContext.assets)

        val view = SurfaceView(context)
        view.holder.addCallback(this)
        surfaceView = view
        controller.attachBridge(bridge)
        bridgeAttached = true
        return view
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        createLoop(holder)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        if (loopStarted) {
            BevyNative.nativeSurfaceChanged(width.coerceAtLeast(1), height.coerceAtLeast(1))
        } else {
            createLoop(holder)
        }
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        loopStarted = false
        BevyRuntime.reset()
        BevyNative.nativeSurfaceDestroyed()
    }

    /**
     * Follows the host lifecycle without the app calling the controller.
     *
     * A backgrounded loop keeps its world and its window but stops consuming frames, and a returning
     * host resumes it. The controller's own `pause`/`resume` stay the HUD-facing signal, exactly as
     * the game contract documents.
     */
    fun onLifecycleEvent(event: Lifecycle.Event) {
        if (!config.autoPauseOnBackground || BevyNative.load() != null) return
        when (event) {
            Lifecycle.Event.ON_START -> BevyNative.nativeResume()
            Lifecycle.Event.ON_STOP -> BevyNative.nativePause()
            else -> Unit
        }
    }

    /**
     * Releases the surface once.
     *
     * The `ANativeWindow` is returned by the native side, and the holder stops calling back into a
     * screen that already left the composition. `WeftGameController.unload` disposes the bridge on
     * its own, so a second stop from here is harmless.
     */
    fun release() {
        if (released) return
        released = true
        surfaceView?.holder?.removeCallback(this)
        surfaceView = null
        BevyRuntime.reset()
        if (bridgeAttached) {
            bridgeAttached = false
            runCatching { bridge.dispose() }
        }
    }

    private fun createLoop(holder: SurfaceHolder) {
        if (released) return
        val frame = holder.surfaceFrame
        val width = frame.width().coerceAtLeast(1)
        val height = frame.height().coerceAtLeast(1)
        val started = BevyNative.nativeCreate(
            surface = holder.surface,
            width = width,
            height = height,
            density = density,
            configJson = config.sceneJson(),
            callback = callback,
        ) != 0L
        loopStarted = started
        if (!started) {
            publishState(
                WeftGameState.Error(
                    "The Bevy runtime could not start a loop for this surface. Check logcat for " +
                        "the ABI mismatch or the device's Vulkan support.",
                ),
            )
        }
    }

    private fun publishState(state: WeftGameState) {
        if (released) return
        runCatching { controller.transitionTo(state) }
    }
}
