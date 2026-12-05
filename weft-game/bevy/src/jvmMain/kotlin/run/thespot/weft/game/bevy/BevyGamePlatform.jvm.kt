package run.thespot.weft.game.bevy

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Desktop JVM has no Bevy runtime in this leaf.
 *
 * The native runtime is a `cdylib` built for `aarch64-linux-android` and loaded through the Android
 * class loader, so a Desktop composition reports [WeftGameState.Unsupported] and keeps the shared
 * screen honest instead of failing to build.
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
): WeftGameState = WeftGameState.Unsupported(bevyUnsupportedReason("Desktop JVM"))
