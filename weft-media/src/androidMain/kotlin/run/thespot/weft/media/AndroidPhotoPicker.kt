package run.thespot.weft.media

import android.net.Uri
import android.os.Build
import android.provider.MediaStore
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
    // The contract checks its count against the system limit when it builds the picker intent and
    // throws an `IllegalArgumentException` above it, so the request is capped before that point.
    val maxItems = remember(request) {
        weftPickImagesMaxItems(request.maxSelection, systemPickImagesMaxItems())
    }
    val launcher = remember(request, session, context, maxItems) {
        AndroidPhotoPickerLauncher(
            context = context,
            request = request,
            session = session,
            maxItems = maxItems,
            scope = scope,
        ) { result -> latestOnResult(result) }
    }

    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        launcher.onPicked(if (uri == null) emptyList() else listOf(uri))
    }
    val multiple = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(
            maxItems = maxItems.coerceAtLeast(MIN_MULTI_SELECTION),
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
    private val maxItems: Int,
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
        val contract = if (maxItems == 1) single else multiple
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
        } catch (exception: IllegalArgumentException) {
            // `PickMultipleVisualMedia` refuses a count above `MediaStore.getPickImagesMaxLimit()`
            // when it builds the picker intent. The request is capped above, so this only reaches
            // here on a device whose limit the module could not read; report a normalized failure
            // instead of the contract's message about that framework call.
            deliver(
                WeftMediaResult.Failed(
                    WeftMediaFailure(
                        reason = WeftMediaFailureReason.PlatformFailure,
                        message = "The system photo picker rejected a selection of up to " +
                            "$maxItems images; lower maxSelection in WeftPhotoPickerRequest.",
                    ),
                ),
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

/**
 * The selection count the multi-select contract can accept on this device.
 *
 * `PickMultipleVisualMedia` checks its count against `MediaStore.getPickImagesMaxLimit()` when it
 * builds the picker intent and throws an `IllegalArgumentException` above it, whose text names a
 * framework call instead of telling the app what it can do (`MEDIA-AND-02`). The request is capped
 * before the contract sees it, so an app that asks for more images than the device picker allows
 * gets the device's maximum instead of a failure. A cap of one (a device limit the module could not
 * read past one) selects the single-image contract.
 *
 * @param requested the request's `maxSelection`, at least one.
 * @param systemLimit `MediaStore.getPickImagesMaxLimit()`, or `null` on a platform that does not
 *   publish it; a `null` keeps [requested] as it is.
 */
internal fun weftPickImagesMaxItems(requested: Int, systemLimit: Int?): Int {
    require(requested >= 1) { "requested must be at least 1, was $requested" }
    if (requested == 1) return 1
    return requested.coerceAtMost(systemLimit ?: Int.MAX_VALUE)
}

/**
 * The device's photo-picker selection limit, or `null` where the platform does not publish it.
 *
 * `MediaStore.getPickImagesMaxLimit()` arrived with the system photo picker in API 33; the picker
 * itself is also backported through SDK extensions, but a device the module cannot read a limit
 * from keeps the request's own count and [weftPickImagesMaxItems] leaves it alone.
 */
internal fun systemPickImagesMaxItems(): Int? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        MediaStore.getPickImagesMaxLimit()
    } else {
        null
    }
