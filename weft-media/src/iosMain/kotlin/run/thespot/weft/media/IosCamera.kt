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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIImagePickerController
import platform.UIKit.UIImagePickerControllerDelegateProtocol
import platform.UIKit.UIImagePickerControllerOriginalImage
import platform.UIKit.UIImagePickerControllerSourceType
import platform.UIKit.UINavigationControllerDelegateProtocol
import platform.darwin.NSObject

/**
 * The iOS camera.
 *
 * `UIImagePickerController` with the camera source presents the system capture UI and returns the
 * full-resolution photo, so the module holds no `AVCaptureSession` and no preview of its own. The
 * app declares `NSCameraUsageDescription` in its `Info.plist`; without it iOS terminates the app
 * when the camera is presented, which is why the module documents the key instead of guessing at a
 * permission prompt.
 */
@Composable
internal actual fun rememberWeftPlatformCamera(
    request: WeftCameraRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftCameraLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    val scope = remember { CoroutineScope(SupervisorJob() + Dispatchers.Main) }
    DisposableEffect(scope) {
        onDispose { scope.cancel() }
    }
    return remember(request, session, scope) {
        IosCameraLauncher(
            request = request,
            session = session,
            scope = scope,
        ) { result -> latestOnResult(result) }
    }
}

/** Owns the presented capture controller and its delegate for the lifetime of one request. */
private class IosCameraLauncher(
    private val request: WeftCameraRequest,
    private val session: WeftMediaSession,
    private val scope: CoroutineScope,
    private val onResult: (WeftMediaResult) -> Unit,
) : WeftCameraLauncher {
    private val processor: WeftImageProcessor = createWeftImageProcessor()

    // UIImagePickerController holds its delegate weakly, so the launcher keeps the only strong one.
    private var picker: UIImagePickerController? = null
    private var delegate: UIImagePickerControllerDelegateProtocol? = null

    override val state: StateFlow<WeftMediaState> get() = session.state

    override fun launch() {
        session.markLaunching()
        val sourceType = UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
        if (!UIImagePickerController.isSourceTypeAvailable(sourceType)) {
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.CameraUnavailable,
                        message = "This device reports no camera; a simulator has none.",
                    ),
                ),
            )
            return
        }
        val presenter = currentWeftMediaPresenter()
        if (presenter == null) {
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.NotConfigured,
                        message = "The app has no key window with a root view controller to " +
                            "present the camera from.",
                    ),
                ),
            )
            return
        }

        val picker = UIImagePickerController().apply {
            this.sourceType = sourceType
            allowsEditing = false
        }
        val delegate = IosCameraDelegate(
            onImage = { image ->
                this.picker = null
                this.delegate = null
                if (image == null) {
                    deliver(
                        WeftMediaResult.Failed(
                            WeftMediaFailure(
                                reason = WeftMediaFailureReason.CouldNotDecode,
                                message = "The camera returned no still image.",
                            ),
                        ),
                    )
                } else {
                    onCaptured(image)
                }
            },
            onCancel = {
                this.picker = null
                this.delegate = null
                deliver(WeftMediaResult.Cancelled)
            },
        )
        picker.delegate = delegate
        this.picker = picker
        this.delegate = delegate
        presenter.presentViewController(picker, animated = true, completion = null)
    }

    private fun onCaptured(image: UIImage) {
        session.markProcessing(selectedCount = 1)
        scope.launch {
            val result = try {
                val captured = withContext(Dispatchers.Default) {
                    val bytes = UIImageJPEGRepresentation(image, 1.0)
                        ?: throw WeftMediaException(
                            reason = WeftMediaFailureReason.CouldNotDecode,
                            message = "The captured image could not be encoded for processing.",
                        )
                    processor.process(bytes.toWeftByteArray(), request.transform)
                }
                val capturedImage = WeftPickedImage(
                    id = "capture-${captured.size.width}x${captured.size.height}-" +
                        "${captured.sizeBytes}",
                    source = WeftMediaSource.Camera,
                    mimeType = captured.mimeType,
                    fileName = weftMediaFileName(
                        displayName = null,
                        mimeType = captured.mimeType,
                        fallbackStem = "capture",
                    ),
                    width = captured.size.width,
                    height = captured.size.height,
                    bytes = captured.bytes,
                )
                WeftMediaResult.Success(listOf(capturedImage))
            } catch (exception: kotlinx.coroutines.CancellationException) {
                throw exception
            } catch (exception: Exception) {
                WeftMediaResult.Failed(exception.asWeftMediaException().toFailure())
            }
            deliver(result)
        }
    }

    private fun deliver(result: WeftMediaResult) {
        session.finish(result)
        onResult(result)
    }
}

/**
 * Receives the capture and dismisses the sheet.
 *
 * Both methods dismiss first, because a layer that stays presented would block the next request,
 * and then hand the result to the launcher.
 */
private class IosCameraDelegate(
    private val onImage: (UIImage?) -> Unit,
    private val onCancel: () -> Unit,
) : NSObject(), UIImagePickerControllerDelegateProtocol, UINavigationControllerDelegateProtocol {
    override fun imagePickerController(
        picker: UIImagePickerController,
        didFinishPickingMediaWithInfo: Map<Any?, *>,
    ) {
        picker.dismissViewControllerAnimated(flag = true, completion = null)
        onImage(didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage)
    }

    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
        picker.dismissViewControllerAnimated(flag = true, completion = null)
        onCancel()
    }
}
