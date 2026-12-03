package run.thespot.weft.core.game

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import run.thespot.weft.core.LocalWeft

/**
 * Creates the controller for the installed game engine and keeps it for this composition.
 *
 * The controller is keyed by the engine instance, so a recomposition reuses it, and it is released
 * with [WeftGameController.unload] when the composable leaves the tree. That release is what stops
 * a Unity player from surviving a screen change: the platform player, its GL context, and its audio
 * are destroyed here rather than when the process eventually dies.
 *
 * ```kotlin
 * WeftApp(weft) {
 *     val controller = rememberWeftGameController()
 *     WeftGameView(controller)
 * }
 * ```
 *
 * @throws run.thespot.weft.core.MissingWeftPluginException when no game engine is installed. A
 *   preview or a test installs a placeholder engine the same way an app installs the real one.
 */
@Composable
public fun rememberWeftGameController(): WeftGameController {
    val engine = LocalWeft.current.get<WeftGameEngine>()
    val controller = remember(engine) { engine.createController() }
    DisposableEffect(controller) {
        onDispose(controller::unload)
    }
    return controller
}

/**
 * Hosts the installed engine's game surface and an optional Compose overlay above it.
 *
 * The overlay is composed after the engine surface, so a HUD - score, pause button, joystick - is
 * ordinary Compose UI in the same tree: it reads the design-system tokens (`WeftTheme`), follows the app's design
 * system, and needs no platform view of its own. Its tests and previews never start a game engine
 * because the engine is resolved from [LocalWeft].
 *
 * ```kotlin
 * WeftGameView(controller, modifier = Modifier.fillMaxSize()) {
 *     WeftButton(text = if (isPaused) "Resume" else "Pause", onClick = ::togglePause)
 * }
 * ```
 *
 * @param controller controller created by [rememberWeftGameController] or by the engine.
 * @param modifier size and placement of the whole surface, overlay included.
 * @param overlay HUD content drawn above the engine surface.
 */
@Composable
public fun WeftGameView(
    controller: WeftGameController,
    modifier: Modifier = Modifier,
    overlay: @Composable BoxScope.() -> Unit = {},
): Unit {
    val engine = LocalWeft.current.get<WeftGameEngine>()
    Box(modifier) {
        engine.renderer(controller, Modifier.fillMaxSize())
        overlay()
    }
}
