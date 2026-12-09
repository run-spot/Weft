package run.thespot.weft.demo.feature.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftDivider
import run.thespot.weft.core.designsystem.WeftSkeleton
import run.thespot.weft.core.designsystem.WeftStateView
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoChipRow
import run.thespot.weft.demo.core.DemoDestructiveDialog
import run.thespot.weft.demo.core.DemoMediaStore
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoStatusRow
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.demo.core.exportFileName
import run.thespot.weft.demo.core.formatBytes
import run.thespot.weft.demo.core.formatPixels
import run.thespot.weft.demo.core.rememberDemoMediaExporter
import run.thespot.weft.media.WeftCameraRequest
import run.thespot.weft.media.WeftImageFormat
import run.thespot.weft.media.WeftImageTransform
import run.thespot.weft.media.WeftMediaResult
import run.thespot.weft.media.WeftMediaSource
import run.thespot.weft.media.WeftMediaState
import run.thespot.weft.media.WeftPhotoPickerRequest
import run.thespot.weft.media.WeftPickedImage
import run.thespot.weft.media.rememberWeftCamera
import run.thespot.weft.media.rememberWeftPhotoPicker

/** The selection counts the request card offers; 100 is the system picker's own ceiling test. */
private val demoSelectionCounts = listOf(1, 3, 100)

/**
 * The longest sides the request card offers, in pixels.
 *
 * 512 and 2048 bracket the usual phone screen and chat bubble; 1024 sits between them; 4032 leaves a
 * 12 MP camera original untouched, so the "the transform only shrinks" rule is visible on the
 * expected-size row instead of being inferred from it.
 */
private val demoDimensionOptions = listOf(512, 1024, 2048, 4032)

/**
 * The encoder qualities the request card offers.
 *
 * 1 and 100 are the ends of the range `WeftImageTransform` accepts, so a run can compare the
 * smallest and the largest file the same photo produces instead of two middle settings.
 */
private val demoQualityOptions = listOf(1, 60, 85, 100)

/** The formats the request card offers; a platform that cannot write one reports it. */
private val demoFormats = listOf(WeftImageFormat.Jpeg, WeftImageFormat.Png, WeftImageFormat.WebP)

/** A camera-sized original the "expected size" row scales, so the math is visible before a pick. */
private const val DemoSourceWidth = 4032
private const val DemoSourceHeight = 3024

/** How many result and event entries the page keeps. */
private const val EventLogLimit = 8

/**
 * The media tour.
 *
 * The page drives the two launchers `weft-media` exposes - the system photo picker and the system
 * camera - with a request the user configures here, and reports what the library actually returned.
 * Neither launcher needs a permission of this app: the picker runs out of process and the camera
 * delegates to the camera app, which is why the demo's manifest declares no `CAMERA` permission.
 *
 * A launcher is remembered against its request, so changing a setting starts a new request and the
 * state below returns to `Idle`. That is the library's behaviour, not a reset the page performs.
 */
