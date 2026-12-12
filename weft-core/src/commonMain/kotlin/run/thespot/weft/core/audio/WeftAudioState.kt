package run.thespot.weft.core.audio

/**
 * Lifecycle of the installed audio engine.
 *
 * The engine reports the one state the whole app shares, so a settings screen and a game screen read
 * the same answer. A target without a runtime reports [Unavailable] instead of pretending to play,
 * and an engine that lost the platform's audio focus reports [Suspended] so a screen can offer to
 * resume rather than silently staying quiet.
 */
public sealed interface WeftAudioState {
    /** The engine can play sound now. */
    public data object Ready : WeftAudioState

    /**
     * Playback is paused on purpose and the engine keeps what was playing.
     *
     * The host leaving the foreground, another app taking audio focus, or a screen muting the game
     * moves the engine here. [WeftAudioEngine.resume] returns it to [Ready] and restarts the loops
     * the engine held.
     *
     * @param reason why playback paused, for example `background` or `focusLost`.
     */
    public data class Suspended(
        public val reason: String,
    ) : WeftAudioState {
        init {
            require(reason.isNotBlank()) { "A suspended audio engine needs a reason." }
        }
    }

    /**
     * The installed engine has no runtime on this target.
     *
     * A configuration outcome, not a failure: a shared composition root still compiles and runs, the
     * engine accepts cues and answers them with [WeftAudioPlaybackState.Failed], and the app can say
     * which platform is silent.
     *
     * @param reason platform and the runtime it would need.
     */
    public data class Unavailable(
        public val reason: String,
    ) : WeftAudioState {
        init {
            require(reason.isNotBlank()) { "An unavailable audio engine needs a reason." }
        }
    }

    /**
     * The engine could not start or lost the platform player.
     *
     * @param message operator-facing description. Never include a credential or player data.
     */
    public data class Error(
        public val message: String,
    ) : WeftAudioState {
        init {
            require(message.isNotBlank()) { "A failed audio engine needs a message." }
        }
    }
}
