@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package run.thespot.weft.demo.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile

/**
 * iOS media exporter.
 *
 * The bytes go to the app's `Documents/media-export` directory. That container is readable from the
 * host with `xcrun simctl get_app_container <udid> run.thespot.weft.demo.ios data` on a simulator,
 * and through Xcode's device container download on a device. `NSData.create` copies the Kotlin
 * `ByteArray` into an `NSData` so the write is the same call CoreFoundation uses for any file.
 */
@Composable
public actual fun rememberDemoMediaExporter(): DemoMediaExporter = remember {
    val documents = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true)
        .firstOrNull() as? String
    val root = documents?.let { directory -> "$directory/media-export" }
    DemoMediaExporter(directory = root, unsupportedReason = null) { name, bytes ->
        if (root == null) {
            return@DemoMediaExporter null
        }
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = root,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        val data = bytes.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        }
        val path = "$root/$name"
        if (data.writeToFile(path, atomically = true)) path else null
    }
}
