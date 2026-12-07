package run.thespot.weft.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * The Web image processor.
 *
 * A browser can resize through an `Image` and a canvas, but this slice keeps the encoder on the
 * platforms that own a photo library. The processor fails loudly instead of returning the input
 * bytes as if a transform had run.
 */
internal class WebWeftImageProcessor : WeftImageProcessor {
    override suspend fun process(
        bytes: ByteArray,
        transform: WeftImageTransform,
        sourceMimeType: String?,
    ): WeftProcessedImage = throw WeftMediaException(
        reason = WeftMediaFailureReason.Unsupported,
        message = "The Web build of weft-media has no image encoder; resize in the page with a " +
            "canvas or on Android and iOS.",
    )
}

/** Creates the Web processor, which reports [WeftMediaFailureReason.Unsupported] on any call. */
public actual fun createWeftImageProcessor(): WeftImageProcessor = WebWeftImageProcessor()

/**
 * The Web photo picker.
 *
 * A browser build can resize and encode through a canvas, but this slice does not implement it: the
 * launcher reports [WeftMediaFailureReason.Unsupported] rather than silently doing nothing, so a
 * shared screen shows its own message. An app that wants a browser picker reads a
 * `<input type="file">` itself and passes the bytes to its own upload path.
 */
@Composable
internal actual fun rememberWeftPlatformPhotoPicker(
    request: WeftPhotoPickerRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftPhotoPickerLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    return remember(request, session) {
        UnsupportedWeftMediaLauncher(
            session = session,
            onResult = { result -> latestOnResult(result) },
            detail = "The Web build of weft-media has no photo picker; read a file input in the " +
                "page and pass the bytes to the app's own upload path.",
        )
    }
}

/**
 * The Web camera.
 *
 * Browsers expose a camera through `getUserMedia` behind a permission prompt the page owns, so the
 * module reports [WeftMediaFailureReason.Unsupported] instead of starting a stream it cannot show.
 */
@Composable
internal actual fun rememberWeftPlatformCamera(
    request: WeftCameraRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftCameraLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    return remember(request, session) {
        UnsupportedWeftMediaLauncher(
            session = session,
            onResult = { result -> latestOnResult(result) },
            detail = "The Web build of weft-media has no camera; a page that captures with " +
                "getUserMedia owns its own permission prompt and encoding.",
        )
    }
}
