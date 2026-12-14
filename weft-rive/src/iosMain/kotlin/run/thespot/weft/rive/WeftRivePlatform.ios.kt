@file:OptIn(BetaInteropApi::class, ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.rive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.create
import swiftPMImport.run.thespot.weft.weft.rive.WeftRiveView

/** The façade builds the runtime when the view loads, so a controller starts before anything loads. */
internal actual fun weftRivePlatformInitialState(): WeftRiveState = WeftRiveState.Initializing

/**
 * iOS Rive surface.
 *
 * The view is `WeftRiveView` from the checked-in `WeftRiveKit` package: the current `RiveRuntime` API
 * (`Rive`, `RiveUIView`, `ViewModelInstance`) is Swift-only, so the Kotlin side owns no vendor type
 * and instead hands over the file's bytes, the two artboard names, the play state, and the layout
 * it wants, then forwards property writes by path.
 *
 * The surface stays behind the Compose canvas unless the caller draws over it
 * ([WeftRiveConfig.overlayDrawsOverCompose]): a Rive artboard is transparent by default, so a
 * background animation belongs under the content, and a UIKit view placed as an overlay would both
 * cover the content and stop refracting the screen behind it.
 */
@Composable
internal actual fun WeftRivePlatformSurface(
    controller: WeftRiveController,
    config: WeftRiveConfig,
    modifier: Modifier,
) {
    val view = remember { WeftRiveView(CGRectMake(0.0, 0.0, 0.0, 0.0)) }
    val state by controller.state.collectAsState()

    LaunchedEffect(view, controller) {
        // The Swift declaration is `load(data:...)`; its fixed Objective-C selector is
        // `loadData:artboard:stateMachine:autoplay:fit:alignment:onState:`, and Kotlin names the
        // method after the selector's first piece.
        view.loadData(
            controller.documentBytes.toNSData(),
            controller.artboard,
            controller.stateMachine,
            controller.isPlaying.value,
            config.fit.facadeName(),
            config.alignment.facadeName(),
            { status, message ->
                // The binding arrives with the loaded runtime, so a write the screen made while the
                // file was decoding is still queued in the controller and lands on a live view model
                // instance instead of a nil one.
                if (status == "ready") {
                    controller.attach(IosRiveBinding(view = view, controller = controller))
                }
                controller.transitionTo(status.toRiveState(message))
            },
        )
    }

    DisposableEffect(view) {
        onDispose {
            controller.detach()
            view.dispose()
        }
    }

    Box(modifier) {
        UIKitView(
            factory = { view },
            modifier = Modifier.fillMaxSize(),
            update = { surface ->
                // The runtime does not hit-test a transparent Metal view away by itself, so an
                // animation drawn over screen controls has to say it receives no touches.
                surface.setInteractionEnabled(config.touch != WeftRiveTouch.Passthrough)
                surface.setFit(config.fit.facadeName(), config.alignment.facadeName())
            },
            properties = UIKitInteropProperties(placedAsOverlay = config.overlayDrawsOverCompose),
        )
        if (state is WeftRiveState.Error) {
            WeftRiveUnsupportedSurface(controller = controller, modifier = Modifier.fillMaxSize())
        }
    }
}

/**
 * Forwards the controller's writes to the loaded `WeftRiveView`.
 *
 * Playback travels through the view's own pause flag rather than `playing = …` in the composition,
 * and the property writes are positional-addressed exactly like the other two targets. The view
 * releases its observers and its runtime in [WeftRiveView.dispose], which the surface calls when it
 * leaves the composition.
 */
private class IosRiveBinding(
    private val view: WeftRiveView,
    private val controller: WeftRiveController,
) : WeftRiveBinding {
    private val observed = mutableSetOf<String>()

    override fun play() {
        view.setPaused(false)
    }

    override fun pause() {
        view.setPaused(true)
    }

    override fun reset() {
        // RiveRuntime restarts a state machine by recreating it; a data-bound file restarts by
        // re-applying its values, which the caller does with the setters.
    }

    override fun setBoolean(path: String, value: Boolean) {
        view.setBoolean(path, value)
    }

    override fun setNumber(path: String, value: Float) {
        view.setNumber(path, value.toDouble())
    }

    override fun setString(path: String, value: String) {
        view.setString(path, value)
    }

    override fun setEnum(path: String, value: String) {
        view.setEnum(path, value)
    }

    override fun fireTrigger(path: String) {
        view.fireTrigger(path)
    }

    override fun observeNumber(path: String) {
        if (!observed.add(path)) return
        view.observeNumber(path) { value -> controller.publishNumber(path, value.toFloat()) }
    }
}

/**
 * The bytes the façade loads, in Foundation's type.
 *
 * `NSData.create` copies the buffer, so the Kotlin array may be collected while the runtime still
 * holds the document.
 */
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned -> NSData.create(bytes = pinned.addressOf(0), length = size.toULong()) }
}

/**
 * The status the façade reports, as the controller's lifecycle.
 *
 * The status arrives nullable because the façade's block is declared with an optional string, so a
 * missing status is treated like the loading report it stands in for.
 */
private fun String?.toRiveState(message: String?): WeftRiveState =
    when (this) {
        "ready" -> WeftRiveState.Ready
        "error" -> WeftRiveState.Error(
            message?.takeIf { it.isNotBlank() } ?: "The Rive file could not be loaded.",
        )
        else -> WeftRiveState.Initializing
    }

/** The name `WeftRiveKit` maps back to its runtime case. */
private fun WeftRiveFit.facadeName(): String =
    when (this) {
        WeftRiveFit.Contain -> "contain"
        WeftRiveFit.Cover -> "cover"
        WeftRiveFit.Fill -> "fill"
        WeftRiveFit.FitWidth -> "fitWidth"
        WeftRiveFit.FitHeight -> "fitHeight"
        WeftRiveFit.None -> "none"
        WeftRiveFit.ScaleDown -> "scaleDown"
    }

/** The name `WeftRiveKit` maps back to its runtime alignment. */
private fun WeftRiveAlignment.facadeName(): String =
    when (this) {
        WeftRiveAlignment.Center -> "center"
        WeftRiveAlignment.TopLeft -> "topLeft"
        WeftRiveAlignment.TopCenter -> "topCenter"
        WeftRiveAlignment.TopRight -> "topRight"
        WeftRiveAlignment.CenterLeft -> "centerLeft"
        WeftRiveAlignment.CenterRight -> "centerRight"
        WeftRiveAlignment.BottomLeft -> "bottomLeft"
        WeftRiveAlignment.BottomCenter -> "bottomCenter"
        WeftRiveAlignment.BottomRight -> "bottomRight"
    }
