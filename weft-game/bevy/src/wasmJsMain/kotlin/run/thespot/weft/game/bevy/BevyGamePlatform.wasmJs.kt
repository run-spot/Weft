package run.thespot.weft.game.bevy

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * The browser has no Bevy runtime in this leaf.
 *
 * A Bevy Web build needs a wgpu browser backend and the wasm module itself, which belong to the app
 * the same way an Android `.so` does; this artifact therefore reports [WeftGameState.Unsupported] on
 * `wasmJs` and draws the reason.
 */
@Composable
internal actual fun BevyGamePlatformSurface(
    controller: WeftGameController,
    @Suppress("UNUSED_PARAMETER") config: BevyGameConfig,
    modifier: Modifier,
) {
    BevyGameUnsupportedSurface(controller = controller, modifier = modifier)
}

internal actual fun bevyGamePlatformInitialState(
    @Suppress("UNUSED_PARAMETER") config: BevyGameConfig,
): WeftGameState = WeftGameState.Unsupported(bevyUnsupportedReason("the browser"))
