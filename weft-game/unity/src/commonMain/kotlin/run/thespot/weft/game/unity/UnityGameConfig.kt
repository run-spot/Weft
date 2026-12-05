package run.thespot.weft.game.unity

/**
 * Configuration for the Unity game engine.
 *
 * The plugin keeps its settings here instead of in a global, so two runtimes in one process (a
 * test suite, for example) never share engine state.
 */
public class UnityGameConfig {
    /**
     * Whether the platform surface pauses and resumes the game with the host app's lifecycle.
     *
     * Enabled by default because a mobile app that stays in the background must not keep rendering:
     * on Android the surface follows `Lifecycle.Event.ON_PAUSE`/`ON_RESUME`, and on iOS it follows
     * `UIApplicationDidEnterBackgroundNotification`/`WillEnterForegroundNotification`. Turn it off
     * when the app drives [run.thespot.weft.core.game.WeftGameController.pause] itself, for example
     * to keep music playing over a modal screen.
     *
     * The Web and Desktop surfaces leave pausing to the controller because a browser tab pauses
     * itself; a build that implements its own pause opts in through
     * [UnityWebConfig.pauseGameObject].
     */
    public var autoPauseOnBackground: Boolean = true

    /**
     * WebGL build the Web and Desktop surfaces host.
     *
     * A Unity WebGL export is the only way to run a Unity game where no native player exists, so
     * this block is how one shared composition root reaches the browser and the Desktop window.
     * Leaving it empty keeps the previous behavior: those targets report
     * [run.thespot.weft.core.game.WeftGameState.Unsupported] and draw the placeholder. Android and
     * iOS ignore it because they link their own player.
     */
    public val web: UnityWebConfig = UnityWebConfig()
}
