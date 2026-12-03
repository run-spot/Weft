package run.thespot.weft.game.unity

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Browser surface for builds that include `weft-game-unity` in a shared composition root.
 *
 * A Unity WebGL build is hosted by a DOM canvas and talks to the page through `postMessage`, which
 * this slice does not implement, so the controller starts [WeftGameState.Unsupported] and the
 * surface draws the placeholder. The message contract already fits that host: a WebGL bridge would
 * forward canvas messages through `WeftGameController.receiveMessage` and write outbound messages
 * to the same channel.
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
    "A Unity WebGL host (canvas plus postMessage bridge) is not part of this Weft release; " +
        "run this game on Android or iOS.",
)
