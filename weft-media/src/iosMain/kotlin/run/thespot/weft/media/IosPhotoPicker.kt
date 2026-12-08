@file:OptIn(ExperimentalForeignApi::class)

package run.thespot.weft.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.darwin.NSObject

/**
 * The iOS photo picker.
 *
 * iOS presents `PHPickerViewController`, which runs out of process: the app receives only the items
 * the user selected and needs no photo-library permission and no usage description. Each
 * `PHPickerResult` loads its bytes through `NSItemProvider`, so the module never asks for the
 * library itself and never keeps an asset identifier beyond the one the picker returned.
 */
@Composable
internal actual fun rememberWeftPlatformPhotoPicker(
    request: WeftPhotoPickerRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftPhotoPickerLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    DisposableEffect(scope) {
        onDispose { scope.cancel() }
    }
    return remember(request, session, scope) {
        IosPhotoPickerLauncher(
            request = request,
            session = session,
            scope = scope,
        ) { result -> latestOnResult(result) }
    }
}

/** Owns the presented picker and its delegate for the lifetime of one request. */
private class IosPhotoPickerLauncher(
    private val request: WeftPhotoPickerRequest,
    private val session: WeftMediaSession,
    private val scope: CoroutineScope,
    private val onResult: (WeftMediaResult) -> Unit,
) : WeftPhotoPickerLauncher {
    private val processor: WeftImageProcessor = createWeftImageProcessor()

    // PHPickerViewController holds its delegate weakly, so the launcher keeps the only strong one.
    private var picker: PHPickerViewController? = null
    private var delegate: PHPickerViewControllerDelegateProtocol? = null

    override val state: StateFlow<WeftMediaState> get() = session.state

    override fun launch() {
        session.markLaunching()
        val presenter = currentWeftMediaPresenter()
        if (presenter == null) {
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.NotConfigured,
                        message = "The app has no key window with a root view controller to " +
                            "present the photo picker from.",
                    ),
                ),
            )
            return
        }

        val configuration = PHPickerConfiguration().apply {
            selectionLimit = request.maxSelection.toLong()
            filter = PHPickerFilter.imagesFilter()
        }
        val picker = PHPickerViewController(configuration = configuration)
        val delegate = IosPickerDelegate { results -> onPicked(results) }
        picker.delegate = delegate
        this.picker = picker
        this.delegate = delegate
        presenter.presentViewController(picker, animated = true, completion = null)
    }

    private fun onPicked(results: List<PHPickerResult>) {
        picker = null
        delegate = null
        if (results.isEmpty()) {
            deliver(WeftMediaResult.Cancelled)
            return
        }
        session.markProcessing(results.size)

        val collector = WeftPickerDataCollector(expected = results.size) { payloads ->
            scope.launch { finishPicked(results, payloads) }
        }
        // An item whose `NSItemProvider` never calls back (an iCloud-only photo whose download
        // stalls) would otherwise leave the session in Processing forever. The expiry is a no-op
        // when every item has already answered, so a pick that finishes normally pays nothing but
        // one delay that does nothing.
        scope.launch {
            delay(PICKER_PAYLOAD_TIMEOUT_MILLIS)
            collector.expire()
        }
        results.forEachIndexed { index, result ->
            result.itemProvider.loadDataRepresentationForTypeIdentifier(
                typeIdentifier = IMAGE_TYPE_IDENTIFIER,
            ) { data: NSData?, error: NSError? ->
                if (error != null) {
                    collector.deliver(index, null)
                } else {
                    collector.deliver(index, data?.toWeftByteArray())
                }
            }
        }
    }

    private suspend fun finishPicked(results: List<PHPickerResult>, collected: WeftPickerPayloads) {
        val result = try {
            val images = withContext(Dispatchers.Default) {
                results.mapIndexed { index, picked ->
                    val bytes = collected.payloads.getOrNull(index)
                        ?: throw WeftMediaException(
                            reason = WeftMediaFailureReason.CouldNotDecode,
                            message = missingPayloadMessage(
                                index = index,
                                timedOut = collected.timedOut,
                            ),
                        )
                    val processed = processor.process(bytes, request.transform)
                    val id = picked.assetIdentifier ?: "picked-${index + 1}"
                    WeftPickedImage(
                        id = id,
                        source = WeftMediaSource.Picker,
                        mimeType = processed.mimeType,
                        fileName = weftMediaFileName(
                            displayName = null,
                            mimeType = processed.mimeType,
                            fallbackStem = "picked-${index + 1}",
                        ),
                        width = processed.size.width,
                        height = processed.size.height,
                        bytes = processed.bytes,
                    )
                }
            }
            WeftMediaResult.Success(images)
        } catch (exception: kotlinx.coroutines.CancellationException) {
            throw exception
        } catch (exception: Exception) {
            WeftMediaResult.Failed(exception.asWeftMediaException().toFailure())
        }
        deliver(result)
    }

    private fun deliver(result: WeftMediaResult) {
        session.finish(result)
        onResult(result)
    }
}

/** Receives the picker's results and dismisses the sheet. */
private class IosPickerDelegate(
    private val onFinished: (List<PHPickerResult>) -> Unit,
) : NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(flag = true, completion = null)
        onFinished(didFinishPicking.filterIsInstance<PHPickerResult>())
    }
}

/**
 * How long the picker may take to deliver the bytes of every selected item.
 *
 * An iCloud-only photo has to download before `NSItemProvider` can answer, so the wait is longer
 * than a local pick needs, but it is bounded: an item that never answers fails the selection
 * instead of leaving the session in `Processing` for the rest of the app's life.
 */
private const val PICKER_PAYLOAD_TIMEOUT_MILLIS: Long = 30_000L

/** The failure text for an item the picker did not deliver bytes for. */
private fun missingPayloadMessage(index: Int, timedOut: Boolean): String =
    if (timedOut) {
        "The picker did not deliver image data for item ${index + 1} within " +
            "${PICKER_PAYLOAD_TIMEOUT_MILLIS / 1_000} s; an item that is still downloading from " +
            "iCloud cannot be used."
    } else {
        "The picker returned no image data for item ${index + 1}."
    }

/** The type identifier `NSItemProvider` converts a picked photo to. */
private const val IMAGE_TYPE_IDENTIFIER: String = "public.image"
