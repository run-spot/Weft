package run.thespot.weft.rive

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.concurrent.Volatile

/**
 * Drives one Rive surface and owns the state a screen observes.
 *
 * The controller is the only object a screen talks to. It keeps the platform-neutral lifecycle
 * ([state] and [isPlaying]), forwards property writes to the attached platform surface, and
 * publishes the number properties a screen subscribes to through [numberFlow]. A platform surface
 * creates the runtime and attaches its binding, so the same screen code drives Rive on Android,
 * iOS, and the browser:
 *
 * ```kotlin
 * val rive = rememberWeftRiveState(source = onboarding, stateMachine = "Flow")
 * WeftRive(rive, modifier = Modifier.fillMaxSize())
 * LaunchedEffect(Unit) { rive.fireTrigger("Start") }
 * ```
 *
 * ### Delivery
 *
 * A screen restores its data before the surface exists, so a write that arrives while no binding
 * is attached is held in a bounded queue ([PENDING_COMMAND_CAPACITY]) and flushed in order when a
 * binding attaches. A repeated write to the same property keeps only its newest value, and the
 * oldest entry is dropped when the queue is full: a restored screen must never fail because of an
 * unbounded backlog.
 *
 * A number property a screen asked for through [numberFlow] before the surface existed is observed
 * as soon as the binding attaches, which is why the flow survives an attach that happens later.
 *
 * ### Threading
 *
 * The controller is main-thread state: Compose calls it on the main thread, and the platform
 * surfaces report from the same thread, the way a view system and UIKit do. The state and playing
 * flows are thread-safe on their own, and [attach], [detach], and the number publisher use
 * [Volatile] so a report that races a closing surface is dropped instead of touching a released
 * runtime.
 */
