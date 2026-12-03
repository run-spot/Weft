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
     */
    public var autoPauseOnBackground: Boolean = true
}
