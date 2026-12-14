@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.game.bevy

import androidx.compose.ui.unit.IntSize
import kotlin.concurrent.Volatile
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSThread
import platform.Metal.MTLCreateSystemDefaultDevice
import platform.MetalKit.MTKView
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIView
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Hosts the Bevy view inside a Compose surface on iOS.
 *
 * The view is an [MTKView]: a `UIView` whose backing layer is a `CAMetalLayer`, which is what wgpu's
 * Metal backend reads a surface from. Its own draw loop stays off (`paused`, `enableSetNeedsDisplay`),
 * because Bevy presents into the layer from its own thread; the view contributes the layer, its size
 * and its place in the hierarchy, nothing else.
 *
 * The loop is created when Compose first gives the view a size and stopped before UIKit releases it,
 * so a released Metal layer is never presented into. Reports from the render thread arrive through
 * [BevyIosReports], which hops them to the main queue: the controller is main-thread state, exactly
 * as it is on Android.
 */
internal class BevyIosHost(
    private val controller: WeftGameController,
    private val config: BevyGameConfig,
) {
    private val gameView: MTKView = MTKView(
        frame = CGRectMake(0.0, 0.0, 1.0, 1.0),
        device = MTLCreateSystemDefaultDevice(),
    ).apply {
        // Bevy draws, so the view must not: MTKView's timer, its delegate and its setNeedsDisplay
        // path all stay out of the way, and the drawable keeps following the view's size.
        paused = true
        enableSetNeedsDisplay = false
        autoResizeDrawable = true
        userInteractionEnabled = false
    }

    private val bridge = IosBevyGameBridge()

    private var bridgeAttached: Boolean = false
    private var loopStarted: Boolean = false
    private var lastSize: IntSize? = null
    private val lifecycleObservers: MutableList<Any> = mutableListOf()

    @Volatile
    private var released: Boolean = false

    /** View the Compose surface hosts; it lives for as long as the screen does. */
    fun view(): UIView = gameView

    /**
     * Attaches the bridge before the loop exists, so a HUD message sent while the surface is still
     * being placed is held and flushed into the running game instead of being dropped.
     */
    fun attach() {
        if (bridgeAttached) return
        bridgeAttached = true
        BevyIosReports.install(this)
        controller.attachBridge(bridge)
        if (config.autoPauseOnBackground) observeApplicationLifecycle()
    }

    /**
     * Starts the loop on the first size Compose gives the view, and reports every later size.
     *
     * [size] is in physical pixels and [scale] the screen scale factor, which is what the Bevy window
     * and the Metal drawable both need.
     */
    fun onSized(size: IntSize, scale: Float) {
        if (released) return
        val width = size.width.coerceAtLeast(1)
        val height = size.height.coerceAtLeast(1)
        if (lastSize?.width == width && lastSize?.height == height) return
        lastSize = IntSize(width, height)
        if (loopStarted) {
            BevyIosNative.resize(width, height)
        } else {
            startLoop(width = width, height = height, scale = scale)
        }
    }

    /**
     * Stops the loop and releases the bridge.
     *
     * [BevyIosNative.destroy] joins the render thread, so by the time Compose drops the view the
     * Metal layer has no presenter left. A second call from `onRelease` is harmless.
     */
    fun detach() {
        if (released) return
        released = true
        removeLifecycleObservers()
        BevyIosReports.clear(this)
        BevyRuntime.reset()
        loopStarted = false
        if (bridgeAttached) {
            bridgeAttached = false
            runCatching { bridge.dispose() }
        }
    }

    /** One report from the render thread, already on the main queue. */
    fun onEvent(
        kind: Int,
        framesPerSecond: Float,
        frameCount: Long,
        first: String?,
        second: String?,
        third: String?,
    ) {
        if (released) return
        when (kind) {
            BevyIosNative.EVENT_READY -> publishState(WeftGameState.Running)
            BevyIosNative.EVENT_FRAME -> BevyRuntime.reportFrame(
                BevyFrameStats(framesPerSecond = framesPerSecond, frameCount = frameCount),
            )
            BevyIosNative.EVENT_MESSAGE -> controller.receiveMessage(
                target = first.orEmpty(),
                method = second.orEmpty(),
                payload = third.orEmpty(),
            )
            BevyIosNative.EVENT_ERROR -> publishState(
                WeftGameState.Error(first ?: "The Bevy runtime reported an error without a message."),
            )
        }
    }

    private fun startLoop(width: Int, height: Int, scale: Float) {
        BevyRuntime.reportVersion(BevyIosNative.version())
        loopStarted = BevyIosNative.create(
            view = gameView,
            width = width,
            height = height,
            scale = scale,
            configJson = config.sceneJson(),
            onEvent = bevyIosEventCallback,
        )
        if (!loopStarted) {
            publishState(
                WeftGameState.Error(
                    "The Bevy runtime could not start a loop for this surface. Check that the app links " +
                        "weft_bevy_runtime.xcframework from ./gradlew :weft-game:bevy:buildBevyRustIos, and that " +
                        "the device supports Metal.",
                ),
            )
        }
    }

    /**
     * Follows the app lifecycle without the screen calling the controller.
     *
     * A backgrounded loop keeps its world and its Metal layer but stops consuming frames, and a
     * returning app resumes it. The controller's own `pause`/`resume` stay the HUD-facing signal,
     * exactly as the game contract documents and as the Android surface does.
     */
    private fun observeApplicationLifecycle() {
        val center = NSNotificationCenter.defaultCenter
        lifecycleObservers += center.addObserverForName(
            name = UIApplicationDidEnterBackgroundNotification,
            `object` = null,
            queue = null,
        ) { _ -> onMain { if (loopStarted && !released) BevyIosNative.pause() } }
        lifecycleObservers += center.addObserverForName(
            name = UIApplicationWillEnterForegroundNotification,
            `object` = null,
            queue = null,
        ) { _ -> onMain { if (loopStarted && !released) BevyIosNative.resume() } }
    }

    private fun removeLifecycleObservers() {
        val center = NSNotificationCenter.defaultCenter
        lifecycleObservers.forEach(center::removeObserver)
        lifecycleObservers.clear()
    }

    private fun publishState(state: WeftGameState) {
        if (released) return
        runCatching { controller.transitionTo(state) }
    }
}

/**
 * The single hop between Rust's render thread and the surface that owns the loop.
 *
 * A `staticCFunction` cannot capture a receiver, so the callback reaches the current host through
 * this object. Every report is copied to Kotlin values first and then delivered on the main queue,
 * which is where the controller and Compose expect to be touched.
 */
internal object BevyIosReports {
    @Volatile
    private var host: BevyIosHost? = null

    fun install(host: BevyIosHost) {
        this.host = host
    }

    /** Clears the host only when it is still the one installed, so a newer surface keeps reporting. */
    fun clear(host: BevyIosHost) {
        if (this.host === host) this.host = null
    }

    fun post(
        kind: Int,
        framesPerSecond: Float,
        frameCount: Long,
        first: String?,
        second: String?,
        third: String?,
    ) {
        val deliver: () -> Unit = {
            host?.onEvent(
                kind = kind,
                framesPerSecond = framesPerSecond,
                frameCount = frameCount,
                first = first,
                second = second,
                third = third,
            )
        }
        onMain(deliver)
    }
}

/** Runs [block] on the main queue: inline when already there, queued otherwise. */
private fun onMain(block: () -> Unit) {
    if (NSThread.isMainThread) block() else dispatch_async(dispatch_get_main_queue()) { block() }
}
