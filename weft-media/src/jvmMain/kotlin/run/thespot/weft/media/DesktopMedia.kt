package run.thespot.weft.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * The Desktop photo picker.
 *
 * A Desktop window has no system picker that returns a grant the module could read, so the launcher
 * reports [WeftMediaFailureReason.Unsupported] instead of pretending to open one. An app that wants
 * a file dialog on Desktop opens its own, reads the file, and passes the bytes to
 * [createWeftImageProcessor]; the resize and encode path is fully implemented here.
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
            detail = "Desktop has no system photo picker in weft-media; open the app's own file " +
                "dialog and pass the bytes to createWeftImageProcessor().",
        )
    }
}

/**
 * The Desktop camera.
 *
 * Capturing needs a mobile camera app, so the launcher reports
 * [WeftMediaFailureReason.Unsupported]. A Desktop app that has its own capture source passes the
 * bytes to the processor instead.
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
            detail = "Desktop has no system camera in weft-media; capture or open an image in the " +
                "app and pass the bytes to createWeftImageProcessor().",
        )
    }
}
