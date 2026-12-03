package run.thespot.weft.core.game

/**
 * Lifecycle of the game surface installed through a [WeftGameEngine].
 *
 * The platform adapter owns the transitions and reports them through
 * [WeftGameController.transitionTo]; a screen only observes
 * [WeftGameController.state] and never infers the state from its own effects. A state that a
 * platform cannot reach, such as [Unsupported] on a target without a game runtime, is reported by
 * the adapter instead of being hidden behind an empty surface.
 */
public sealed interface WeftGameState {
    /**
     * Nothing has been asked to load yet: the controller was created, but no platform player is
     * attached. A controller in this state accepts messages and holds them until a bridge is
     * attached.
     */
    public data object Initializing : WeftGameState

    /**
     * The platform player exists and is loading an engine or a scene.
     *
     * @param progress completion between `0f` and `1f`, or `null` when the engine reports no
     *   measurable progress. Unity exposes no portable progress callback, so a Unity adapter
     *   normally reports `null` and leaves the state at [Loading] until the game reports ready.
     */
    public data class Loading(
        public val progress: Float? = null,
    ) : WeftGameState {
        init {
            require(progress == null || progress.isFinite() && progress in 0f..1f) {
                "Game loading progress must be null or between 0f and 1f, but was $progress."
            }
        }
    }

    /** The game loop is running and the surface accepts input. */
    public data object Running : WeftGameState

    /** The game loop is paused; the platform player keeps its scene but must not consume frames. */
    public data object Paused : WeftGameState

    /**
     * The platform player failed, so the surface cannot run the game.
     *
     * @param message operator-facing description. Never include a credential, a token, or player
     *   personal data.
     */
    public data class Error(
        public val message: String,
    ) : WeftGameState {
        init {
            require(message.isNotBlank()) { "A game error state needs a message." }
        }
    }

    /**
     * The installed engine has no runtime for this target, for example Unity on Desktop JVM or the
     * browser.
     *
     * This is a configuration outcome, not a failure of the game: shared composition roots still
     * compile and render, and the surface explains the missing runtime.
     *
     * @param reason why this target cannot run the engine, naming the platform and the missing
     *   runtime.
     */
    public data class Unsupported(
        public val reason: String,
    ) : WeftGameState {
        init {
            require(reason.isNotBlank()) { "An unsupported game state needs a reason." }
        }
    }
}
