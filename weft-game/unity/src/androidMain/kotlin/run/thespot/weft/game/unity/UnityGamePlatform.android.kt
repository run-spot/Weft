package run.thespot.weft.game.unity

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
 * Android Unity surface.
 *
 * The player is created once per composition and released with the lifecycle that hosts it. Pause
 * and resume follow the host activity by default, so a backgrounded game stops rendering instead of
 * draining the battery, and [AndroidUnityPlayer.dispose] releases the player, its GL context, and
 * its audio thread when the screen goes away.
 */
@Composable
internal actual fun UnityGamePlatformSurface(
    controller: WeftGameController,
    config: UnityGameConfig,
    modifier: Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    key(lifecycleOwner) {
        val surface = remember(controller, config) {
            AndroidUnityGameSurface(controller = controller, config = config)
        }

        DisposableEffect(lifecycleOwner, surface) {
            val observer = LifecycleEventObserver { _, event -> surface.onLifecycleEvent(event) }
            lifecycleOwner.lifecycle.addObserver(observer)
            surface.syncLifecycle(lifecycleOwner.lifecycle.currentState)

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

internal actual fun unityGamePlatformInitialState(
    @Suppress("UNUSED_PARAMETER") config: UnityGameConfig,
): WeftGameState = WeftGameState.Initializing

private class AndroidUnityGameSurface(
    private val controller: WeftGameController,
    private val config: UnityGameConfig,
) {
    private var player: AndroidUnityPlayer? = null
    private var lifecycleResumed: Boolean = false

    fun createView(context: Context): View {
        val activity = context.findActivity()
        if (activity == null) {
            controller.transitionTo(
                WeftGameState.Error(
                    "The Unity surface needs an Activity context. Compose WeftGameView inside an " +
                        "activity's setContent, not inside a service or an application context.",
                ),
            )
            return FrameLayout(context)
        }
        var adapter: AndroidUnityPlayer? = null
        return try {
            // Resolve the view before publishing the bridge: a player that cannot produce its view
            // must not receive or flush messages, and must not stay attached to the controller.
            adapter = AndroidUnityPlayer(activity)
            val playerView = adapter.createPlayerView()
            player = adapter
            UnityGameChannel.attach(controller)
            controller.attachBridge(adapter)
            playerView
        } catch (failure: Throwable) {
            adapter?.dispose()
            player = null
            UnityGameChannel.detach(controller)
            controller.transitionTo(
                WeftGameState.Error(failure.usableMessage("The Unity player could not be created.")),
            )
            FrameLayout(context)
        }
    }

    fun syncLifecycle(state: Lifecycle.State) {
        if (!config.autoPauseOnBackground) return
        setResumed(state.isAtLeast(Lifecycle.State.RESUMED))
    }

    fun onLifecycleEvent(event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_RESUME -> if (config.autoPauseOnBackground) setResumed(true)
            Lifecycle.Event.ON_PAUSE,
            Lifecycle.Event.ON_STOP,
            -> if (config.autoPauseOnBackground) setResumed(false)

            Lifecycle.Event.ON_DESTROY -> release()
            else -> Unit
        }
    }

    /**
     * Detaches the reverse channel and destroys the player.
     *
     * The controller owns destruction as well, so both this release and the controller's
     * [run.thespot.weft.core.game.WeftGameController.unload] can run; [AndroidUnityPlayer.dispose]
     * is idempotent and the player is destroyed once.
     */
    fun release() {
        UnityGameChannel.detach(controller)
        player?.dispose()
        player = null
    }

    /**
     * Drives the player and the controller from the host lifecycle.
     *
     * The player is resumed directly instead of through [WeftGameController.resume], because Unity
     * starts paused and only runs its first frame - and therefore `UnityGameChannel.reportReady` -
     * after it was resumed. The controller call only moves a `Running`/`Paused` state, so it stays a
     * faithful HUD signal without gating the player's start.
     */
    private fun setResumed(resumed: Boolean) {
        if (lifecycleResumed == resumed) return
        lifecycleResumed = resumed
        val attached = player
        if (resumed) {
            attached?.resume()
            controller.resume()
        } else {
            attached?.pause()
            controller.pause()
        }
    }
}

/** Unwraps the activity that owns this context, or `null` for an application context. */
private fun Context.findActivity(): Activity? {
    var candidate: Context? = this
    while (candidate is ContextWrapper) {
        if (candidate is Activity) return candidate
        candidate = candidate.baseContext
    }
    return null
}