@Composable
internal fun MediaDemoScreen(
    store: DemoMediaStore,
    onBack: () -> Unit,
) {
    var maxSelection by remember { mutableStateOf(demoSelectionCounts.first()) }
    var maxDimension by remember { mutableStateOf(demoDimensionOptions[1]) }
    var quality by remember { mutableStateOf(demoQualityOptions[1]) }
    var format by remember { mutableStateOf(WeftImageFormat.Jpeg) }

    val transform = remember(maxDimension, quality, format) {
        WeftImageTransform(maxDimensionPx = maxDimension, quality = quality, format = format)
    }
    val pickerRequest = remember(maxSelection, transform) {
        WeftPhotoPickerRequest(maxSelection = maxSelection, transform = transform)
    }
    val cameraRequest = remember(transform) {
        WeftCameraRequest(transform = transform)
    }

    val events = remember { mutableStateListOf<String>() }
    val record: (String) -> Unit = { line ->
        events.add(0, line)
        while (events.size > EventLogLimit) events.removeAt(events.lastIndex)
    }

    // The library hands this app bytes and no file, so a run that has to look at the file itself
    // writes one here. The directory the platform chose is stated on the app-state card.
    val exporter = rememberDemoMediaExporter()
    var lastExport by remember { mutableStateOf<String?>(null) }

    var lastImages by remember { mutableStateOf<List<WeftPickedImage>>(emptyList()) }

    val picker = rememberWeftPhotoPicker(pickerRequest) { result ->
        record("picker · ${result.describe()}")
        if (result is WeftMediaResult.Success) {
            lastImages = result.images
            record("kept · ${store.keep(result.images)} of ${DemoMediaStore.MaxImages} in the app state")
        }
    }
    val camera = rememberWeftCamera(cameraRequest) { result ->
        record("camera · ${result.describe()}")
        if (result is WeftMediaResult.Success) {
            lastImages = result.images
            record("kept · ${store.keep(result.images)} of ${DemoMediaStore.MaxImages} in the app state")
        }
    }

    var confirmingClear by remember { mutableStateOf(false) }

    val pickerState by picker.state.collectAsState()
    val cameraState by camera.state.collectAsState()
    val expected = transform.scaledSizeOf(DemoSourceWidth, DemoSourceHeight)

    DemoPage(
        title = "Media",
        subtitle = "weft-media: the system photo picker and camera, resized and re-encoded by the request below.",
        onBack = onBack,
        // The two launchers are the page's work, so they sit in the fixed action bar instead of
        // below the four option rows: the action has to be visible before the panel is scrolled.
        bottomBar = {
            WeftSurface(color = LocalWeftTheme.current.colors.surface) {
                Column {
                    WeftDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WeftButton(
                            text = "Pick photos",
                            onClick = picker::launch,
                            modifier = Modifier.weight(1f),
                        )
                        WeftButton(
                            text = "Take photo",
                            onClick = camera::launch,
                            modifier = Modifier.weight(1f),
                            variant = WeftButtonVariant.Secondary,
                        )
                    }
                }
            }
        },
    ) {
        // The result comes before the request. The page's first screen answers "what did I get",
        // and the four option rows that decide the next pick sit below it: with the launchers in the
        // action bar, a request-first order pushed the outcome a whole screen down the panel.
        DemoCard(
            title = "Result",
            caption = "The bytes are already resized and re-encoded; the original size is not reported, " +
                "so the page shows only what the library returned.",
        ) {
            val processing = pickerState is WeftMediaState.Processing ||
                cameraState is WeftMediaState.Processing
            if (lastImages.isEmpty() && processing) {
                // A pick is the page's slow step: the picker runs out of process and the camera
                // re-encodes what it captured. The card keeps the height the result will take, so the
                // option rows below it do not jump when the image arrives.
                WeftSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(96.dp),
                )
            } else if (lastImages.isEmpty()) {
                // The text-only state (`text_only`): the launchers already sit in the fixed action
                // bar, so the card says what is missing without a second copy of the button.
                WeftStateView(
                    title = "No image yet",
                    body = "The picker and the camera both return to this card.",
                )
            } else {
                lastImages.forEach { image ->
                    WeftText(image.describeTitle(), role = WeftTextRole.Label)
                    Spacer(Modifier.height(4.dp))
                    DemoValueRow("file name", image.fileName ?: "not reported")
                    Spacer(Modifier.height(4.dp))
                    DemoValueRow("source", image.source.name)
                    Spacer(Modifier.height(4.dp))
                    DemoValueRow("mime type", image.mimeType)
                    Spacer(Modifier.height(4.dp))
                    DemoValueRow("size", formatPixels(image.width, image.height))
                    Spacer(Modifier.height(4.dp))
                    DemoValueRow("bytes", formatBytes(image.sizeBytes))
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        DemoCard(
            title = "Request",
            caption = "A launcher is remembered against its request: changing a setting starts a new " +
                "request and the state above returns to Idle.",
        ) {
            DemoChipRow(
                label = "max selection",
                options = demoSelectionCounts,
                selected = maxSelection,
                optionLabel = { it.toString() },
                onSelect = { maxSelection = it },
            )
            Spacer(Modifier.height(12.dp))
            DemoChipRow(
                label = "longest side (px)",
                options = demoDimensionOptions,
                selected = maxDimension,
                optionLabel = { it.toString() },
                onSelect = { maxDimension = it },
            )
            Spacer(Modifier.height(12.dp))
            DemoChipRow(
                label = "quality",
                options = demoQualityOptions,
                selected = quality,
                optionLabel = { it.toString() },
                onSelect = { quality = it },
            )
            Spacer(Modifier.height(12.dp))
            DemoChipRow(
                label = "format",
                options = demoFormats,
                selected = format,
                optionLabel = { it.name.uppercase() },
                onSelect = { format = it },
            )
            Spacer(Modifier.height(12.dp))
            DemoValueRow("mime type", format.mimeType)
            Spacer(Modifier.height(6.dp))
            DemoValueRow("lossy", if (transform.isLossy) "yes · quality applies" else "no · quality ignored")
            Spacer(Modifier.height(6.dp))
            DemoValueRow(
                label = "expected size",
                value = "${formatPixels(DemoSourceWidth, DemoSourceHeight)} → " +
                    formatPixels(expected.width, expected.height),
            )
            Spacer(Modifier.height(10.dp))
            WeftText(
                text = "The transform only shrinks: an image that already fits keeps its own size. " +
                    "WebP is written on Android and Desktop; iOS reports UnsupportedFormat instead " +
                    "of relabelling the bytes.",
                role = WeftTextRole.Caption,
            )
        }

        DemoCard(
            title = "Launchers",
            caption = "The picker returns only what the user chose and needs no library permission; " +
                "the camera hands the capture to the camera app, so this app declares no CAMERA permission.",
        ) {
            DemoStatusRow("picker", pickerState.describe(), pickerState.tone())
            Spacer(Modifier.height(6.dp))
            DemoStatusRow("camera", cameraState.describe(), cameraState.tone())
            Spacer(Modifier.height(8.dp))
            WeftText(
                text = "A dismissed sheet is Cancelled, not Failed. A partial multi-selection is " +
                    "Failed and carries no images, so this page can never show half of what was chosen.",
                role = WeftTextRole.Caption,
            )
        }

        DemoCard(
            title = "App state",
            caption = "DemoMediaStore keeps the last ${DemoMediaStore.MaxImages} images in memory so a " +
                "later screen can export them.",
            details = "Nothing is uploaded. The store writes nothing by itself: only the export " +
                "button below writes the kept bytes, and only into this app's own directory.",
        ) {
            val kept = store.assets
            DemoStatusRow(
                label = "kept",
                status = "${kept.size} of ${DemoMediaStore.MaxImages}",
                tone = if (kept.isEmpty()) DemoTone.Neutral else DemoTone.Success,
            )
            if (kept.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                DemoValueRow("total bytes", formatBytes(store.totalBytes))
                Spacer(Modifier.height(8.dp))
                kept.forEach { image ->
                    DemoValueRow(
                        label = image.describeTitle(),
                        value = "${formatPixels(image.width, image.height)} · " +
                            formatBytes(image.sizeBytes),
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            WeftButton(
                text = "Clear app state",
                onClick = { confirmingClear = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = kept.isNotEmpty(),
                variant = WeftButtonVariant.Secondary,
            )
        }

        DemoCard(
            title = "Export",
            caption = "Writes the kept bytes to this app's own directory so a device session can read " +
                "the file the library produced: pixels, EXIF orientation and encoded size.",
            details = "weft-media returns bytes and no path, and this page never writes them on its " +
                "own. The directory below is the app's, not the photo library's: `adb pull` reads the " +
                "Android one without a permission, and `simctl get_app_container` names the iOS one.",
        ) {
            WeftButton(
                text = "Export kept images",
                onClick = {
                    val images = store.assets
                    val written = images.mapIndexed { position, image ->
                        exporter.export(image.exportFileName(position), image)
                    }.filterNotNull()
                    lastExport = "${written.size} of ${images.size} file(s) written"
                    record(
                        if (written.isEmpty()) {
                            "export · nothing written"
                        } else {
                            "export · ${written.size} file(s) · ${written.first()}"
                        },
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = store.assets.isNotEmpty() && exporter.isAvailable,
            )
            Spacer(Modifier.height(8.dp))
            if (exporter.isAvailable) {
                DemoValueRow("files", lastExport ?: "none yet")
                Spacer(Modifier.height(6.dp))
                WeftText(exporter.directory.orEmpty(), role = WeftTextRole.Caption)
            } else {
                WeftText(
                    text = exporter.unsupportedReason ?: "This platform has no app files to write to.",
                    role = WeftTextRole.Caption,
                )
            }
        }

        DemoCard(
            title = "Event log",
            caption = "What the launchers reported, newest first.",
        ) {
            if (events.isEmpty()) {
                WeftText("No media event yet.", role = WeftTextRole.Caption)
            } else {
                events.forEach { line ->
                    WeftText(line, role = WeftTextRole.Caption)
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    // Dropping the kept images is the one step here that cannot be undone: nothing was written to
    // disk, so the bytes are gone once the store forgets them.
    DemoDestructiveDialog(
        visible = confirmingClear,
        title = "Clear the app state?",
        text = "The ${store.assets.size} kept image(s) leave this process. A file already exported " +
            "stays in the app's directory; the bytes held here cannot be recovered, so pick or take " +
            "a photo again to get one back.",
        confirmLabel = "Clear app state",
        onConfirm = {
            store.clear()
            record("cleared · the app state holds no image")
            confirmingClear = false
        },
        onDismissRequest = { confirmingClear = false },
    )
}

/** The status line one launcher state reports. */
private fun WeftMediaState.describe(): String = when (this) {
    WeftMediaState.Idle -> "idle"
    WeftMediaState.Launching -> "sheet open"
    is WeftMediaState.Processing -> "processing $selectedCount"
    is WeftMediaState.Completed -> "completed ${images.size}"
    WeftMediaState.Cancelled -> "cancelled"
    is WeftMediaState.Failed -> "failed · ${failure.reason}"
}

/** Whether a launcher state is a success, a decision, or a failure. */
private fun WeftMediaState.tone(): DemoTone = when (this) {
    is WeftMediaState.Completed -> DemoTone.Success
    WeftMediaState.Cancelled -> DemoTone.Notice
    is WeftMediaState.Failed -> DemoTone.Error
    else -> DemoTone.Neutral
}

/** One line describing a result, for the event log. */
private fun WeftMediaResult.describe(): String = when (this) {
    is WeftMediaResult.Success ->
        "${images.size} image(s) · ${formatBytes(images.sumOf { it.sizeBytes })}"
    WeftMediaResult.Cancelled -> "cancelled"
    is WeftMediaResult.Failed -> "failed · ${failure.reason} · ${failure.message}"
}

/** The name the result card and the app-state card label one image with. */
private fun WeftPickedImage.describeTitle(): String {
    val name = fileName ?: id
    val origin = if (source == WeftMediaSource.Camera) "camera" else "picker"
    return "$name · $origin"
}

@Preview
@Composable
private fun MediaDemoScreenPreview() {
    DemoPreview {
        MediaDemoScreen(store = DemoMediaStore(), onBack = {})
    }
}
