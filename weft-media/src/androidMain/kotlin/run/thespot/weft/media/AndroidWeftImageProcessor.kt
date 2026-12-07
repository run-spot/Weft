package run.thespot.weft.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Build
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Creates the Android processor, which decodes with [BitmapFactory] and encodes with [Bitmap]. */
public actual fun createWeftImageProcessor(): WeftImageProcessor = AndroidWeftImageProcessor()

/**
 * The Android image processor.
 *
 * A photo from a modern camera is larger than a phone needs and carries its rotation in EXIF, so the
 * processor reads the bounds first, decodes with a power-of-two sample that is still at least the
 * target size, applies the EXIF orientation to the pixels, scales to the requested longest side, and
 * re-encodes through [Bitmap.compress]. Decoding into a sampled bitmap keeps a 12-megapixel original
 * from allocating a full bitmap only to throw most of it away.
 */
internal class AndroidWeftImageProcessor : WeftImageProcessor {
    override suspend fun process(
        bytes: ByteArray,
        transform: WeftImageTransform,
        sourceMimeType: String?,
    ): WeftProcessedImage = withContext(Dispatchers.Default) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw WeftMediaException(
                reason = WeftMediaFailureReason.CouldNotDecode,
                message = "The bytes are not an image this device can decode " +
                    "(${bytes.size} bytes of ${sourceMimeType ?: "unknown type"}).",
            )
        }

        val sampleSize = sampleSizeFor(
            longestSide = maxOf(bounds.outWidth, bounds.outHeight),
            maxDimension = transform.maxDimensionPx,
        )
        val decoded = BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize },
        ) ?: throw WeftMediaException(
            reason = WeftMediaFailureReason.CouldNotDecode,
            message = "The image could not be decoded into a bitmap.",
        )

        val upright = applyOrientation(decoded, orientationOf(bytes))
        val sourceSize = WeftImageSize(upright.width, upright.height)
        val target = transform.scaledSizeOf(sourceSize.width, sourceSize.height)
        val scaled = if (target.width == upright.width && target.height == upright.height) {
            upright
        } else {
            Bitmap.createScaledBitmap(upright, target.width, target.height, true)
        }

        val output = ByteArrayOutputStream()
        val compressed = scaled.compress(transform.format.toCompressFormat(), transform.quality, output)
        if (!compressed) {
            throw WeftMediaException(
                reason = WeftMediaFailureReason.PlatformFailure,
                message = "The device could not encode the image as ${transform.format.mimeType}.",
            )
        }

        WeftProcessedImage(
            bytes = output.toByteArray(),
            mimeType = transform.format.mimeType,
            size = target,
            sourceSize = sourceSize,
        )
    }

    /** A power-of-two sample that still decodes at least [maxDimension] pixels on the long side. */
    private fun sampleSizeFor(longestSide: Int, maxDimension: Int): Int {
        var sampleSize = 1
        while (longestSide / (sampleSize * 2) >= maxDimension) sampleSize *= 2
        return sampleSize
    }

    /** Reads the EXIF orientation, falling back to [ExifInterface.ORIENTATION_NORMAL]. */
    private fun orientationOf(bytes: ByteArray): Int = try {
        ByteArrayInputStream(bytes).use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }
    } catch (exception: Exception) {
        // A format without EXIF, or a stream the parser rejects, simply has no rotation.
        ExifInterface.ORIENTATION_NORMAL
    }

    /** Bakes the EXIF rotation and mirroring into the pixels. */
    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun WeftImageFormat.toCompressFormat(): Bitmap.CompressFormat = when (this) {
        WeftImageFormat.Jpeg -> Bitmap.CompressFormat.JPEG
        WeftImageFormat.Png -> Bitmap.CompressFormat.PNG
        WeftImageFormat.WebP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }
}
