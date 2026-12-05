package run.thespot.weft.game.unity

import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGamePlugin
import run.thespot.weft.core.game.WeftGameRenderer

/**
 * Unity engine implementation of the Weft game capability.
 *
 * ```kotlin
 * val weft = Weft {
 *     install(UnityGame) {
 *         autoPauseOnBackground = true
 *     }
 * }
 * ```
 *
 * The library never links a Unity binary. Android reaches `com.unity3d.player.UnityPlayer` from the
 * `unityLibrary` AAR the app exports, through reflection; iOS renders the view an app-supplied
 * `UnityFrameworkBridge` returns; Web mounts a Unity WebGL build on a DOM canvas and Desktop hosts
 * the same build in the operating system's web view. A Desktop or Web surface that names no build in
 * [UnityGameConfig.web] reports [run.thespot.weft.core.game.WeftGameState.Unsupported]. That keeps
 * the published artifact free of a several-hundred-megabyte player and lets every target of this
 * module compile and publish.
 *
 * A Koin consumer can install the same plugin through `UnityGameWeftContribution` instead of naming
 * it here.
 */
public object UnityGame : WeftGamePlugin<UnityGameConfig>() {
    override val pluginName: String = "UnityGame"

    override fun prepare(block: UnityGameConfig.() -> Unit): WeftGameEngine {
        val config = UnityGameConfig().apply(block)
        return UnityGameEngine(config)
    }
}

private class UnityGameEngine(
    private val config: UnityGameConfig,
) : WeftGameEngine {
    override val id: String = "unity"

    override val displayName: String = "Unity"

    override fun createController(): WeftGameController =
        WeftGameController(unityGamePlatformInitialState(config))

    override val renderer: WeftGameRenderer = { controller, modifier ->
        UnityGamePlatformSurface(
            controller = controller,
            config = config,
            modifier = modifier,
        )
    }
}
