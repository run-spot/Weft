package run.thespot.weft.core.game

/**
 * Transport a [WeftGameController] drives on one platform.
 *
 * A controller owns the Weft-facing state machine; the bridge is the thin platform part that talks
 * to the running engine: it forwards a message, pauses and resumes the player, and destroys it.
 * Platform modules implement it (Android through the reflective `UnityPlayer` adapter, iOS through
 * the app-supplied `UnityFramework` bridge) and attach it with
 * [WeftGameController.attachBridge].
 *
 * Every method is called on the platform's main thread and must be safe to call after the engine
 * already stopped; an implementation reports a failure by throwing [WeftGameException], which the
 * controller turns into [WeftGameState.Error].
 */
public interface WeftGameBridge {
    /** Delivers [message] to the running engine. */
    public fun send(message: WeftGameMessage)

    /** Stops the engine from consuming frames while keeping its scene. */
    public fun pause()

    /** Continues the paused engine. */
    public fun resume()

    /**
     * Destroys the platform player and releases its view, texture, and audio resources.
     *
     * The controller calls it at most once, and never again after
     * [WeftGameController.unload].
     */
    public fun dispose()
}
