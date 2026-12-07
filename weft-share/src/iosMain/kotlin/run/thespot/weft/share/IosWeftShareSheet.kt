@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package run.thespot.weft.share

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityTypeCopyToPasteboard
import platform.UIKit.UIActivityTypeMail
import platform.UIKit.UIActivityTypeMessage
import platform.UIKit.UIActivityTypePrint
import platform.UIKit.UIActivityTypeSaveToCameraRoll
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController

/** The dispatcher a handler uses on iOS when the app does not supply a scope. */
internal actual fun weftDeepLinkDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Main

/**
 * The iOS share sheet.
 *
 * iOS is the one platform here that reports the real outcome: `completionWithItemsHandler` says
 * whether the user actually handed the content to a target, so this adapter answers
 * [WeftShareResult.Completed] or [WeftShareResult.Cancelled] and never guesses.
 *
 * The sheet is presented from the topmost view controller of the key window; the launcher keeps the
 * only strong reference to the controller it presents. On iPad the sheet is a popover, and UIKit
 * crashes when one is presented without a source view and rect, so both are set from the presenter's
 * own bounds.
 */
@Composable
internal actual fun rememberWeftPlatformShareSheet(
    session: WeftShareSession,
    onResult: (WeftShareResult) -> Unit,
): WeftShareLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    return remember(session) {
        IosWeftShareLauncher(session = session) { result -> latestOnResult(result) }
    }
}

/** Owns the presented controller for one request. */
private class IosWeftShareLauncher(
    private val session: WeftShareSession,
    private val onResult: (WeftShareResult) -> Unit,
) : WeftShareLauncher {
    override val capability: WeftShareCapability = WeftShareCapability.Sheet

    override val state: StateFlow<WeftShareState> get() = session.state

    // The presented controller is retained by its presenter, but the launcher keeps the reference the
    // completion handler needs to settle the request it started.
    private var controller: UIActivityViewController? = null

    override fun share(request: WeftShareRequest) {
        val token = session.begin()
        request.emptyContentFailure()?.let {
            session.finish(token, WeftShareResult.Failed(it), onResult)
            return
        }
        val presenter = currentWeftSharePresenter()
        if (presenter == null) {
            session.finish(
                token,
                WeftShareResult.Unavailable(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.NotConfigured,
                        message = "The app has no key window with a root view controller to " +
                            "present the share sheet from.",
                    ),
                ),
                onResult,
            )
            return
        }
        val items = try {
            activityItems(request)
        } catch (exception: Exception) {
            session.finish(
                token,
                WeftShareResult.Failed(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.Platform,
                        message = exception.message ?: "the share items could not be prepared",
                        cause = exception,
                    ),
                ),
                onResult,
            )
            return
        }
        if (items.isEmpty()) {
            session.finish(
                token,
                WeftShareResult.Failed(
                    WeftShareFailure(
                        reason = WeftShareFailureReason.EmptyContent,
                        message = "the request produced no activity items",
                    ),
                ),
                onResult,
            )
            return
        }
        val sheet = UIActivityViewController(activityItems = items, applicationActivities = null)
        sheet.excludedActivityTypes = excludedTypes(request.excludedTargets)
        sheet.completionWithItemsHandler = { _, completed, _, _ ->
            controller = null
            val result = if (completed) WeftShareResult.Completed else WeftShareResult.Cancelled
            session.finish(token, result, onResult)
        }
        controller = sheet
        configurePopover(sheet, presenter)
        presenter.presentViewController(sheet, animated = true, completion = null)
    }

    private fun activityItems(request: WeftShareRequest): List<Any> = when (val content = request.content) {
        is WeftShareContent.Text -> listOf(content.text)
        is WeftShareContent.Link -> listOfNotNull(
            content.text,
            NSURL.URLWithString(content.url) ?: content.url,
        )
        is WeftShareContent.File -> listOfNotNull(temporaryFileUrl(content.file, 0))
        is WeftShareContent.Files -> content.files.mapIndexedNotNull { index, file ->
            temporaryFileUrl(file, index)
        }
    }

    private fun configurePopover(sheet: UIActivityViewController, presenter: UIViewController) {
        val popover = sheet.popoverPresentationController ?: return
        val view = presenter.view ?: return
        popover.sourceView = view
        popover.sourceRect = view.bounds.useContents {
            CGRectMake(size.width / 2.0, size.height / 2.0, 0.0, 0.0)
        }
    }

    private fun temporaryFileUrl(file: WeftShareFile, index: Int): NSURL? {
        val directory = (NSTemporaryDirectory() as String) + CACHE_DIRECTORY + "/"
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = directory,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        val path = directory + safeName(file.name, index)
        val data = file.bytes.toWeftShareNSData()
        return if (data.writeToFile(path, atomically = true)) {
            NSURL.fileURLWithPath(path)
        } else {
            null
        }
    }

    private fun safeName(name: String, index: Int): String {
        val trimmed = name.substringAfterLast('/').ifBlank { "shared-$index" }
        return if (trimmed.length <= MAX_NAME_LENGTH) trimmed else trimmed.takeLast(MAX_NAME_LENGTH)
    }

    private fun excludedTypes(targets: Set<WeftShareTargetKind>): List<Any>? {
        if (targets.isEmpty()) return null
        val types = targets.mapNotNull { target ->
            when (target) {
                WeftShareTargetKind.Clipboard -> UIActivityTypeCopyToPasteboard
                WeftShareTargetKind.Print -> UIActivityTypePrint
                WeftShareTargetKind.SaveToDevice -> UIActivityTypeSaveToCameraRoll
                WeftShareTargetKind.Mail -> UIActivityTypeMail
                WeftShareTargetKind.Message -> UIActivityTypeMessage
            }
        }
        return types.takeIf { it.isNotEmpty() }
    }

    private companion object {
        const val CACHE_DIRECTORY = "weft-share"
        const val MAX_NAME_LENGTH = 96
    }
}

/**
 * The view controller a module sheet may present from.
 *
 * The key window's root controller is not enough once a screen already presented a sheet, so the
 * search unwinds the presented chain and returns the topmost controller.
 */
internal fun currentWeftSharePresenter(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return null
    while (true) {
        controller = controller.presentedViewController ?: return controller
    }
}

/** Copies [this] into the [NSData] the platform APIs accept. */
internal fun ByteArray.toWeftShareNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}
