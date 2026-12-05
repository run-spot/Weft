package run.thespot.weft.game.bevy

import run.thespot.weft.core.game.WeftGameBridge
import run.thespot.weft.core.game.WeftGameMessage

/**
 * Bridge between a [run.thespot.weft.core.game.WeftGameController] and the native Bevy loop.
 *
 * Every method is called on the main thread by the controller. Sending is a queue push the loop
 * drains once per frame, pausing flips a flag the loop waits on, and [dispose] stops the loop and
 * releases the `ANativeWindow`. The methods are safe after the surface already stopped: the native
 * side treats a missing session as "nothing to do".
 */
internal class BevyGameBridge : WeftGameBridge {
    override fun send(message: WeftGameMessage) {
        BevyNative.nativeSend(message.target, message.method, message.payload)
    }

    override fun pause() {
        BevyNative.nativePause()
    }

    override fun resume() {
        BevyNative.nativeResume()
    }

    override fun dispose() {
        BevyNative.nativeDestroy()
    }
}
