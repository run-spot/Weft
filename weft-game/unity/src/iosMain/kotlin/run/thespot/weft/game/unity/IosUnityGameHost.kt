@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package run.thespot.weft.game.unity

import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIView
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import run.thespot.weft.core.game.WeftGameBridge
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameException
import run.thespot.weft.core.game.WeftGameMessage
import run.thespot.weft.core.game.WeftGameState

/**
 * Hosts the Unity view inside a Compose surface on iOS.
 *
 * The host owns the container the framework's view is placed in, forwards the engine's reports to
 * the controller, and releases the framework when the surface leaves the composition. Unity renders
 * through its own `UIView`, so Compose only positions it - the HUD above it stays Compose code.
 *
 * Unity reports from its own render thread, so every report and every lifecycle command is hopped to
 * the main queue: the controller is main-thread state, and a report that races `unload()` must not
 * touch a released surface.
 */
internal class IosUnityGameHost(
    private val controller: WeftGameController,
    private val config: UnityGameConfig,
    private val framework: UnityFrameworkBridge,
) : UnityFrameworkListener {
    private val container: UIView = UIView(frame = CGRectMake(0.0, 0.0, 0.0, 0.0))
    private var gameView: UIView? = null
    private var attached: Boolean = false
    private val lifecycleObservers: MutableList<Any> = mutableListOf()

    /** View the Compose surface hosts. */
    fun containerView(): UIView = container

    /**
     * Loads the framework and places its view in the container.
     *
     * The bridge is attached only after the framework produced its view, so queued HUD messages are
     * flushed into a player that exists and a failed load never leaves an attached bridge behind.
     */
    fun attach() {
        if (attached) return
        attached = true
        val loadedView = try {
            framework.load(this)
        } catch (failure: Throwable) {
            reportState {
                controller.transitionTo(
                    WeftGameState.Error(failure.usableMessage("UnityFramework could not be loaded.")),
                )
            }
            return
        }
        loadedView.setFrame(container.bounds)
        loadedView.setAutoresizingMask(
            UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight,
        )
        container.addSubview(loadedView)
        gameView = loadedView
        controller.attachBridge(IosUnityFrameworkGameBridge(framework))
        if (config.autoPauseOnBackground) observeApplicationLifecycle()
    }

    /** Keeps the Unity view the size of the Compose surface after a layout change. */
    fun update() {
        gameView?.setFrame(container.bounds)
    }

    /**
     * Removes the Unity view from the surface.
     *
     * The framework itself is unloaded by the controller when it calls
     * [WeftGameBridge.dispose], so the screen closing and the composition closing release Unity
     * exactly once.
     */
    fun detach() {
        if (!attached) return
        attached = false
        removeLifecycleObservers()
        gameView?.removeFromSuperview()
        gameView = null
    }

    override fun onReady() {
        onMain { reportState { controller.transitionTo(WeftGameState.Running) } }
    }

    override fun onLoading(progress: Float) {
        onMain {
            reportState {
                controller.transitionTo(
                    WeftGameState.Loading(progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f)),
                )
            }
        }
    }

    override fun onMessage(target: String, method: String, payload: String) {
        onMain {
            reportState { controller.receiveMessage(target = target, method = method, payload = payload) }
        }
    }

    override fun onError(message: String) {
        onMain { reportState { controller.transitionTo(WeftGameState.Error(message)) } }
    }

    /**
     * Follows the app lifecycle, pausing the framework itself as well as the controller.
     *
     * A game that is still loading has no `Running` state to pause, so the framework is paused
     * directly; the controller call keeps the HUD state honest when the game was already running.
     */
    private fun observeApplicationLifecycle() {
        val center = NSNotificationCenter.defaultCenter
        lifecycleObservers += center.addObserverForName(
            name = UIApplicationDidEnterBackgroundNotification,
            `object` = null,
            queue = null,
        ) { _ ->
            onMain {
                runCatching { framework.pause() }
                controller.pause()
            }
        }
        lifecycleObservers += center.addObserverForName(
            name = UIApplicationWillEnterForegroundNotification,
            `object` = null,
            queue = null,
        ) { _ ->
            onMain {
                runCatching { framework.resume() }
                controller.resume()
            }
        }
    }

    private fun removeLifecycleObservers() {
        val center = NSNotificationCenter.defaultCenter
        lifecycleObservers.forEach(center::removeObserver)
        lifecycleObservers.clear()
    }

    private fun onMain(block: () -> Unit) {
        dispatch_async(dispatch_get_main_queue()) { block() }
    }

    /** A report that arrives after the surface closed is dropped instead of crashing Unity's thread. */
    private inline fun reportState(block: () -> Unit) {
        try {
            block()
        } catch (_: WeftGameException) {
        } catch (_: IllegalArgumentException) {
        }
    }
}

/** Adapts an app-supplied [UnityFrameworkBridge] to the controller's transport contract. */
internal class IosUnityFrameworkGameBridge(
    private val framework: UnityFrameworkBridge,
) : WeftGameBridge {
    private var disposed: Boolean = false

    override fun send(message: WeftGameMessage) {
        try {
            framework.send(
                target = message.target,
                method = message.method,
                payload = message.payload,
            )
        } catch (failure: Throwable) {
            throw UnityGameException(
                "UnityFramework could not deliver '${message.method}' to '${message.target}'.",
                failure,
            )
        }
    }

    override fun pause() {
        try {
            framework.pause()
        } catch (failure: Throwable) {
            throw UnityGameException("UnityFramework could not pause the player.", failure)
        }
    }

    override fun resume() {
        try {
            framework.resume()
        } catch (failure: Throwable) {
            throw UnityGameException("UnityFramework could not resume the player.", failure)
        }
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        try {
            framework.dispose()
        } catch (_: Throwable) {
            // The framework may already be gone; releasing an unloaded player is not an error.
        }
    }
}
