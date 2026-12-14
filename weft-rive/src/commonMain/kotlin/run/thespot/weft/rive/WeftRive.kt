package run.thespot.weft.rive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * Creates the controller that owns one Rive surface.
 *
 * The controller is remembered against the document and the two names it plays, so a screen that
 * passes the same [WeftRiveSource] across recompositions keeps one runtime, and a screen that swaps
 * the document gets a new one (the old surface releases its file when it leaves the composition).
 * [autoplay] is part of the key because it decides the state the runtime is created in.
 *
 * ```kotlin
 * val rive = rememberWeftRiveState(source = remember { WeftRiveSource.Bytes("hero", bytes) })
 * WeftRive(rive, modifier = Modifier.height(220.dp))
 * ```
 *
 * @param artboard the artboard name, or `null` for the file's authored default.
 * @param stateMachine the state machine name, or `null` for the artboard's default.
 * @param autoplay whether the state machine starts as soon as the file is live; [WeftRiveController.pause]
 *   and [WeftRiveController.play] change it afterwards.
 */
@Composable
public fun rememberWeftRiveState(
    source: WeftRiveSource,
    artboard: String? = null,
    stateMachine: String? = null,
    autoplay: Boolean = true,
): WeftRiveController {
    val controller = remember(source, artboard, stateMachine, autoplay) {
        WeftRiveController(
            source = source,
            artboard = artboard,
            stateMachine = stateMachine,
            initialState = weftRivePlatformInitialState(),
            autoplay = autoplay,
        )
    }
    DisposableEffect(controller) {
        onDispose { controller.detach() }
    }
    return controller
}

/**
 * Draws a Rive artboard and lets the caller draw its own content above it.
 *
 * The surface comes first and [overlay] second, so a HUD, a label, or a `WeftButton` built from the
 * design system sits in the same composition tree as the animation instead of in a second window.
 * A target without a Rive runtime draws the reason it has none and still composes [overlay], so a
 * shared screen keeps its layout on Desktop.
 *
 * ```kotlin
 * WeftRive(controller = rive, modifier = Modifier.fillMaxSize()) {
 *     WeftButton(text = "Celebrate", onClick = { rive.fireTrigger("celebrate") })
 * }
 * ```
 *
 * @param fit how the artboard scales inside the surface.
 * @param alignment where the artboard sits when the fit leaves spare room.
 * @param touch which touches the artboard receives; see [WeftRiveTouch].
 * @param overlayDrawsOverCompose true when [overlay] must be visible above a Rive artboard that is
 *   itself transparent. Only iOS acts on it, because its UIKit surface can be placed either behind
 *   or above the Compose canvas; the default keeps the artboard behind Compose, which is what a
 *   background animation needs.
 * @param overlay content drawn above the surface, in the surface's box.
 */
@Composable
public fun WeftRive(
    controller: WeftRiveController,
    modifier: Modifier = Modifier,
    fit: WeftRiveFit = WeftRiveFit.Contain,
    alignment: WeftRiveAlignment = WeftRiveAlignment.Center,
    touch: WeftRiveTouch = WeftRiveTouch.Rive,
    overlayDrawsOverCompose: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val config = remember(fit, alignment, touch, overlayDrawsOverCompose) {
        WeftRiveConfig(
            fit = fit,
            alignment = alignment,
            touch = touch,
            overlayDrawsOverCompose = overlayDrawsOverCompose,
        )
    }
    Box(modifier) {
        WeftRivePlatformSurface(
            controller = controller,
            config = config,
            modifier = Modifier.fillMaxSize(),
        )
        overlay()
    }
}
