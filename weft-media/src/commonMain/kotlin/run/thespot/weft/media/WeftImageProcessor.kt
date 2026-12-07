package run.thespot.weft.media

/**
 * One image after a [WeftImageTransform] ran.
 *
 * @param bytes the encoded image.
 * @param mimeType the MIME type of [bytes].
 * @param size the pixel size of [bytes].
 * @param sourceSize the pixel size of the input, after orientation was applied.
 */
public class WeftProcessedImage(
    public val bytes: ByteArray,
    public val mimeType: String,
    public val size: WeftImageSize,
    public val sourceSize: WeftImageSize,
) {
    init {
        require(mimeType.isNotBlank()) { "mimeType must not be blank" }
        require(bytes.isNotEmpty()) { "bytes must not be empty" }
    }

    /** Whether the transform changed the image's dimensions. */
    public val wasResized: Boolean
        get() = size != sourceSize

    /** The encoded size of [bytes]. */
    public val sizeBytes: Long
        get() = bytes.size.toLong()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WeftProcessedImage) return false
        return mimeType == other.mimeType &&
            size == other.size &&
            sourceSize == other.sourceSize &&
            bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = mimeType.hashCode()
        result = 31 * result + size.hashCode()
        result = 31 * result + sourceSize.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }

    override fun toString(): String =
        "WeftProcessedImage(mimeType=$mimeType, size=$size, sourceSize=$sourceSize, " +
            "sizeBytes=$sizeBytes)"
}

/**
 * Resizes and re-encodes image bytes on this platform.
 *
 * A launcher uses one internally, and an app calls [createWeftImageProcessor] when it already holds
 * bytes, for example a downloaded image or a file the user opened from somewhere else. The call is
 * safe off the main thread and returns the encoded image the app asked for.
 *
 * An implementation reports expected failures as [WeftMediaException]: bytes that are not an image
 * are [WeftMediaFailureReason.CouldNotDecode], and a format the platform cannot encode is
 * [WeftMediaFailureReason.UnsupportedFormat].
 */
public interface WeftImageProcessor {
    /**
     * Applies [transform] to [bytes].
     *
     * @param bytes the encoded input image.
     * @param transform the size and encoding of the result.
     * @param sourceMimeType the input's MIME type when the caller knows it; the processors do not
     *   rely on it, because a decoder sniffs the bytes anyway.
     */
    public suspend fun process(
        bytes: ByteArray,
        transform: WeftImageTransform = WeftImageTransform(),
        sourceMimeType: String? = null,
    ): WeftProcessedImage
}

/** Creates the processor for this platform. */
public expect fun createWeftImageProcessor(): WeftImageProcessor

/**
 * A processor for a platform that cannot encode images.
 *
 * Desktop and Web keep the contract so a shared screen compiles and fails loudly on the call
 * instead of silently returning the input bytes as if a transform had run.
 */
internal class UnsupportedWeftImageProcessor(
    private val detail: String =
        "This platform has no image encoder in weft-media; resize on Android or iOS instead.",
) : WeftImageProcessor {
    override suspend fun process(
        bytes: ByteArray,
        transform: WeftImageTransform,
        sourceMimeType: String?,
    ): WeftProcessedImage = throw WeftMediaException(
        reason = WeftMediaFailureReason.Unsupported,
        message = detail,
    )
}
