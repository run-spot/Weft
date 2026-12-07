package run.thespot.weft.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.flow.StateFlow

/**
 * Drives one media request.
 *
 * A launcher is created by [rememberWeftPhotoPicker] or [rememberWeftCamera] and lives with the
 * composition that made it. [launch] presents the platform sheet; the outcome arrives through the
 * `onResult` callback and through [state], and [WeftMediaResult.Cancelled] means the user changed
 * their mind.
 */
public interface WeftMediaLauncher {
    /** The request's current state. */
    public val state: StateFlow<WeftMediaState>

    /** Presents the platform sheet. */
    public fun launch()
}

/** Drives one system photo picker request. */
public interface WeftPhotoPickerLauncher : WeftMediaLauncher

/** Drives one system camera request. */
public interface WeftCameraLauncher : WeftMediaLauncher

/**
 * Remembers a photo picker launcher for [request].
 *
 * ```kotlin
 * val picker = rememberWeftPhotoPicker(
 *     WeftPhotoPickerRequest(maxSelection = 3),
 * ) { result ->
 *     if (result is WeftMediaResult.Success) upload(result.images)
 * }
 * Button(onClick = picker::launch) { Text("Add photos") }
 * ```
 *
 * Android presents the system photo picker, so the app asks for no library permission and receives
 * only the images the user chose. iOS presents `PHPickerViewController` for the same reason.
 *
 * @param request how many images to accept and how to resize them.
 * @param onResult receives every outcome exactly once.
 */
@Composable
public fun rememberWeftPhotoPicker(
    request: WeftPhotoPickerRequest = WeftPhotoPickerRequest(),
    onResult: (WeftMediaResult) -> Unit = {},
): WeftPhotoPickerLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    val session = remember(request) {
        WeftMediaSession(source = WeftMediaSource.Picker, transform = request.transform)
    }
    return rememberWeftPlatformPhotoPicker(request, session) { result ->
        latestOnResult(result)
    }
}

/**
 * Remembers a camera launcher for [request].
 *
 * ```kotlin
 * val camera = rememberWeftCamera { result ->
 *     if (result is WeftMediaResult.Success) upload(result.images.single())
 * }
 * Button(onClick = camera::launch) { Text("Take a photo") }
 * ```
 *
 * Android delegates to the camera app, so the module holds no preview and asks for no camera
 * permission of its own; an app that declares `android.permission.CAMERA` in its own manifest is
 * responsible for granting it before the capture. iOS presents `UIImagePickerController` and needs
 * `NSCameraUsageDescription` in the app's `Info.plist`.
 *
 * @param request how to resize the captured image.
 * @param onResult receives every outcome exactly once.
 */
@Composable
public fun rememberWeftCamera(
    request: WeftCameraRequest = WeftCameraRequest(),
    onResult: (WeftMediaResult) -> Unit = {},
): WeftCameraLauncher {
    val latestOnResult by rememberUpdatedState(onResult)
    val session = remember(request) {
        WeftMediaSession(source = WeftMediaSource.Camera, transform = request.transform)
    }
    return rememberWeftPlatformCamera(request, session) { result ->
        latestOnResult(result)
    }
}

/** The platform photo picker surface every target implements. */
@Composable
internal expect fun rememberWeftPlatformPhotoPicker(
    request: WeftPhotoPickerRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftPhotoPickerLauncher

/** The platform camera surface every target implements. */
@Composable
internal expect fun rememberWeftPlatformCamera(
    request: WeftCameraRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftCameraLauncher

/**
 * A launcher for a platform with no system picker or camera.
 *
 * Desktop and Web keep the contract so a shared screen needs no platform branch; [launch] reports
 * [WeftMediaFailureReason.Unsupported] and the callback receives it, instead of doing nothing.
 */
internal class UnsupportedWeftMediaLauncher(
    private val session: WeftMediaSession,
    private val onResult: (WeftMediaResult) -> Unit,
    private val detail: String,
) : WeftPhotoPickerLauncher, WeftCameraLauncher {
    override val state: StateFlow<WeftMediaState> get() = session.state

    override fun launch() {
        session.markLaunching()
        val result = WeftMediaResult.Failed(
            WeftMediaFailure(reason = WeftMediaFailureReason.Unsupported, message = detail),
        )
        session.finish(result)
        onResult(result)
    }
}
