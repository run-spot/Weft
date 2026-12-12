package run.thespot.weft.core.audio

import kotlinx.coroutines.flow.StateFlow

/**
 * Provider-neutral audio capability exposed through the Weft plugin registry.
 *
 * Audio is a capability, not a library an app picks per screen: an app installs exactly one engine,
 * and every screen that makes a sound - a tap, an engine note, a soundtrack - reads this interface
 * from [run.thespot.weft.core.LocalWeft]. Implementations declare
 * [run.thespot.weft.core.WeftPlugin.type] as `WeftAudioEngine::class` (the [WeftAudioPlugin] base
 * class does this), so installing a second engine fails with
 * [run.thespot.weft.core.DuplicateWeftPluginException] instead of letting two mixers fight over the
 * device: on Android that fight is two `AudioManager` focus holders, and the loser's sounds simply
 * stop.
 *
 * The engine is the app's mixer. It owns one gain per [WeftAudioBus], the ducks that temporarily
 * lower a bus, and the voices it started, so a screen never coordinates with another screen. No
 * engine SDK or platform type appears in this interface: a leaf supplies the platform player behind
 * it.
 *
 * The methods are safe to call from the main thread at any time, including before the platform
 * player exists: a cue that cannot start reports [WeftAudioPlaybackState.Failed] through its handle,
 * and a target without a runtime reports [WeftAudioState.Unavailable] rather than throwing.
 *
 * ```kotlin
 * val weft = Weft { install(SystemAudio) }
 * val audio = weft.get<WeftAudioEngine>()
 * audio.play(WeftAudioCue.ui(WeftAudioSource.Asset("audio/tap.ogg")))
 * ```
 */
public interface WeftAudioEngine {
    /** Stable identifier used by diagnostics and the harness, for example `system`. */
    public val id: String

    /** Human-readable engine name shown in diagnostics, for example `System audio`. */
    public val displayName: String

    /** The one lifecycle state the app shares; see [WeftAudioState]. */
    public val state: StateFlow<WeftAudioState>

    /**
     * Plays [cue] and returns the handle that drives it.
     *
     * The call returns immediately: a platform player loads the sound asynchronously, and the handle
     * reports [WeftAudioPlaybackState.Preparing] until it starts. A cue this target cannot play
     * returns a handle in [WeftAudioPlaybackState.Failed] with the reason, so the caller keeps one
     * code path on every platform.
     *
     * @throws run.thespot.weft.core.WeftPluginException never for a playable cue; a suspended or
     *   unavailable engine reports through the handle instead of throwing at the call site.
     */
    public fun play(cue: WeftAudioCue): WeftAudioHandle

    /** Current gain of [bus], `0f` to [MAX_BUS_GAIN], after ducks. */
    public fun busGain(bus: WeftAudioBus): Float

    /**
     * Sets the gain of [bus] for the whole runtime, `0f` to [MAX_BUS_GAIN].
     *
     * This is the value a settings screen writes: a muted music bus stays muted for every screen
     * until it is set again. The engine keeps it across [suspend] and [resume], and a persistence
     * layer is the app's own choice.
     *
     * @throws IllegalArgumentException when [gain] is not finite or outside `0f..`[MAX_BUS_GAIN].
     */
    public fun setBusGain(bus: WeftAudioBus, gain: Float)

    /**
     * Lowers [bus] to [level] until the returned duck is released.
     *
     * The standard use is a voice-over over music: `duck(WeftAudioBus.Music)` while the line plays,
     * `release()` when it ends. Two ducks on one bus do not stack - the deepest active one wins - and
     * a released duck leaves the bus at the gain it had before, including another duck still active.
     *
     * @param level gain multiplier inside the bus, `0f` to `1f`.
     */
    public fun duck(bus: WeftAudioBus, level: Float = DEFAULT_DUCK_LEVEL): WeftAudioDuck

    /**
     * Pauses every sound and remembers what was playing.
     *
     * The host calls it when the app leaves the foreground, and a game calls it with its own pause
     * screen. Loops restart on [resume]; a one-shot that was cut short is not replayed.
     *
     * @param reason what paused playback, carried in [WeftAudioState.Suspended].
     */
    public fun suspend(reason: String = SUSPEND_REASON_APP)

    /** Returns to [WeftAudioState.Ready] and restarts the loops [suspend] stopped. */
    public fun resume()

    /**
     * Releases the platform player.
     *
     * The runtime owns the engine for the app's lifetime, so a screen never calls this. After it,
     * every handle reports [WeftAudioPlaybackState.Stopped] and [play] returns a handle that fails.
     */
    public fun dispose()

    public companion object {
        /** Highest bus gain the contract accepts, leaving headroom for cues that ask for more. */
        public const val MAX_BUS_GAIN: Float = 1f

        /** Music level under a voice-over when the caller names none: audible, clearly behind. */
        public const val DEFAULT_DUCK_LEVEL: Float = 0.35f

        /** Reason reported when the host pauses the app itself. */
        public const val SUSPEND_REASON_APP: String = "app"

        /** Reason reported when another app took audio focus. */
        public const val SUSPEND_REASON_FOCUS_LOST: String = "focusLost"
    }
}
