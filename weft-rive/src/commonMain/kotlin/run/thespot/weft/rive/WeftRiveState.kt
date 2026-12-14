package run.thespot.weft.rive

/**
 * Lifecycle of the Rive surface a [WeftRive] draws.
 *
 * The platform surface owns the transitions and reports them through
 * [WeftRiveController.transitionTo]; a screen observes [WeftRiveController.state] instead of
 * inferring the state from its own effects. A target without a Rive runtime reports
 * [Unsupported] rather than hiding the absence behind an empty box, exactly like
 * `WeftGameState.Unsupported` does for a game engine.
 */
public sealed interface WeftRiveState {
    /** The controller exists, but no platform surface has claimed it yet. */
    public data object Initializing : WeftRiveState

    /** The file, its artboard, and its state machine are live and the artboard is drawn. */
    public data object Ready : WeftRiveState

    /**
     * The platform surface could not load the file.
     *
     * @param message operator-facing description. Never include a credential or personal data.
     */
    public data class Error(
        public val message: String,
    ) : WeftRiveState {
        init {
            require(message.isNotBlank()) { "A Rive error state needs a message." }
        }
    }

    /**
     * This target has no Rive runtime for the leaf, so the surface draws the reason instead.
     *
     * This is a configuration outcome rather than a failure of the file: a shared composition root
     * still compiles, previews, and publishes on every target, and Desktop reports it while the
     * leaf ships no JVM runtime.
     *
     * @param reason why this target cannot host Rive, naming the platform and the missing runtime.
     */
    public data class Unsupported(
        public val reason: String,
    ) : WeftRiveState {
        init {
            require(reason.isNotBlank()) { "An unsupported Rive state needs a reason." }
        }
    }
}
