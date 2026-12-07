package run.thespot.weft.media

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Turns a platform item into a [WeftPickedImage] through the request's transform.
 *
 * Android hands the picker's result back as a content URI that the app may read while the grant is
 * alive, so the bytes are read once here and never held open.
 */
internal class AndroidMediaReader(
    private val context: Context,
    private val transform: WeftImageTransform,
    private val source: WeftMediaSource,
) {
    private val processor: WeftImageProcessor = createWeftImageProcessor()

    /** Reads [uri], resizes it, and names it after its display name. */
    suspend fun read(uri: Uri, fallbackStem: String): WeftPickedImage {
        val resolver = context.contentResolver
        val displayName = displayNameOf(resolver, uri)
        val mimeType = resolver.getType(uri)
        val bytes = withContext(Dispatchers.IO) {
            resolver.openInputStream(uri)?.use { stream -> stream.readBytes() }
        } ?: throw WeftMediaException(
            reason = WeftMediaFailureReason.CouldNotDecode,
            message = "The picked item cannot be opened for reading: $uri",
        )
        return fromBytes(
            bytes = bytes,
            mimeType = mimeType,
            displayName = displayName,
            fallbackStem = fallbackStem,
            id = uri.toString(),
        )
    }

    /** Resizes [bytes] and describes them for the app. */
    suspend fun fromBytes(
        bytes: ByteArray,
        mimeType: String?,
        displayName: String?,
        fallbackStem: String,
        id: String,
    ): WeftPickedImage {
        if (bytes.isEmpty()) {
            throw WeftMediaException(
                reason = WeftMediaFailureReason.CouldNotDecode,
                message = "The picked item is empty.",
            )
        }
        val processed = processor.process(bytes, transform, mimeType)
        return WeftPickedImage(
            id = id,
            source = source,
            mimeType = processed.mimeType,
            fileName = weftMediaFileName(displayName, processed.mimeType, fallbackStem),
            width = processed.size.width,
            height = processed.size.height,
            bytes = processed.bytes,
        )
    }

    private fun displayNameOf(resolver: ContentResolver, uri: Uri): String? = try {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    } catch (exception: Exception) {
        // A provider that does not answer the columns query still has readable bytes.
        null
    }
}
