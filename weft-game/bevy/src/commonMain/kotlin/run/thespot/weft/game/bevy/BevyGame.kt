package run.thespot.weft.game.bevy

import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameEngine
import run.thespot.weft.core.game.WeftGamePlugin
import run.thespot.weft.core.game.WeftGameRenderer

/**
 * Bevy engine implementation of the Weft game capability.
 *
 * ```kotlin
 * val weft = Weft {
 *     install(BevyGame) {
 *         autoPauseOnBackground = true
 *     }
 * }
 * ```
 *
 * The leaf links Bevy into an app the same way the Unity leaf links a player: the engine binary
 * belongs to the app, not to the published artifact. On Android the app packages
 * `libweft_bevy_runtime.so`, built from the `runtime/` crate beside this module, and the surface
 * hands the library an `ANativeWindow` from a `SurfaceView` instead of letting winit own a window.
 * Desktop, iOS and the browser have no Bevy runtime in this leaf, so a controller created there
 * starts at [run.thespot.weft.core.game.WeftGameState.Unsupported] and the renderer draws the reason
 * - a shared composition root still compiles, tests and publishes on every target.
 *
 * A Koin consumer can install the same plugin through `BevyGameWeftContribution` instead of naming
 * it here.
 */
public object BevyGame : WeftGamePlugin<BevyGameConfig>() {
    override val pluginName: String = "BevyGame"

    override fun prepare(block: BevyGameConfig.() -> Unit): WeftGameEngine =
        BevyGameEngine(BevyGameConfig().apply(block))
}

private class BevyGameEngine(
    private val config: BevyGameConfig,
) : WeftGameEngine {
    override val id: String = "bevy"

    override val displayName: String = "Bevy"

    override fun createController(): WeftGameController =
        WeftGameController(bevyGamePlatformInitialState(config))

    override val renderer: WeftGameRenderer = { controller, modifier ->
        BevyGamePlatformSurface(
            controller = controller,
            config = config,
            modifier = modifier,
        )
    }
}
