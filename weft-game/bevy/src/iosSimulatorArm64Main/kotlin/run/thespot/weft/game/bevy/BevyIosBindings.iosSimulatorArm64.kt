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
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_create
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_destroy
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_is_running
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_pause
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_resize
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_resume
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_send
import run.thespot.weft.game.bevy.runtime.weft_bevy_ios_version

/**
 * Device implementation of [BevyIosBindings], compiled against the `aarch64-apple-ios-sim` cinterop.
 *
 * The device target carries the same file with its own cinterop; see the `expect` declaration for
 * why the boundary is per target.
 */
internal actual object BevyIosBindings {
    actual fun create(view: UIView, width: Int, height: Int, scale: Float, configJson: String): Boolean = memScoped {
        val started = weft_bevy_ios_create(
            interpretCPointer<COpaque>(view.objcPtr()),
            width.coerceAtLeast(1).toDouble(),
            height.coerceAtLeast(1).toDouble(),
            if (scale > 0f) scale.toDouble() else 1.0,
            configJson.cstr.ptr,
            iosEventCallback,
        )
        started != 0
    }

    actual fun resize(width: Int, height: Int) {
        weft_bevy_ios_resize(width.coerceAtLeast(1).toDouble(), height.coerceAtLeast(1).toDouble())
    }

    actual fun pause() {
        weft_bevy_ios_pause()
    }

    actual fun resume() {
        weft_bevy_ios_resume()
    }

    actual fun send(target: String, method: String, payload: String) {
        memScoped {
            weft_bevy_ios_send(target.cstr.ptr, method.cstr.ptr, payload.cstr.ptr)
        }
    }

    actual fun destroy() {
        weft_bevy_ios_destroy()
    }

    actual fun isRunning(): Boolean = weft_bevy_ios_is_running() != 0

    actual fun version(): String? = weft_bevy_ios_version()?.toKString()
}

/**
 * The C callback Rust calls from its render thread.
 *
 * A `staticCFunction` captures nothing, so reports reach the surface through [BevyIosReports]. The
 * strings belong to Rust and stay valid for the call only, so they are copied to Kotlin strings
 * before the hop to the main queue.
 */
private val iosEventCallback: WeftBevyIosEventCallback = staticCFunction {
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
