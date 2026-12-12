package run.thespot.weft.core.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An audio engine that records what it was asked to play instead of making a sound.
 *
 * It is the engine a preview, a UI test, and a screenshot run install: the screen composes and
 * behaves exactly as it does with a real engine, every cue lands in [playedCues], and nothing needs
 * a device, an asset, or an audio session. It also answers the questions a test asks about mixing -
 * which bus a sound went to, which ducks were held, whether a loop was moved - without asserting on
 * platform calls.
 *
 * ```kotlin
 * val audio = WeftAudioRecordingEngine()
 * val weft = Weft { install(RecordingAudioPlugin(audio)) }
 * // ... compose a screen, tap a button ...
 * assertEquals(listOf("audio/tap.ogg"), audio.playedCues.map { (it.source as WeftAudioSource.Asset).path })
 * ```
 *
 * @param id stable identifier reported through [WeftAudioEngine.id].
 * @param displayName human-readable name reported through [WeftAudioEngine.displayName].
 */
public class WeftAudioRecordingEngine(
    override val id: String = "recording",
    override val displayName: String = "Recording audio",
) : WeftAudioEngine {
    private val stateFlow = MutableStateFlow<WeftAudioState>(WeftAudioState.Ready)
    override val state: StateFlow<WeftAudioState> = stateFlow.asStateFlow()

    private val gains = WeftAudioBus.entries.associateWith { 1f }.toMutableMap()

    private val played = mutableListOf<WeftAudioCue>()
    /** Every cue the engine was asked to play, in order. */
    public val playedCues: List<WeftAudioCue> get() = played.toList()

    private val stopped = mutableListOf<WeftAudioCue>()
    /** Every cue whose handle was stopped, in order. */
    public val stoppedCues: List<WeftAudioCue> get() = stopped.toList()

    private val handleList = mutableListOf<WeftAudioRecordingHandle>()
    /** Every handle this engine returned, in the order it was created. */
    public val handles: List<WeftAudioRecordingHandle> get() = handleList.toList()

    private val duckList = mutableListOf<WeftAudioRecordingDuck>()
    /** Every duck this engine handed out, including released ones. */
    public val ducks: List<WeftAudioRecordingDuck> get() = duckList.toList()

    /** Reasons passed to [suspend], in order. */
    public val suspendReasons: List<String> get() = suspendReasonsList.toList()
    private val suspendReasonsList = mutableListOf<String>()

    /** How many times the app resumed the engine. */
    public var resumeCount: Int = 0
        private set

    /** Whether [dispose] ran. */
    public var disposed: Boolean = false
        private set

    override fun play(cue: WeftAudioCue): WeftAudioHandle {
        played += cue
        val handle = WeftAudioRecordingHandle(
            cue = cue,
            initial = if (disposed) {
                WeftAudioPlaybackState.Failed("The audio engine was disposed.")
            } else {
                WeftAudioPlaybackState.Playing
            },
            onStop = { stopped += cue },
        )
        handleList += handle
        return handle
    }

    /**
     * Effective gain of [bus]: the value [setBusGain] last wrote, lowered by the deepest active duck.
     *
     * Computing it from the same two pieces a real engine mixes with is what lets a test assert the
     * mix a screen produces, not only the calls it made.
     */
    override fun busGain(bus: WeftAudioBus): Float {
        val base = gains.getValue(bus)
        val deepest = duckList
            .filter { it.bus == bus && !it.released }
            .minOfOrNull { it.level }
        return base * (deepest ?: 1f)
    }

    override fun setBusGain(bus: WeftAudioBus, gain: Float) {
        require(gain.isFinite() && gain in 0f..WeftAudioEngine.MAX_BUS_GAIN) {
            "A bus gain must be between 0f and ${WeftAudioEngine.MAX_BUS_GAIN}, but was $gain."
        }
        gains[bus] = gain
    }

    /** Gain [setBusGain] last wrote for [bus], before any duck. */
    public fun baseBusGain(bus: WeftAudioBus): Float = gains.getValue(bus)

    override fun duck(bus: WeftAudioBus, level: Float): WeftAudioDuck {
        require(level.isFinite() && level in 0f..1f) {
            "A duck level must be between 0f and 1f, but was $level."
        }
        val duck = WeftAudioRecordingDuck(bus = bus, level = level)
        duckList += duck
        return duck
    }

    override fun suspend(reason: String) {
        require(reason.isNotBlank()) { "A suspend reason must not be blank." }
        suspendReasonsList += reason
        stateFlow.value = WeftAudioState.Suspended(reason)
        handleList.forEach { it.markSuspended() }
    }

    override fun resume() {
        resumeCount += 1
        stateFlow.value = WeftAudioState.Ready
        handleList.filter { it.cue.loop }.forEach { it.markPlaying() }
    }

    override fun dispose() {
        disposed = true
        stateFlow.value = WeftAudioState.Unavailable("The audio engine was disposed.")
    }
}

