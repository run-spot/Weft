package run.thespot.weft.game.bevy

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * Platform surface that hosts the Bevy runtime for [controller].
 *
 * Android creates a `SurfaceView`, hands its `ANativeWindow` to `libweft_bevy_runtime.so`, and
 * forwards the surface, lifecycle, and message transitions the native ABI is defined in terms of.
 * Desktop, iOS and the browser have no runtime in this leaf and draw the unsupported placeholder.
 */
@Composable
internal expect fun BevyGamePlatformSurface(
    controller: WeftGameController,
    config: BevyGameConfig,
    modifier: Modifier,
)

/**
 * State a controller starts in on this target.
 *
 * Android begins at [WeftGameState.Initializing] because the native runtime is created when the
 * surface appears. Every other target starts at [WeftGameState.Unsupported], so a shared screen
 * explains the missing runtime instead of showing an empty box.
 */
internal expect fun bevyGamePlatformInitialState(config: BevyGameConfig): WeftGameState

/**
 * Reason a target without a Bevy runtime reports, naming the platform and what the leaf would need.
 *
 * The text is operator-facing: it says which surface could not start and why, without a stack trace
 * or a device-specific detail a shared screen cannot act on.
 */
internal fun bevyUnsupportedReason(platform: String): String =
    "Bevy runs on Android only in weft-game-bevy: the Android surface hands an ANativeWindow from a " +
        "SurfaceView to libweft_bevy_runtime.so. $platform has no Bevy runtime in this leaf, so the " +
        "game reports Unsupported instead of drawing an empty surface."
