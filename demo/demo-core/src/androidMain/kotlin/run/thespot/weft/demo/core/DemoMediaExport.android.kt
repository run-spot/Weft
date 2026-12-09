package run.thespot.weft.demo.core

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.File

/**
 * Android media exporter.
 *
 * The bytes go to the app's external files directory, so a connected device session reads them with
 * `adb pull /sdcard/Android/data/run.thespot.weft.demo.android/files/media-export/` without a storage
 * permission and without a rooted device. Android may not mount an external volume for the app, so
 * the internal directory is the fallback; `adb run-as` reads that one on a debuggable build. Nothing
 * outside the app's own directories is touched.
 */
@Composable
public actual fun rememberDemoMediaExporter(): DemoMediaExporter {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val root = File(context.mediaExportParent(), "media-export")
        DemoMediaExporter(directory = root.absolutePath, unsupportedReason = null) { name, bytes ->
            root.mkdirs()
            val file = File(root, name)
            file.writeBytes(bytes)
            file.absolutePath
        }
    }
}

/** The parent the exporter puts its own directory in: external app files when present, else internal. */
private fun Context.mediaExportParent(): File =
    getExternalFilesDir(null) ?: filesDir
