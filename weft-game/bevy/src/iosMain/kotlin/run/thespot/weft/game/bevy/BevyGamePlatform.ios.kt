package run.thespot.weft.game.bevy

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * iOS has no Bevy runtime in this leaf.
 *
 * Bevy renders through wgpu and the surface must hand it a native window; this artifact targets the
 * Android `SurfaceView` path only, so iOS reports [WeftGameState.Unsupported] and draws the reason
 * rather than an empty surface.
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
): WeftGameState = WeftGameState.Unsupported(bevyUnsupportedReason("iOS"))
