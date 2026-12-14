package run.thespot.weft.game.bevy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.UIKitView
import run.thespot.weft.core.game.WeftGameController
import run.thespot.weft.core.game.WeftGameState

/**
 * iOS Bevy surface.
 *
 * The surface hosts an `MTKView`, hands its `UIView` to `libweft_bevy_runtime` once Compose has given
 * it a size, and forwards the size, lifecycle and message transitions the native ABI is defined in
 * terms of. Bevy presents into the view's `CAMetalLayer` from its own thread; the Compose overlay
 * above it stays Kotlin.
 *
 * A consumer app links the runtime itself: `./gradlew :weft-game:bevy:buildBevyRustIos` builds
 * `weft_bevy_runtime.xcframework` and the app links it into the target that hosts the game. An app
 * that links nothing fails at its own link step, naming `weft_bevy_ios_create`, rather than drawing
 * an empty surface.
 */
@Composable
internal actual fun BevyGamePlatformSurface(
    controller: WeftGameController,
    config: BevyGameConfig,
    modifier: Modifier,
) {
    val density = LocalDensity.current.density

    key(controller, config) {
        val host = remember(controller, config) {
            BevyIosHost(controller = controller, config = config)
        }

        DisposableEffect(host) {
            host.attach()
            onDispose { host.detach() }
        }

        UIKitView(
            factory = host::view,
            modifier = modifier.onGloballyPositioned { coordinates ->
                // Compose reports pixels, which is what both the Bevy window and the Metal drawable
                // are measured in; the scale factor is the screen's.
                host.onSized(size = coordinates.size, scale = density)
            },
            update = { },
            onRelease = { host.detach() },
        )
    }
}

/** The native runtime is created once Compose gives the view a size, so a controller starts before it loads. */
internal actual fun bevyGamePlatformInitialState(
    @Suppress("UNUSED_PARAMETER") config: BevyGameConfig,
): WeftGameState = WeftGameState.Initializing
