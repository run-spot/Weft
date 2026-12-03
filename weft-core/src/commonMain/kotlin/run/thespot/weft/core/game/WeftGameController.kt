package run.thespot.weft.core.game

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/**
 * Drives one game surface and owns the state the UI observes.
 *
 * The controller is the only object a screen talks to. It keeps the platform-neutral lifecycle
 * ([state]), forwards outbound messages to the attached [WeftGameBridge], and publishes the
 * messages the game sends back on [messages]. A platform surface creates the engine player and
 * attaches its bridge, so the same screen code runs on Android, iOS, Desktop, and the browser:
 *
 * ```kotlin
 * val controller = rememberWeftGameController()
 * WeftGameView(controller) {
 *     WeftButton(text = "Start", onClick = { controller.sendMessage("Session", "start") })
 * }
 * ```
 *
 * ### Message delivery
 *
 * A screen often restores state before the platform player exists, so a message sent while no
 * bridge is attached is held in a bounded queue ([PENDING_MESSAGE_CAPACITY]) and flushed in order
 * when a bridge attaches. The oldest message is dropped when the queue is full: a HUD must never
 * make the game start fail because of an unbounded backlog.
 *
 * Inbound messages are replayed to late collectors ([MESSAGE_REPLAY_CAPACITY]) so a HUD that
 * subscribes after the game already reported its first message still sees it.
 *
 * ### Threading
 *
 * The controller is main-thread state: platform adapters hop an engine report from the engine's
 * render thread to the main queue before they call in, exactly where Compose, the Android view
 * system, and UIKit call a surface. The state and message flows are thread-safe, and [unload] and
 * the two fields a report reads are published across threads, so a report that races a closing
 * surface is dropped instead of touching a released player.
 *
 * @param initialState state the platform adapter starts from; a target without a game runtime
 *   passes [WeftGameState.Unsupported].
 */
