package run.thespot.weft.core.audio

import kotlinx.coroutines.flow.StateFlow

/**
 * Lifecycle of one sound the engine was asked to play.
 *
 * An engine reports what the platform actually reached, the same way a game surface reports its own
 * state: [Preparing] while a remote or a large asset is being decoded, [Playing] once the platform
 * player runs, and [Stopped] after a one-shot finished or a handle was stopped. A sound a target
 * cannot play reports [Failed] with the reason, so a screen can explain silence instead of leaving
 * it unexplained.
 */
public sealed interface WeftAudioPlaybackState {
    /** The engine accepted the cue and is loading or decoding it. */
    public data object Preparing : WeftAudioPlaybackState

    /** The platform player runs the sound; for a loop, this is the steady state. */
    public data object Playing : WeftAudioPlaybackState

    /** The sound ended: a one-shot finished, or the handle was stopped. */
    public data object Stopped : WeftAudioPlaybackState

    /**
     * The sound never played or ended early.
     *
     * @param reason operator-facing description, for example a missing asset. Never include a
     *   credential, a token, or player data.
     */
    public data class Failed(
        public val reason: String,
    ) : WeftAudioPlaybackState {
        init {
            require(reason.isNotBlank()) { "A failed sound needs a reason." }
        }
    }
}

/**
 * The engine's grip on one playing sound.
 *
 * A handle is what makes a loop parameterised: the caller keeps it and moves it with [update] while
 * the sound runs, and ends it with [stop]. A one-shot is played and forgotten - the handle still
 * reports when it finished, so a screen that wants the next event can wait for [state].
 *
 * A handle is thread-safe and terminal: [stop] may be called twice, and [update] after [stop] is
 * ignored rather than thrown, because a game loop that is one frame behind a screen change is a
 * normal race, not a bug worth crashing for.
 */
public interface WeftAudioHandle {
    /** The cue this handle plays. */
    public val cue: WeftAudioCue

    /** Where the sound is right now, observed by the screen that started it. */
    public val state: StateFlow<WeftAudioPlaybackState>

    /**
     * Moves a running loop.
     *
     * Ignored by a one-shot after it starts, and ignored after [stop]. The engine applies the
     * parameters it can on the installed platform and keeps the rest at their last applied value, so
     * a caller never has to branch on the target.
     */
    public fun update(parameters: WeftAudioParameters)

    /**
     * Ends the sound, ramping out over [fadeOutMillis].
     *
     * Stopping an already stopped handle is harmless.
     *
     * @param fadeOutMillis ramp length; defaults to the cue's own fade-out.
     */
    public fun stop(fadeOutMillis: Int = cue.fadeOutMillis)
}

/**
 * A temporary reduction of one bus, returned by [WeftAudioEngine.duck].
 *
 * Ducking is scoped rather than a value the caller has to remember to undo: the caller holds the
 * duck for as long as the reason lasts - a narrator line, a phone call, an interruption - and
 * [release] returns the bus to the gain it had before. Releasing twice is harmless, and two ducks on
 * the same bus do not stack: the deepest active duck wins, so two overlapping voice-overs do not
 * push the music twice as far down.
 */
public interface WeftAudioDuck {
    /** The bus this duck lowers. */
    public val bus: WeftAudioBus

    /** The gain this duck asks for inside the bus, `0f` to `1f`. */
    public val level: Float

    /**
     * Returns the bus to the gain it had before this duck.
     *
     * @param fadeMillis ramp back to the previous gain; `0` restores it immediately.
     */
    public fun release(fadeMillis: Int = 0)
}