public class WeftRiveController internal constructor(
    /** The document this surface plays. */
    public val source: WeftRiveSource,
    /** The artboard name to draw, or `null` for the one the file authors as its default. */
    public val artboard: String?,
    /** The state machine name to run, or `null` for the artboard's default state machine. */
    public val stateMachine: String?,
    initialState: WeftRiveState,
    autoplay: Boolean,
) {
    private val stateFlow = MutableStateFlow(initialState)

    /** Current lifecycle, observed by the screen and by [WeftRive] tests. */
    public val state: StateFlow<WeftRiveState> = stateFlow.asStateFlow()

    private val playingFlow = MutableStateFlow(autoplay)

    /** Whether the state machine advances; the surface follows it, the screen only observes it. */
    public val isPlaying: StateFlow<Boolean> = playingFlow.asStateFlow()

    // The surface publishes numbers from the main thread it was handed, and a composition may read
    // them from another, so the reference is published across threads.
    @Volatile
    private var binding: WeftRiveBinding? = null

    private val pending = ArrayDeque<WeftRiveCommand>()

    private val numberFlows = mutableMapOf<String, MutableSharedFlow<Float>>()

    /**
     * Starts the state machine.
     *
     * The call is held until a surface attaches and is ignored when the state is
     * [WeftRiveState.Error] or [WeftRiveState.Unsupported], because those surfaces have nothing to
     * play. Calling it while it already plays is harmless.
     */
    public fun play() {
        if (stateFlow.value.reportsFailure()) return
        playingFlow.value = true
        deliver(WeftRiveCommand.Play)
    }

    /**
     * Pauses the state machine, keeping its state so [play] resumes where it stopped.
     *
     * The call is held until a surface attaches and ignored on a surface that reports failure.
     */
    public fun pause() {
        if (stateFlow.value.reportsFailure()) return
        playingFlow.value = false
        deliver(WeftRiveCommand.Pause)
    }

    /**
     * Restarts the state machine from its authored entry state and plays it.
     *
     * This is what a screen calls after it re-applies its data, so the artboard animates the values
     * it was given instead of continuing from wherever it was.
     */
    public fun reset() {
        if (stateFlow.value.reportsFailure()) return
        playingFlow.value = true
        deliver(WeftRiveCommand.Reset)
    }

    /**
     * Writes a boolean data-binding property.
     *
     * @param path the property path inside the view model instance, for example `"isLoading"`.
     */
    public fun setBoolean(path: String, value: Boolean) {
        deliver(WeftRiveCommand.SetBoolean(path, value))
    }

    /**
     * Writes a number data-binding property.
     *
     * @param path the property path inside the view model instance, for example `"progress"`.
     */
    public fun setNumber(path: String, value: Float) {
        deliver(WeftRiveCommand.SetNumber(path, value))
    }

    /**
     * Writes a string data-binding property.
     *
     * @param path the property path inside the view model instance, for example `"title"`.
     */
    public fun setString(path: String, value: String) {
        deliver(WeftRiveCommand.SetString(path, value))
    }

    /**
     * Writes an enum data-binding property.
     *
     * @param path the property path inside the view model instance, for example `"mood"`.
     * @param value the enum value's authored name, exactly as the Rive editor spells it.
     */
    public fun setEnum(path: String, value: String) {
        deliver(WeftRiveCommand.SetEnum(path, value))
    }

    /**
     * Fires a trigger data-binding property once.
     *
     * @param path the property path inside the view model instance, for example `"celebrate"`.
     */
    public fun fireTrigger(path: String) {
        deliver(WeftRiveCommand.FireTrigger(path))
    }

    /**
     * Publishes the values of a number data-binding property while a surface is attached.
     *
     * The flow never completes and reports the property's current value as its first item, so a
     * screen that subscribes while the file is still loading still sees values once it is ready.
     * Asking before the surface exists is supported: the property is observed when the binding
     * attaches.
     *
     * @param path the property path inside the view model instance, for example `"progress"`.
     */
    public fun numberFlow(path: String): Flow<Float> {
        val flow = numberFlows.getOrPut(path) {
            MutableSharedFlow(extraBufferCapacity = NUMBER_BUFFER_CAPACITY)
        }
        binding?.let { attached -> runStep { attached.observeNumber(path) } }
        return flow.asSharedFlow()
    }

    /**
     * Registers the platform [binding] and flushes the writes it was not there to receive.
     *
     * Attaching a second binding replaces the first without releasing it, because the surface that
     * owned the previous one released its own runtime before it went away.
     */
    internal fun attach(binding: WeftRiveBinding) {
        this.binding = binding
        while (pending.isNotEmpty()) {
            val command = pending.removeFirst()
            runStep { command.applyTo(binding) }
        }
        numberFlows.keys.toList().forEach { path ->
            runStep { binding.observeNumber(path) }
        }
    }

    /** Releases the platform surface; the runtime itself is released by the surface that owns it. */
    internal fun detach() {
        binding = null
        if (stateFlow.value is WeftRiveState.Ready) {
            stateFlow.value = WeftRiveState.Initializing
        }
    }

    /**
     * Reports a platform lifecycle change.
     *
     * [WeftRiveState.Initializing] is not a platform report: only [detach] returns to it, because a
     * surface that owns a runtime has already started. A surface that passes it is ignored rather
     * than throwing inside a frame callback.
     */
    internal fun transitionTo(nextState: WeftRiveState) {
        if (nextState == WeftRiveState.Initializing) return
        stateFlow.value = nextState
    }

    /**
     * Publishes one observed value to the collectors of [path] and to nothing else.
     *
     * A platform binding calls it from the main thread for a property a screen asked about; a value
     * for a path nobody reads is dropped instead of growing a buffer.
     */
    internal fun publishNumber(path: String, value: Float) {
        numberFlows[path]?.tryEmit(value)
    }

    /** Delivers one command or holds it until a surface attaches. */
    private fun deliver(command: WeftRiveCommand) {
        if (stateFlow.value.reportsFailure()) return
        val attached = binding
        if (attached == null) {
            pending.removeAll { it.sameTargetAs(command) }
            if (pending.size >= PENDING_COMMAND_CAPACITY) pending.removeFirst()
            pending.addLast(command)
            return
        }
        runStep { command.applyTo(attached) }
    }

    /** Runs a platform step and reports its failure as [WeftRiveState.Error] instead of crashing. */
    private inline fun runStep(step: () -> Unit) {
        try {
            step()
        } catch (failure: IllegalStateException) {
            stateFlow.value = failureState(failure)
        } catch (failure: IllegalArgumentException) {
            // A runtime that rejects its argument (an unknown property path, a closed file) is a
            // surface failure, not a reason to take the app down.
            stateFlow.value = failureState(failure)
        }
    }

    private fun failureState(failure: Throwable): WeftRiveState.Error =
        WeftRiveState.Error(failure.message?.takeIf { it.isNotBlank() } ?: DEFAULT_FAILURE_MESSAGE)

    /** True for states in which a play, pause, or reset cannot reach a runtime. */
    private fun WeftRiveState.reportsFailure(): Boolean =
        this is WeftRiveState.Error || this is WeftRiveState.Unsupported

    private companion object {
        const val PENDING_COMMAND_CAPACITY = 16
        const val NUMBER_BUFFER_CAPACITY = 16
        const val DEFAULT_FAILURE_MESSAGE = "The Rive surface failed."
    }
}