/** Handle a [WeftAudioRecordingEngine] returns; it records updates and can be inspected by a test. */
public class WeftAudioRecordingHandle internal constructor(
    override val cue: WeftAudioCue,
    initial: WeftAudioPlaybackState,
    private val onStop: () -> Unit,
) : WeftAudioHandle {
    private val stateFlow = MutableStateFlow(initial)
    override val state: StateFlow<WeftAudioPlaybackState> = stateFlow.asStateFlow()

    /** Parameters passed to [update], in order. */
    public val updates: List<WeftAudioParameters> get() = updateList.toList()
    private val updateList = mutableListOf<WeftAudioParameters>()

    /** Fade lengths passed to [stop], in order. */
    public val stopFades: List<Int> get() = stopFadeList.toList()
    private val stopFadeList = mutableListOf<Int>()

    override fun update(parameters: WeftAudioParameters) {
        if (stateFlow.value != WeftAudioPlaybackState.Playing) return
        updateList += parameters
    }

    override fun stop(fadeOutMillis: Int) {
        if (stateFlow.value == WeftAudioPlaybackState.Stopped) return
        require(fadeOutMillis >= 0) { "A stop fade must not be negative, but was $fadeOutMillis." }
        stopFadeList += fadeOutMillis
        stateFlow.value = WeftAudioPlaybackState.Stopped
        onStop()
    }

    internal fun markSuspended() {
        if (cue.loop && stateFlow.value == WeftAudioPlaybackState.Playing) {
            stateFlow.value = WeftAudioPlaybackState.Preparing
        }
    }

    internal fun markPlaying() {
        if (stateFlow.value == WeftAudioPlaybackState.Preparing) {
            stateFlow.value = WeftAudioPlaybackState.Playing
        }
    }
}

/** Duck a [WeftAudioRecordingEngine] hands out; [released] tells a test the caller let it go. */
public class WeftAudioRecordingDuck internal constructor(
    override val bus: WeftAudioBus,
    override val level: Float,
) : WeftAudioDuck {
    /** Whether [release] ran. */
    public var released: Boolean = false
        private set

    /** Fade length of the release, or `null` before it happened. */
    public var releaseFadeMillis: Int? = null
        private set

    override fun release(fadeMillis: Int) {
        require(fadeMillis >= 0) { "A duck release fade must not be negative, but was $fadeMillis." }
        released = true
        releaseFadeMillis = fadeMillis
    }
}

/** Plugin that installs [engine], for a preview, a test, or a screenshot run. */
public class WeftAudioRecordingPlugin(
    private val engine: WeftAudioRecordingEngine = WeftAudioRecordingEngine(),
) : WeftAudioPlugin<Unit>() {
    override val pluginName: String = "WeftAudioRecording"

    /** The engine this plugin installs, so a test keeps the reference it asserts on. */
    public val recordingEngine: WeftAudioRecordingEngine get() = engine

    override fun prepare(block: Unit.() -> Unit): WeftAudioEngine = engine
}
