package run.thespot.weft.rive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The calls one platform surface forwards from [WeftRiveController] to its runtime.
 *
 * A surface implements this interface over whichever library the target ships - `rive-android` on
 * Android, `RiveRuntime` through the checked-in `WeftRiveKit` façade on iOS, `@rive-app/canvas` in
 * the browser - and the controller never names a vendor type. A target with no runtime never creates
 * a binding, which is why the interface has no "unsupported" member.
 */
internal interface WeftRiveBinding {
    /** Starts or resumes the state machine. */
    fun play()

    /** Pauses the state machine, keeping its current state. */
    fun pause()

    /** Restarts the state machine from its authored entry state. */
    fun reset()

    /** Writes a boolean data-binding property. */
    fun setBoolean(path: String, value: Boolean)

    /** Writes a number data-binding property. */
    fun setNumber(path: String, value: Float)

    /** Writes a string data-binding property. */
    fun setString(path: String, value: String)

    /** Writes an enum data-binding property. */
    fun setEnum(path: String, value: String)

    /** Fires a trigger data-binding property. */
    fun fireTrigger(path: String)

    /**
     * Reports [path]'s values to [WeftRiveController.publishNumber] until the surface is released.
     *
     * The call is idempotent: the controller re-arms every path a screen asked about when a binding
     * attaches, and a richer surface may have observed one already.
     */
    fun observeNumber(path: String)
}

/**
 * Presentation the caller chose for one [WeftRive].
 *
 * It travels to the surface instead of living on the controller because it describes the box the
 * artboard is drawn in, and two boxes can show the same controller.
 *
 * @param overlayDrawsOverCompose true when the caller draws its own Compose content above the
 *   artboard. Only iOS acts on it: a UIKit surface placed as an overlay sits above the Compose
 *   canvas and stops refracting the screen behind it, so the default keeps the surface behind
 *   Compose and lets a HUD draw on top of it.
 */
internal data class WeftRiveConfig(
    val fit: WeftRiveFit,
    val alignment: WeftRiveAlignment,
    val touch: WeftRiveTouch,
    val overlayDrawsOverCompose: Boolean,
)

/**
 * State a controller starts in on this target.
 *
 * Android, iOS, and the browser begin at [WeftRiveState.Initializing] because the runtime is created
 * when the surface appears. Desktop starts at [WeftRiveState.Unsupported], so a shared screen
 * explains the missing runtime instead of showing an empty box.
 */
internal expect fun weftRivePlatformInitialState(): WeftRiveState

/**
 * Platform surface that hosts the Rive runtime for [controller].
 *
 * The surface reads its document and its artboard and state-machine names from the controller, and
 * the presentation from [config]. It attaches a [WeftRiveBinding] when the file is live and detaches
 * it when the surface leaves the composition.
 */
@Composable
internal expect fun WeftRivePlatformSurface(
    controller: WeftRiveController,
    config: WeftRiveConfig,
    modifier: Modifier,
)

/**
 * Reason a target without a Rive runtime reports, naming the platform and what the leaf would need.
 *
 * The text is operator-facing: it says which surface could not start and why, without a stack trace
 * or a device-specific detail a shared screen cannot act on.
 */
internal fun weftRiveUnsupportedReason(platform: String, runtime: String): String =
    "Rive runs on Android, iOS, and the browser in weft-rive: the Android surface renders " +
        "app.rive:rive-android, the iOS surface renders RiveRuntime through the checked-in " +
        "WeftRiveKit façade, and the browser surface drives @rive-app/canvas. $platform has no " +
        "$runtime in this leaf, so the surface reports Unsupported instead of drawing an empty box."
