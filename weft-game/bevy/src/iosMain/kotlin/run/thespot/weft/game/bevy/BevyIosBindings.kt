package run.thespot.weft.game.bevy

import platform.UIKit.UIView

/**
 * The C surface of `libweft_bevy_runtime` on iOS.
 *
 * The declarations come from `runtime/include/weft_bevy_ios.h` through the cinterop in
 * `runtime/weft_bevy_ios.def`, which Kotlin Gradle Plugin creates per *target*. A cinterop klib is
 * not visible to the metadata compilation of a shared source set, so this boundary is an `expect`
 * object here and each iOS target supplies the C calls in its own source set
 * (`BevyIosBindings.iosArm64.kt`, `BevyIosBindings.iosSimulatorArm64.kt`). The two actuals are
 * deliberately identical: the header is the single source of truth, and a changed signature is a
 * compile error in both.
 *
 * The library itself is built by `./gradlew :weft-game:bevy:buildBevyRustIos` and linked by the app,
 * never by this artifact, so compiling and publishing this leaf needs no Rust toolchain. An app that
 * links nothing fails at its own link step, naming `weft_bevy_ios_create`.
 *
 * Reports come back through the [IosEventCallback] that the host supplies, and [BevyIosReports] hops
 * every one of them to the main queue before it reaches the controller.
 */
internal expect object BevyIosBindings {
    /**
     * Hands the `MTKView` to the runtime and starts the loop on its own thread.
     *
     * [width] and [height] are physical pixels and [scale] the screen scale factor, so the Bevy
     * window and the Metal drawable agree on the surface size from the first frame.
     *
     * @return `true` when the loop started; a refusal was already reported through the callback.
     */
    fun create(view: UIView, width: Int, height: Int, scale: Float, configJson: String): Boolean

    /** Reports the new surface size in physical pixels; the loop applies it on its next frame. */
    fun resize(width: Int, height: Int)

    /** Stops frame consumption while keeping the world. */
    fun pause()

    /** Continues a paused loop. */
    fun resume()

    /** Queues one game message; the schedule drains the queue once per frame. */
    fun send(target: String, method: String, payload: String)

    /** Stops the loop and joins its thread; the view may be released once this returns. */
    fun destroy()

    /** `true` while a loop is running or paused in this process. */
    fun isRunning(): Boolean

    /** Version the linked runtime reports. */
    fun version(): String?
}

/** Report kinds the C callback carries; `runtime/include/weft_bevy_ios.h` lists the same numbers. */
internal object BevyIosEvents {
    /** The first frame is on screen. */
    internal const val READY: Int = 0

    /** A frame statistics tick; the report carries FPS and a frame count. */
    internal const val FRAME: Int = 1

    /** A game message; the report carries target, method and payload. */
    internal const val MESSAGE: Int = 2

    /** The loop failed, or the runtime rejected a command; the report carries the message. */
    internal const val ERROR: Int = 3
}
