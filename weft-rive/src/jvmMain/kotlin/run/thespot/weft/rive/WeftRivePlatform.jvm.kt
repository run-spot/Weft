package run.thespot.weft.rive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Desktop JVM has no Rive runtime in this leaf.
 *
 * Rive ships three official runtimes - `app.rive:rive-android`, `rive-app/rive-ios`, and
 * `@rive-app/canvas` - and publishes nothing for the JVM: the C++ `rive-runtime` behind them renders
 * through Metal, Vulkan, D3D, GL, or WebGPU and exposes no Skia or JNI backend, so a Desktop surface
 * would have to be a separate module wrapping the engine. A shared screen keeps compiling, previewing,
 * and publishing on Desktop because this surface reports
 * [WeftRiveState.Unsupported] and draws the reason.
 */
@Composable
internal actual fun WeftRivePlatformSurface(
    controller: WeftRiveController,
    @Suppress("UNUSED_PARAMETER") config: WeftRiveConfig,
    modifier: Modifier,
) {
    WeftRiveUnsupportedSurface(controller = controller, modifier = modifier)
}

internal actual fun weftRivePlatformInitialState(): WeftRiveState = WeftRiveState.Unsupported(
    weftRiveUnsupportedReason(platform = "Desktop JVM", runtime = "Java runtime"),
)
