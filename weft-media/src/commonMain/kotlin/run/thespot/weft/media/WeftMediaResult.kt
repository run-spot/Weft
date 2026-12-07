package run.thespot.weft.media

/**
 * One image the module produced for a pick or a capture.
 *
 * The bytes are already resized and re-encoded by the request's [WeftImageTransform], so an app
 * can upload or display them directly. The class compares by content, because two picks of the
 * same photo are the same media even when they are different instances.
 *
 * @param id the platform identifier: the content URI on Android, the picker's asset identifier on
 *   iOS, or a generated name when the platform returned none.
 * @param source whether the image came from the picker or the camera.
 * @param mimeType the MIME type of [bytes], matching the transform's format.
 * @param fileName a display name with the extension of [mimeType], when the platform supplied one;
 *   otherwise `null` and the app names the upload.
 * @param width the width of [bytes] in pixels.
 * @param height the height of [bytes] in pixels.
 * @param bytes the encoded image.
 */
public class WeftPickedImage(
    public val id: String,
    public val source: WeftMediaSource,
    public val mimeType: String,
    public val fileName: String?,
    public val width: Int,
    public val height: Int,
    public val bytes: ByteArray,
) {
    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(mimeType.isNotBlank()) { "mimeType must not be blank" }
        require(fileName == null || fileName.isNotBlank()) {
            "fileName must not be blank when present"
        }
        require(width > 0) { "width must be positive, was $width" }
        require(height > 0) { "height must be positive, was $height" }
        require(bytes.isNotEmpty()) { "bytes must not be empty" }
    }

    /** The encoded size of [bytes]. */
    public val sizeBytes: Long
        get() = bytes.size.toLong()

    /** The pixel size of [bytes]. */
    public val size: WeftImageSize
        get() = WeftImageSize(width, height)

    /** Compares the identity, the description, and the bytes. */
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WeftPickedImage) return false
        return id == other.id &&
            source == other.source &&
            mimeType == other.mimeType &&
            fileName == other.fileName &&
            width == other.width &&
            height == other.height &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + source.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + (fileName?.hashCode() ?: 0)
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + bytes.contentHashCode()
        return result
    }

    override fun toString(): String =
        "WeftPickedImage(id=$id, source=$source, mimeType=$mimeType, fileName=$fileName, " +
            "size=${width}x$height, sizeBytes=$sizeBytes)"
}

/**
 * The outcome of one pick or capture.
 *
 * A user who dismisses the sheet is [Cancelled], not [Failed]: that is a decision, not an error.
 * A pick that partially failed is [Failed] and carries no images, because a screen that uploaded
 * half a selection would silently drop the rest.
 */
public sealed interface WeftMediaResult {
    /** One or more images, in the order the picker returned them. */
    public data class Success(public val images: List<WeftPickedImage>) : WeftMediaResult {
        init {
            require(images.isNotEmpty()) { "a successful result needs at least one image" }
        }
    }

    /** The user dismissed the picker or the camera without choosing an image. */
    public data object Cancelled : WeftMediaResult

    /** The request could not produce an image. */
    public data class Failed(public val failure: WeftMediaFailure) : WeftMediaResult
}

/**
 * Builds the name the app receives for one image.
 *
 * The platform name usually carries the extension of the original file, which no longer describes
 * the bytes after a transform, so the extension is replaced by the one of [mimeType]. A platform
 * that returned no name falls back to [fallbackStem].
 */
internal fun weftMediaFileName(
    displayName: String?,
    mimeType: String,
    fallbackStem: String,
): String {
    val candidate = displayName?.trim().orEmpty()
    val stem = candidate
        .substringBeforeLast(delimiter = ".", missingDelimiterValue = candidate)
        .trim()
        .ifBlank { fallbackStem }
    return "$stem.${weftMediaExtensionFor(mimeType)}"
}

/** The file extension this module pairs with [mimeType]. */
internal fun weftMediaExtensionFor(mimeType: String): String = when (mimeType.lowercase()) {
    WeftImageFormat.Png.mimeType -> WeftImageFormat.Png.fileExtension
    WeftImageFormat.WebP.mimeType -> WeftImageFormat.WebP.fileExtension
    else -> WeftImageFormat.Jpeg.fileExtension
}
