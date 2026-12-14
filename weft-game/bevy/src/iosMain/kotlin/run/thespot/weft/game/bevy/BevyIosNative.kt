@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.game.bevy

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.COpaque
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.cstr
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.objcPtr
import kotlinx.cinterop.staticCFunction
import kotlinx.cinterop.toKString
import platform.UIKit.UIView
import run.thespot.weft.game.bevy.runtime.WeftBevyIosEventCallback
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_abi_version
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_create
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_destroy
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_is_running
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_pause
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_resize
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_resume
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_send
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_version

/**
 * The C surface of `libweft_bevy_runtime` on iOS, declared in `runtime/include/weft_bevy_ios.h` and
 * bound by `runtime/weft_bevy_ios.def`.
 *
 * The bindings come from cinterop, so the header is the single source of truth: a changed signature
 * is a compile error here rather than a symbol mismatch at runtime, which is the one check this
 * module can make without a device. The library itself is built by
 * `./gradlew :weft-game:bevy:buildBevyRustIos` and linked by the app, never by this artifact; an app
 * that links nothing fails at its own link step, naming `weft_bevy_ios_create`.
 *
 * The reverse channel is [bevyIosEventCallback]: Rust calls it from the render thread, and
 * [BevyIosReports] hops every report to the main queue before it reaches the controller.
 */
internal object BevyIosNative {
    /** The first frame is on screen. */
    internal const val EVENT_READY: Int = 0

    /** A frame statistics tick; the report carries FPS and a frame count. */
    internal const val EVENT_FRAME: Int = 1

    /** A game message; the report carries target, method and payload. */
    internal const val EVENT_MESSAGE: Int = 2

    /** The loop failed, or the runtime rejected a command; the report carries the message. */
    internal const val EVENT_ERROR: Int = 3

    /** ABI version this Kotlin code was compiled against. */
    internal fun abiVersion(): Int = weft_bevy_ios_abi_version().toInt()

    /**
     * Hands the `MTKView` to the runtime and starts the loop on its own thread.
     *
     * [width] and [height] are physical pixels and [scale] the screen scale factor, so the Bevy
     * window and the Metal drawable agree on the surface size from the first frame.
     *
     * @return `true` when the loop started; a refusal was already reported through the callback.
     */
    internal fun create(
        view: UIView,
        width: Int,
        height: Int,
        scale: Float,
        configJson: String,
        onEvent: WeftBevyIosEventCallback,
    ): Boolean = memScoped {
        val started = weft_bevy_ios_create(
            interpretCPointer<COpaque>(view.objcPtr()),
            width.coerceAtLeast(1).toDouble(),
            height.coerceAtLeast(1).toDouble(),
            if (scale > 0f) scale.toDouble() else 1.0,
            configJson.cstr.ptr,
            onEvent,
        )
        started != 0
    }

    /** Reports the new surface size in physical pixels; the loop applies it on its next frame. */
    internal fun resize(width: Int, height: Int) {
        weft_bevy_ios_resize(width.coerceAtLeast(1).toDouble(), height.coerceAtLeast(1).toDouble())
    }

    /** Stops frame consumption while keeping the world. */
    internal fun pause() {
        weft_bevy_ios_pause()
    }

    /** Continues a paused loop. */
    internal fun resume() {
        weft_bevy_ios_resume()
    }

    /** Queues one game message; the schedule drains the queue once per frame. */
    internal fun send(target: String, method: String, payload: String) {
        memScoped {
            weft_bevy_ios_send(target.cstr.ptr, method.cstr.ptr, payload.cstr.ptr)
        }
    }

    /** Stops the loop and joins its thread; the view may be released once this returns. */
    internal fun destroy() {
        weft_bevy_ios_destroy()
    }

    /** `true` while a loop is running or paused in this process. */
    internal fun isRunning(): Boolean = weft_bevy_ios_is_running() != 0

    /** Version the linked runtime reports, or `null` before it answered. */
    internal fun version(): String? = weft_bevy_ios_version()?.toKString()
}

/**
 * The C callback Rust calls from its render thread.
 *
 * A `staticCFunction` captures nothing, so reports reach the surface through [BevyIosReports]. The
 * strings belong to Rust and stay valid for the call only, so they are copied to Kotlin strings
 * before the hop to the main queue.
 */
internal val bevyIosEventCallback: WeftBevyIosEventCallback = staticCFunction {
        kind: Int,
        framesPerSecond: Float,
        frameCount: Long,
        first: CPointer<ByteVar>?,
        second: CPointer<ByteVar>?,
        third: CPointer<ByteVar>?,
    ->
    BevyIosReports.post(
        kind = kind,
        framesPerSecond = framesPerSecond,
        frameCount = frameCount,
        first = first?.toKString(),
        second = second?.toKString(),
        third = third?.toKString(),
    )
}
