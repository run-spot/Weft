package run.thespot.weft.media

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The Android photo picker.
 *
 * The launcher wraps `ActivityResultContracts.PickVisualMedia`: one image uses the single-select
 * contract, and more than one uses `PickMultipleVisualMedia`. The system picker runs out of process,
 * so the app asks for no `READ_MEDIA_IMAGES` permission and receives only the items the user
 * selected. On a device without the photo picker the contract falls back to the document picker,
 * which needs no permission either.
 */
@Composable
internal actual fun rememberWeftPlatformPhotoPicker(
    request: WeftPhotoPickerRequest,
    session: WeftMediaSession,
    onResult: (WeftMediaResult) -> Unit,
): WeftPhotoPickerLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnResult by rememberUpdatedState(onResult)
    val launcher = remember(request, session, context) {
        AndroidPhotoPickerLauncher(
            context = context,
            request = request,
            session = session,
            scope = scope,
        ) { result -> latestOnResult(result) }
    }

    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        launcher.onPicked(if (uri == null) emptyList() else listOf(uri))
    }
    val multiple = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = request.maxSelection.coerceAtLeast(MIN_MULTI_SELECTION),
        ),
    ) { uris ->
        launcher.onPicked(uris)
    }

    SideEffect { launcher.bind(single, multiple) }
    return launcher
}

/** Owns the two registered contracts and turns their result into a [WeftMediaResult]. */
private class AndroidPhotoPickerLauncher(
    context: android.content.Context,
    private val request: WeftPhotoPickerRequest,
    private val session: WeftMediaSession,
    private val scope: CoroutineScope,
    private val onResult: (WeftMediaResult) -> Unit,
) : WeftPhotoPickerLauncher {
    private val reader = AndroidMediaReader(
        context = context,
        transform = request.transform,
        source = WeftMediaSource.Picker,
    )

    private var single: ActivityResultLauncher<PickVisualMediaRequest>? = null
    private var multiple: ActivityResultLauncher<PickVisualMediaRequest>? = null

    override val state: StateFlow<WeftMediaState> get() = session.state

    /** Stores the contracts the composition registered; both exist for the launcher's lifetime. */
    fun bind(
        single: ActivityResultLauncher<PickVisualMediaRequest>,
        multiple: ActivityResultLauncher<PickVisualMediaRequest>,
    ) {
        this.single = single
        this.multiple = multiple
    }

    override fun launch() {
        session.markLaunching()
        val contract = if (request.maxSelection == 1) single else multiple
        if (contract == null) {
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.NotConfigured,
                        message = "The photo picker was launched before its activity result " +
                            "contract was registered; host it in a ComponentActivity.",
                    ),
                ),
            )
            return
        }
        try {
            contract.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        } catch (exception: Exception) {
            deliver(WeftMediaResult.Failed(exception.asWeftMediaException().toFailure()))
        }
    }

    /** Receives the picker's URIs and starts the resize off the main thread. */
    fun onPicked(uris: List<Uri>) {
        if (uris.isEmpty()) {
            deliver(WeftMediaResult.Cancelled)
            return
        }
        session.markProcessing(uris.size)
        scope.launch {
            val result = try {
                val images = uris.mapIndexed { index, uri ->
                    reader.read(uri = uri, fallbackStem = "picked-${index + 1}")
                }
                WeftMediaResult.Success(images)
            } catch (exception: CancellationException) {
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

/** `PickMultipleVisualMedia` rejects a single item; one selection uses the single contract. */
private const val MIN_MULTI_SELECTION: Int = 2
