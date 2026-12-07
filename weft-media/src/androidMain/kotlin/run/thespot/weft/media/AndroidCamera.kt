package run.thespot.weft.media

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Android camera.
 *
 * The launcher delegates to the device's camera app through `ActivityResultContracts.TakePicture`
 * and writes the full-size capture into the app's cache through the module's own `FileProvider`, so
 * the app receives a real photo rather than the thumbnail that a preview-only contract returns. The
 * module never opens a camera session of its own: no preview, no `Camera2` code, and no camera
 * permission request. An app that declares `android.permission.CAMERA` in its own manifest has to
 * grant it before the capture, because Android enforces a declared permission on the intent.
 */
@Composable
internal actual fun rememberWeftPlatformCamera(
    request: WeftCameraRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftCameraLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnResult by rememberUpdatedState(onResult)
    val launcher = remember(request, session, context) {
        AndroidCameraLauncher(
            context = context,
            request = request,
            session = session,
            scope = scope,
        ) { result -> latestOnResult(result) }
    }

    val contract = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        launcher.onCaptured(saved)
    }
    SideEffect { launcher.bind(contract) }
    return launcher
}

/** Owns one pending capture file and turns the camera app's answer into a [WeftMediaResult]. */
private class AndroidCameraLauncher(
    private val context: Context,
    private val request: WeftCameraRequest,
    private val session: WeftMediaSession,
    private val scope: CoroutineScope,
    private val onResult: (WeftMediaResult) -> Unit,
) : WeftCameraLauncher {
    private val reader = AndroidMediaReader(
        context = context,
        transform = request.transform,
        source = WeftMediaSource.Camera,
    )

    private var contract: ActivityResultLauncher<Uri>? = null
    private var pendingFile: File? = null

    override val state: StateFlow<WeftMediaState> get() = session.state

    /** Stores the contract the composition registered for this launcher's lifetime. */
    fun bind(contract: ActivityResultLauncher<Uri>) {
        this.contract = contract
    }

    override fun launch() {
        session.markLaunching()
        val contract = contract
        if (contract == null) {
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.NotConfigured,
                        message = "The camera was launched before its activity result contract " +
                            "was registered; host it in a ComponentActivity.",
                    ),
                ),
            )
            return
        }
        val file = try {
            captureFile()
        } catch (exception: IOException) {
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.PlatformFailure,
                        message = "The capture file could not be created: ${exception.message}",
                    ),
                ),
            )
            return
        }
        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}$AUTHORITY_SUFFIX", file)
        } catch (exception: IllegalArgumentException) {
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.NotConfigured,
                        message = "This app's merged manifest does not declare the weft-media " +
                            "FileProvider (${context.packageName}$AUTHORITY_SUFFIX): " +
                            exception.message,
                    ),
                ),
            )
            return
        }
        pendingFile = file
        try {
            contract.launch(uri)
        } catch (exception: Exception) {
            pendingFile = null
            file.delete()
            deliver(WeftMediaResult.Failed(exception.asWeftMediaException().toFailure()))
        }
    }

    /** Reads the captured file, or reports cancellation when the user left the camera app. */
    fun onCaptured(saved: Boolean) {
        val file = pendingFile
        pendingFile = null
        if (!saved || file == null) {
            file?.delete()
            deliver(WeftMediaResult.Cancelled)
            return
        }
        session.markProcessing(selectedCount = 1)
        scope.launch {
            val result = try {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                if (bytes.isEmpty()) {
                    throw WeftMediaException(
                        reason = WeftMediaFailureReason.CouldNotDecode,
                        message = "The camera app saved an empty file.",
                    )
                }
                val image = withContext(Dispatchers.Default) {
                    reader.fromBytes(
                        bytes = bytes,
                        mimeType = "image/jpeg",
                        displayName = file.name,
                        fallbackStem = "capture",
                        id = file.toURI().toString(),
                    )
                }
                WeftMediaResult.Success(listOf(image))
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                WeftMediaResult.Failed(exception.asWeftMediaException().toFailure())
            } finally {
                withContext(Dispatchers.IO) { file.delete() }
            }
            deliver(result)
        }
    }

    private fun captureFile(): File {
        val directory = File(context.cacheDir, CACHE_DIRECTORY).apply { mkdirs() }
        return File(directory, "capture-${UUID.randomUUID()}.jpg")
    }

    private fun deliver(result: WeftMediaResult) {
        session.finish(result)
        onResult(result)
    }
}

/** Appended to the application id; the merged manifest declares the same authority. */
private const val AUTHORITY_SUFFIX: String = ".weft.media.capture"

/** The cache directory the FileProvider exposes; `res/xml/weft_media_file_paths.xml` mirrors it. */
private const val CACHE_DIRECTORY: String = "weft-media"