public class WeftGameController(
    initialState: WeftGameState = WeftGameState.Initializing,
) {
    private val stateFlow = MutableStateFlow(initialState)
    /** Current lifecycle, observed by the HUD and by [WeftGameView] tests. */
    public val state: StateFlow<WeftGameState> = stateFlow.asStateFlow()

    private val messageFlow = MutableSharedFlow<WeftGameMessage>(
        replay = MESSAGE_REPLAY_CAPACITY,
        extraBufferCapacity = MESSAGE_BUFFER_CAPACITY,
    )
    /** Messages the game sent to Weft code, newest last. */
    public val messages: Flow<WeftGameMessage> = messageFlow.asSharedFlow()

    private val pendingMessages = ArrayDeque<WeftGameMessage>()

    // A platform report may arrive on the engine's render thread while the main thread unloads the
    // surface, so the two fields a report reads are published to other threads.
    @Volatile
    private var bridge: WeftGameBridge? = null

    @Volatile
    private var unloaded: Boolean = false

    /**
     * Registers the platform [bridge] and moves an [WeftGameState.Initializing] controller to
     * [WeftGameState.Loading].
     *
     * Held messages are flushed to the new bridge in the order they were sent. Attaching a second
     * bridge replaces the first without calling its [WeftGameBridge.dispose], because the old
     * surface already released its own player.
     *
     * @throws WeftGameException when the controller was [unload]ed.
     */
    public fun attachBridge(bridge: WeftGameBridge) {
        checkNotUnloaded("attach a bridge")
        this.bridge = bridge
        if (stateFlow.value == WeftGameState.Initializing) {
            stateFlow.value = WeftGameState.Loading()
        }
        while (pendingMessages.isNotEmpty() && stateFlow.value !is WeftGameState.Error) {
            val message = pendingMessages.removeFirst()
            runBridgeStep { bridge.send(message) }
        }
    }

    /**
     * Sends one message to the running game.
     *
     * The message is delivered immediately when a bridge is attached, and held otherwise.
     *
     * @throws WeftGameException when the controller was [unload]ed.
     */
    public fun sendMessage(target: String, method: String, payload: String = "") {
        checkNotUnloaded("send a message")
        sendMessage(WeftGameMessage(target = target, method = method, payload = payload))
    }

    /** Sends an already built [message]; see [sendMessage]. */
    public fun sendMessage(message: WeftGameMessage) {
        checkNotUnloaded("send a message")
        val attachedBridge = bridge
        if (attachedBridge == null) {
            if (pendingMessages.size >= PENDING_MESSAGE_CAPACITY) pendingMessages.removeFirst()
            pendingMessages.addLast(message)
            return
        }
        runBridgeStep { attachedBridge.send(message) }
    }

    /**
     * Publishes a message the game sent to Weft code.
     *
     * Platform adapters call it from their reverse channel, for example a Unity game object calling
     * an Android channel or an iOS bridge forwarding `UnitySendMessage` back into the app.
     *
     * @return `false` when the controller was unloaded and the message was dropped.
     */
    public fun receiveMessage(message: WeftGameMessage): Boolean {
        if (unloaded) return false
        messageFlow.tryEmit(message)
        return true
    }

    /** Publishes a message the game sent, split into its three bridge fields; see [receiveMessage]. */
    public fun receiveMessage(target: String, method: String, payload: String = ""): Boolean =
        receiveMessage(WeftGameMessage(target = target, method = method, payload = payload))

    /**
     * Pauses a running game.
     *
     * Pausing while a platform loading step is still in progress is ignored: the engine has no
     * scene to hold yet, so the adapter keeps the loading state and the app pauses once it is
     * running. Calling it twice is harmless.
     */
    public fun pause() {
        if (unloaded) return
        if (stateFlow.value != WeftGameState.Running) return
        val attachedBridge = bridge ?: return
        runBridgeStep { attachedBridge.pause() }
        if (stateFlow.value == WeftGameState.Running) stateFlow.value = WeftGameState.Paused
    }

    /**
     * Resumes a paused game.
     *
     * The state changes only after the bridge accepted the call; resuming anything but a paused
     * game is ignored.
     */
    public fun resume() {
        if (unloaded) return
        if (stateFlow.value != WeftGameState.Paused) return
        val attachedBridge = bridge ?: return
        runBridgeStep { attachedBridge.resume() }
        if (stateFlow.value == WeftGameState.Paused) stateFlow.value = WeftGameState.Running
    }

    /**
     * Destroys the platform player and ends this controller.
     *
     * [WeftGameView] calls it when the surface leaves the composition, so moving to another screen
     * never keeps a Unity player, its GL context, or its audio alive. The call is terminal: a later
     * [sendMessage] or [attachBridge] throws [WeftGameException], and a new surface creates a new
     * controller. Pending messages are dropped and the state returns to
     * [WeftGameState.Initializing].
     */
    public fun unload() {
        if (unloaded) return
        unloaded = true
        val attachedBridge = bridge
        bridge = null
        pendingMessages.clear()
        if (attachedBridge != null) {
            try {
                attachedBridge.dispose()
            } catch (_: Throwable) {
                // Releasing a surface never reports a new error: the screen is already gone, so the
                // controller ends at Initializing even when the platform player was half destroyed.
            }
        }
        stateFlow.value = WeftGameState.Initializing
    }

    /**
     * Reports a platform lifecycle change.
     *
     * A platform adapter calls it while it loads the engine, when the game reports readiness, and
     * when it fails. Reporting [WeftGameState.Initializing] is rejected because only
     * [WeftGameController] itself returns to that state through [unload].
     *
     * @throws WeftGameException when the controller was [unload]ed or [nextState] is
     *   [WeftGameState.Initializing].
     */
    public fun transitionTo(nextState: WeftGameState) {
        checkNotUnloaded("change the game state")
        if (nextState == WeftGameState.Initializing) {
            throw WeftGameException(
                "A game surface cannot return to Initializing; create a new controller instead.",
            )
        }
        stateFlow.value = nextState
    }

    /** Runs a bridge call and reports its failure as [WeftGameState.Error] instead of crashing. */
    private inline fun runBridgeStep(step: () -> Unit) {
        try {
            step()
        } catch (failure: WeftGameException) {
            stateFlow.value = failureState(failure)
        } catch (failure: IllegalStateException) {
            stateFlow.value = failureState(failure)
        } catch (failure: IllegalArgumentException) {
            // A platform adapter that rejects its argument (for example a progress value) is a
            // surface failure, not a reason to take the app down.
            stateFlow.value = failureState(failure)
        }
    }

    /** [WeftGameState.Error] for [failure], with a message the state accepts. */
    private fun failureState(failure: Throwable): WeftGameState.Error {
        val message = failure.message?.takeIf { it.isNotBlank() } ?: DEFAULT_FAILURE_MESSAGE
        return WeftGameState.Error(message)
    }

    private fun checkNotUnloaded(action: String) {
        if (unloaded) {
            throw WeftGameException(
                "Cannot $action on an unloaded game controller. Create a new controller with rememberWeftGameController().",
            )
        }
    }

    /** Messages replayed to a collector that subscribes after the game already spoke. */
    private companion object {
        const val MESSAGE_REPLAY_CAPACITY = 16
        const val MESSAGE_BUFFER_CAPACITY = 48
        const val PENDING_MESSAGE_CAPACITY = 16
        const val DEFAULT_FAILURE_MESSAGE = "The game surface failed."
    }
}
