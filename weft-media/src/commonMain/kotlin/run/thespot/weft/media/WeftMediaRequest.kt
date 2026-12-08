package run.thespot.weft.media

import kotlin.math.roundToInt

/** Where a media request takes its input from. */
public enum class WeftMediaSource {
    /** The system photo picker. */
    Picker,

    /** The system camera. */
    Camera,
}

/**
 * An image encoding this module can write.
 *
 * The module never ships a codec of its own: Android writes through `Bitmap.CompressFormat`, iOS
 * through `UIImage`, and Desktop through the JDK's ImageIO. A platform that cannot encode a format
 * reports [WeftMediaFailureReason.UnsupportedFormat] instead of silently falling back, so an app
 * always knows which bytes it received.
 */
public enum class WeftImageFormat(
    /** The MIME type of the bytes this format writes. */
    public val mimeType: String,
    /** The file extension without the dot, for a name built from the format. */
    public val fileExtension: String,
) {
    /** Lossy JPEG; honours [WeftImageTransform.quality]. */
    Jpeg(mimeType = "image/jpeg", fileExtension = "jpg"),

    /** Lossless PNG; ignores [WeftImageTransform.quality]. */
    Png(mimeType = "image/png", fileExtension = "png"),

    /** Lossy WebP; honours [WeftImageTransform.quality] on Android and Desktop. */
    WebP(mimeType = "image/webp", fileExtension = "webp"),
}

/** A pixel size. */
public data class WeftImageSize(
    /** Width in pixels. */
    public val width: Int,
    /** Height in pixels. */
    public val height: Int,
) {
    init {
        require(width > 0) { "width must be positive, was $width" }
        require(height > 0) { "height must be positive, was $height" }
    }

    /** The longer of [width] and [height]; an image this size fits a square of that side. */
    public val longestSide: Int
        get() = if (width >= height) width else height

    /** `width`x`height`, for logs and test names. */
    override fun toString(): String = "${width}x$height"
}

/**
 * How one image is resized and re-encoded before the app receives it.
 *
 * The transform only ever shrinks a copy of the image: the longest side is limited to
 * [maxDimensionPx] and the aspect ratio is kept, so an image that already fits is re-encoded at its
 * own size rather than enlarged. Orientation is applied on the way through, because a camera writes
 * its rotation into EXIF and not into the pixels; the bytes the app receives are already upright.
 *
 * @param maxDimensionPx the longest side a processed image may have. 2048 keeps a photo legible on
 *   a phone screen and in a chat bubble without shipping a 12-megapixel file.
 * @param quality the encoder setting from [MinQuality] to [MaxQuality], where 100 keeps the most
 *   detail. A lossless [format] ignores it.
 * @param format the encoding of the bytes the app receives.
 */
public data class WeftImageTransform(
    public val maxDimensionPx: Int = DefaultMaxDimensionPx,
    public val quality: Int = DefaultQuality,
    public val format: WeftImageFormat = WeftImageFormat.Jpeg,
) {
    init {
        require(maxDimensionPx > 0) {
            "maxDimensionPx must be positive, was $maxDimensionPx"
        }
        require(quality in MinQuality..MaxQuality) {
            "quality must be between $MinQuality and $MaxQuality, was $quality"
        }
    }

    /** Whether [format] carries a lossy setting that [quality] controls. */
    public val isLossy: Boolean
        get() = format != WeftImageFormat.Png

    /**
     * The size an image of [width] by [height] becomes after this transform.
     *
     * The longer side is capped at [maxDimensionPx] and the shorter side follows the same scale,
     * rounded to the nearest pixel and never below one. An image whose longer side already fits
     * keeps its own size, so a small image is never enlarged.
     *
     * @throws IllegalArgumentException when either dimension is not positive.
     */
    public fun scaledSizeOf(width: Int, height: Int): WeftImageSize {
        require(width > 0) { "width must be positive, was $width" }
        require(height > 0) { "height must be positive, was $height" }
        val longest = maxOf(width, height)
        if (longest <= maxDimensionPx) return WeftImageSize(width, height)
        val scale = maxDimensionPx.toDouble() / longest
        return WeftImageSize(
            width = (width * scale).roundToInt().coerceAtLeast(1),
            height = (height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    /** The transform's defaults and the range [quality] accepts. */
    public companion object {
        /** The default longest side, in pixels. */
        public const val DefaultMaxDimensionPx: Int = 2048

        /** The default encoder quality. */
        public const val DefaultQuality: Int = 85

        /** The lowest encoder quality this module accepts. */
        public const val MinQuality: Int = 1

        /** The highest encoder quality this module accepts. */
        public const val MaxQuality: Int = 100
    }
}

/**
 * One request to the system photo picker.
 *
 * @param maxSelection how many images the picker may return. Android picks with the system photo
 *   picker, iOS with `PHPickerViewController`; both present the same single- or multi-select sheet
 *   without asking for a library permission. Android caps the count at the system picker's own
 *   limit (`MediaStore.getPickImagesMaxLimit()`), so a larger value returns at most that many
 *   images instead of failing (`MEDIA-AND-02`).
 * @param transform how each returned image is resized and re-encoded.
 */
public data class WeftPhotoPickerRequest(
    public val maxSelection: Int = 1,
    public val transform: WeftImageTransform = WeftImageTransform(),
) {
    init {
        require(maxSelection >= 1) {
            "maxSelection must be at least 1, was $maxSelection"
        }
    }
}

/**
 * One request to the system camera.
 *
 * A capture returns one image. Android delegates to the camera app through
 * `ActivityResultContracts.TakePicture`, and iOS presents `UIImagePickerController`; the module
 * holds no camera session, preview, or permission prompt of its own.
 *
 * @param transform how the captured image is resized and re-encoded.
 */
public data class WeftCameraRequest(
    public val transform: WeftImageTransform = WeftImageTransform(),
)
