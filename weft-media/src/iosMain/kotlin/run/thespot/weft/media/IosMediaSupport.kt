@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package run.thespot.weft.media

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSLock
import platform.Foundation.create
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.posix.memcpy

/**
 * The view controller a module sheet may present from.
 *
 * The key window's root controller is not enough once a screen already presented a sheet, so the
 * search unwinds the presented chain and returns the topmost controller. A window with no root
 * controller means the app has not finished launching, and the caller reports
 * [WeftMediaFailureReason.NotConfigured].
 */
internal fun currentWeftMediaPresenter(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return null
    while (true) {
        controller = controller.presentedViewController ?: return controller
    }
}

/** Copies [this] into an [NSData] the platform APIs accept. */
internal fun ByteArray.toWeftNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}

/** Copies [this] NSData into a Kotlin array so the module never hands platform memory to the app. */
internal fun NSData.toWeftByteArray(): ByteArray {
    val size = length.toInt()
    if (size == 0) return ByteArray(0)
    val result = ByteArray(size)
    result.usePinned { pinned ->
        memcpy(pinned.addressOf(0), bytes, length)
    }
    return result
}

/**
 * Collects one data payload per picker result.
 *
 * `NSItemProvider` answers on its own queue, so the partial results are written under a lock and the
 * callback that processes them runs once, on the thread that delivered the last payload.
 */
internal class WeftPickerDataCollector(
    private val expected: Int,
    private val onReady: (List<ByteArray?>) -> Unit,
) {
    private val lock = NSLock()
    private val data = arrayOfNulls<ByteArray>(expected)
    private var remaining = expected

    fun deliver(index: Int, bytes: ByteArray?) {
        var ready: List<ByteArray?>? = null
        lock.lock()
        try {
            if (index in data.indices && remaining > 0) {
                data[index] = bytes
                remaining -= 1
                if (remaining == 0) ready = data.toList()
            }
        } finally {
            lock.unlock()
        }
        ready?.let(onReady)
    }
}
