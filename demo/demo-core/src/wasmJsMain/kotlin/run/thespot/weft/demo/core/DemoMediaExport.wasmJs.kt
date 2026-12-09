package run.thespot.weft.demo.core

import androidx.compose.runtime.Composable

/**
 * Browser media exporter.
 *
 * The Web build has no app directory a run could pull from: the page runs in the browser's sandbox
 * and the shell writes nothing to disk. The page shows this reason instead of a button that would do
 * nothing, and the Android or iOS app is where an exported file comes from.
 */
@Composable
public actual fun rememberDemoMediaExporter(): DemoMediaExporter = DemoMediaExporter(
    directory = null,
    unsupportedReason = "The browser build has no app files to write to; export from the Android " +
        "or iOS app.",
    write = { _, _ -> null },
)
