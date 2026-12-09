package run.thespot.weft.demo.core

import androidx.compose.runtime.Composable
import run.thespot.weft.media.WeftMediaSource
import run.thespot.weft.media.WeftPickedImage

/**
 * Where the media tour writes the encoded bytes it received, so a device session can read them back.
 *
 * `weft-media` hands the app the bytes it produced and nothing else - no file, no path - which is
 * right for an app that uploads them and useless to a run that has to compare pixels, EXIF and
 * encoded size against the request. This exporter is the demo's own answer: one file per image under
 * [directory], which `adb pull` or `simctl get_app_container` can then read and `exiftool` or
 * `file` can inspect. It is app code, not part of the library; the page states where the files went.
 *
 * @param directory the directory the exporter writes into, or null when this platform has no app
 *   files (the browser build).
 * @param unsupportedReason why this platform cannot export, shown in place of the button; null when
 *   it can.
 * @param write writes one file and returns its path, or null when the write failed.
 */
public class DemoMediaExporter internal constructor(
    public val directory: String?,
    public val unsupportedReason: String?,
    private val write: (fileName: String, bytes: ByteArray) -> String?,
) {
    /** Whether [export] can write a file on this platform. */
    public val isAvailable: Boolean
        get() = directory != null

    /**
     * Writes [image] as [fileName] under [directory].
     *
     * @return the path of the file written, or null when the platform has no app files or the write
     *   failed.
     */
    public fun export(fileName: String, image: WeftPickedImage): String? =
        if (directory == null) null else write(fileName, image.bytes)
}

/**
 * Remembers the platform's media exporter.
 *
 * Android writes into the app's external files directory (`Android/data/<package>/files`), which
 * `adb pull` reads without a permission on a debuggable build; iOS writes into the app's `Documents`
 * directory, whose container path `simctl get_app_container` names; the browser build has no app
 * files and reports that instead of pretending to export.
 */
@Composable
public expect fun rememberDemoMediaExporter(): DemoMediaExporter

/**
 * The file name one exported image takes: its position in the result, its origin, and the extension
 * of the MIME type the library encoded it with.
 *
 * A run compares the same position across two requests (quality 1 against 100, WebP against JPEG),
 * so the position is part of the name and a second export of the same list overwrites the first.
 */
public fun WeftPickedImage.exportFileName(position: Int): String {
    val extension = when (mimeType.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "bin"
    }
    val origin = if (source == WeftMediaSource.Camera) "camera" else "picker"
    return "weft-media-$position-$origin.$extension"
}
