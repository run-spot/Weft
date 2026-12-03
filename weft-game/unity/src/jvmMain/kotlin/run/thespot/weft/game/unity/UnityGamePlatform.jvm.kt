package run.thespot.weft.game.unity

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Desktop JVM surface for builds that include `weft-game-unity` in a shared composition root.
 *
 * Unity ships no Desktop JVM player for a mobile export, so the controller starts
 * [WeftGameState.Unsupported] and the surface draws the placeholder. Shared screens and HUD
 * composables still compile and run, and the reason is reported to the app instead of failing at
 * first use.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal actual fun UnityGamePlatformSurface(
    controller: WeftGameController,
    config: UnityGameConfig,
    modifier: Modifier,
) {
    UnityGameUnsupportedSurface(controller = controller, modifier = modifier)
}

internal actual fun unityGamePlatformInitialState(): WeftGameState = WeftGameState.Unsupported(
    "Unity provides no Desktop (JVM) player; run this game on Android or iOS.",
)
