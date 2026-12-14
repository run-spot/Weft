package run.thespot.weft.game.bevy

import run.thespot.weft.core.game.WeftGameBridge
import run.thespot.weft.core.game.WeftGameMessage

/**
 * Bridge between a [run.thespot.weft.core.game.WeftGameController] and the native Bevy loop on iOS.
 *
 * Every method is called on the main thread by the controller. Sending is a queue push the loop
 * drains once per frame, pausing flips a flag the loop waits on, and [dispose] stops the thread and
 * joins it, which is what makes it safe for UIKit to release the Metal layer afterwards. The methods
 * are safe after the loop already stopped: the native side treats a missing session as nothing to do.
 */
internal class IosBevyGameBridge : WeftGameBridge {
    private var disposed: Boolean = false

    override fun send(message: WeftGameMessage) {
        if (disposed) return
        BevyIosBindings.send(target = message.target, method = message.method, payload = message.payload)
    }

    override fun pause() {
        if (disposed) return
        BevyIosBindings.pause()
    }

    override fun resume() {
        if (disposed) return
        BevyIosBindings.resume()
    }

    override fun dispose() {
        if (disposed) return
        disposed = true
        BevyIosBindings.destroy()
    }
}
