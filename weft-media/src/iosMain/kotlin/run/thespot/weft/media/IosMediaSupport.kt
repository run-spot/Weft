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
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.posix.memcpy

/**
 * The view controller a module sheet may present from.
 *
 * The window is found through the app's connected scenes, not through the
 * `UIApplication.keyWindow` property Apple deprecated in iOS 13: a scene-based app (every modern
 * UIKit app, including Compose's `UIViewController` host) can leave that property `nil`, and the
 * module then reported [WeftMediaFailureReason.NotConfigured] although it had a window to present
 * from. The key window is preferred and the first window of a scene is the fallback for the moment
 * a presentation is already taking the key away. An app that has not adopted scenes at all (a plain
 * `AppDelegate` that owns a `UIWindow`, which a Kotlin app template still produces) has no scene
 * window to find, so the deprecated app-level key window answers last; a scene host never reaches
 * that branch.
 *
 * The key window's root controller is not enough once a screen already presented a sheet, so the
 * search unwinds the presented chain and returns the topmost controller. An app with no window yet
 * has not finished launching, and the caller reports [WeftMediaFailureReason.NotConfigured].
 */
internal fun currentWeftMediaPresenter(): UIViewController? {
    var controller = weftMediaKeyWindow()?.rootViewController ?: return null
    while (true) {
        controller = controller.presentedViewController ?: return controller
    }
}

/**
 * The window a module sheet presents from, found through the app's scenes and, for a host that has
 * none, through the app-level key window the scene API replaced.
 */
private fun weftMediaKeyWindow(): UIWindow? {
    val windows = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .flatMap { scene -> scene.windows.filterIsInstance<UIWindow>() }
    return windows.firstOrNull { window -> window.isKeyWindow() }
        ?: windows.firstOrNull()
        ?: @Suppress("DEPRECATION") UIApplication.sharedApplication.keyWindow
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
 * Collects one data payload per picker result under the lock `NSItemProvider` needs.
 *
 * `NSItemProvider` answers on its own queue, so [WeftPickerPayloadCollector] is only ever touched
 * with [lock] held, and the callback that processes the payloads runs after the lock is released so
 * it can start work of its own. [expire] ends the collection when an item never answers.
 */
internal class WeftPickerDataCollector(
    expected: Int,
    private val onReady: (WeftPickerPayloads) -> Unit,
) {
    private val lock = NSLock()
    private val collector = WeftPickerPayloadCollector(expected)

    fun deliver(index: Int, bytes: ByteArray?) {
        val ready = lock.withLock { collector.deliver(index, bytes) }
        ready?.let(onReady)
    }

    fun expire() {
        val ready = lock.withLock { collector.expire() }
        ready?.let(onReady)
    }
}

/** Runs [block] with this lock held, releasing it even when [block] throws. */
private inline fun <T> NSLock.withLock(block: () -> T): T {
    lock()
    try {
        return block()
    } finally {
        unlock()
    }
}
