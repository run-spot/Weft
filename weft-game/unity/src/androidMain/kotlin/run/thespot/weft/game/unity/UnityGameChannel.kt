package run.thespot.weft.game.unity

import android.os.Handler
import android.os.Looper
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameException
import run.thespot.weft.core.game.WeftGameState

/**
 * Reverse channel a Unity game uses to reach the active Weft game surface on Android.
 *
 * Unity's C# side cannot hold a Kotlin object, so it calls these static entry points from the game
 * script that ships in the app:
 *
 * ```csharp
 * using UnityEngine;
 *
 * public class WeftGameBridge : MonoBehaviour
 * {
 *     AndroidJavaClass channel = new AndroidJavaClass("run.thespot.weft.game.unity.UnityGameChannel");
 *
 *     void Start() => channel.CallStatic("reportReady");
 *
 *     void OnScore(int score) =>
 *         channel.CallStatic("reportMessage", "Hud", "score", score.ToString());
 * }
 * ```
 *
 * The surface attaches the controller when it creates the player and detaches it when the surface
 * is released, so a message that arrives after the screen closed is dropped instead of crashing the
 * Unity thread.
 */
public object UnityGameChannel {
    private val mainHandler: Handler by lazy { Handler(Looper.getMainLooper()) }

    @Volatile
    private var current: WeftGameController? = null

    internal fun attach(controller: WeftGameController) {
        current = controller
    }

    internal fun detach(controller: WeftGameController) {
        if (current === controller) current = null
    }

    /** Reports that the first scene finished loading and the game loop is running. */
    @JvmStatic
    public fun reportReady() {
        withController { it.transitionTo(WeftGameState.Running) }
    }

    /** Reports scene loading progress between `0f` and `1f`; a non-finite value reports no progress. */
    @JvmStatic
    public fun reportLoading(progress: Float) {
        withController {
            it.transitionTo(WeftGameState.Loading(progress.takeIf(Float::isFinite)?.coerceIn(0f, 1f)))
        }
    }

    /** Reports a failure the game wants the HUD to show. */
    @JvmStatic
    public fun reportError(message: String) {
        withController { it.transitionTo(WeftGameState.Error(message)) }
    }

    /** Publishes one game-to-app message; see `WeftGameController.messages`. */
    @JvmStatic
    public fun reportMessage(target: String, method: String, payload: String) {
        withController { it.receiveMessage(target = target, method = method, payload = payload) }
    }

    /**
     * Runs a report on the main thread, where the surface and the controller live.
     *
     * Unity calls these entry points from its own render thread, and the controller is documented as
     * main-thread state, so a report from another thread is posted instead of racing `unload()`.
     */
    private fun withController(block: (WeftGameController) -> Unit) {
        val controller = current ?: return
        val report = {
            try {
                block(controller)
            } catch (_: WeftGameException) {
                // The surface was released between the game call and this dispatch; drop the report.
            } catch (_: IllegalArgumentException) {
                // A report with an empty target or method carries no routing information; drop it.
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) report() else mainHandler.post(report)
    }
}
