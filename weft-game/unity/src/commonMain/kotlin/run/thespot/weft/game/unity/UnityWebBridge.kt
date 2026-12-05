package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameBridge
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameException
import run.thespot.weft.core.game.WeftGameMessage
import run.thespot.weft.core.game.WeftGameState

/**
 * Applies the reports a WebGL runtime queued to a [WeftGameController].
 *
 * Both targets poll the page and hand the raw records here, so the state machine - loading
 * progress, ready, failure, and inbound messages - is one implementation that a JVM test can drive
 * without a browser. A report that arrives after the surface closed is dropped by the controller,
 * and [WeftGameException] from a late report is swallowed for the same reason.
 */
internal class UnityWebBridgeSession(
    private val controller: WeftGameController,
    private val onReady: () -> Unit = {},
) {
    /** Decodes and applies one `popEvents()` result. */
    fun handle(raw: String) {
        for (event in UnityWebProtocol.decode(raw)) apply(event)
    }

    /** Applies one decoded [event]. */
    fun apply(event: UnityBridgeEvent) {
        when (event) {
            UnityBridgeEvent.Ready -> {
                // The bridge existed before the build finished loading and held messages back;
                // this is the point where Unity can accept them. A delivery failure here is a
                // surface failure, not a reason to take the polling coroutine down.
                try {
                    onReady()
                } catch (failure: Exception) {
                    transition(
                        WeftGameState.Error(
                            failure.message?.takeIf { it.isNotBlank() }
                                ?: UnityWebProtocol.DEFAULT_ERROR_MESSAGE,
                        ),
                    )
                    return
                }
                transition(WeftGameState.Running)
            }

            is UnityBridgeEvent.Loading -> transition(WeftGameState.Loading(event.progress))

            is UnityBridgeEvent.Failed -> transition(
                WeftGameState.Error(
                    event.message.ifBlank { UnityWebProtocol.DEFAULT_ERROR_MESSAGE },
                ),
            )

            is UnityBridgeEvent.Message ->
                controller.receiveMessage(
                    target = event.target,
                    method = event.method,
                    payload = event.payload,
                )
        }
    }

    private fun transition(state: WeftGameState) {
        try {
            controller.transitionTo(state)
        } catch (_: WeftGameException) {
            // The screen was released between the report and this dispatch; drop the report.
        } catch (_: IllegalArgumentException) {
            // A state the controller rejects (an unloaded controller returns Initializing only
            // through unload) must not crash the polling loop.
        }
    }
}

/**
 * Bridge for a target whose player arrives asynchronously: it holds messages until the build
 * reports readiness, then delivers them in order.
 *
 * The Web canvas and the Desktop web view both start loading after the bridge is attached, so a HUD
 * that sends its first message on composition would otherwise reach a `createUnityInstance` call
 * that has not produced an instance yet. Holding the messages here - the controller's own queue
 * flushes into the bridge at attach time - keeps the order and mirrors what the Android and iOS
 * adapters get by attaching only after their player exists.
 *
 * A subclass supplies three platform steps. [deliver] may throw [WeftGameException]; the controller
 * turns that into [WeftGameState.Error], which is how a strict message delivery failure surfaces.
 */
internal abstract class QueuedUnityBridge : WeftGameBridge {
    private val pending = ArrayDeque<WeftGameMessage>()
    private var ready: Boolean = false
    private var disposed: Boolean = false

    /** Whether the build already accepted messages. */
    protected val isReady: Boolean
        get() = ready

    /** Delivers [message] to the running build, or throws [WeftGameException] when it cannot. */
    protected abstract fun deliver(message: WeftGameMessage)

    /** Sends the platform's best-effort pause or resume. */
    protected abstract fun evaluatePaused(paused: Boolean)

    /** Stops the build and releases what this bridge asked the platform to keep. */
    protected abstract fun release()

    /** Marks the build ready and flushes the held messages in their original order. */
    fun markReady() {
        if (disposed) return
        ready = true
        while (pending.isNotEmpty()) {
            deliver(pending.removeFirst())
        }
    }

    override fun send(message: WeftGameMessage) {
        if (disposed) {
            throw UnityGameException(
                "The Unity surface was released before '${message.method}' could be delivered.",
            )
        }
        if (!ready) {
            if (pending.size >= PENDING_CAPACITY) pending.removeFirst()
            pending.addLast(message)
            return
        }
        deliver(message)
    }

    override fun pause() {
        if (disposed) return
        evaluatePaused(true)
    }

    override fun resume() {
        if (disposed) return
        evaluatePaused(false)
    }

    /**
     * Releases the build exactly once.
     *
     * Both the surface leaving composition and [WeftGameController.unload] can reach a bridge, so a
     * second call must not stop a build that is already gone.
     */
    override fun dispose() {
        if (disposed) return
        disposed = true
        pending.clear()
        release()
    }

    private companion object {
        /** A HUD that restores state before the build loads holds at most this many messages. */
        const val PENDING_CAPACITY = 16
    }
}
