package run.thespot.weft.demo.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftActionSheet
import run.thespot.weft.core.designsystem.WeftActionSheetItem
import run.thespot.weft.core.designsystem.WeftAlertAction
import run.thespot.weft.core.designsystem.WeftAlertActionKind
import run.thespot.weft.core.designsystem.WeftAlertDialog
import run.thespot.weft.core.designsystem.WeftAlertTextField
import run.thespot.weft.core.designsystem.WeftBottomSheet
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftConfirmDialog
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.Circle
import run.thespot.weft.core.map.LatLng
import run.thespot.weft.core.map.MapMarker
import run.thespot.weft.core.map.MapPlugin
import run.thespot.weft.core.map.Marker
import run.thespot.weft.core.map.WeftMap
import run.thespot.weft.core.map.WeftMapState
import run.thespot.weft.core.map.rememberWeftMapState
import run.thespot.weft.demo.core.DemoChipRow
import run.thespot.weft.demo.core.DemoMapProvider
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoSurfacePage
import run.thespot.weft.demo.core.DemoTextField
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow

/** Camera presets the map page can jump to. */
private data class CameraPreset(val label: String, val position: LatLng, val zoom: Float)

private val presets = listOf(
    CameraPreset("Pangyo", LatLng(37.3948, 127.1112), 16f),
    CameraPreset("Gangnam", LatLng(37.4979, 127.0276), 16f),
    CameraPreset("Seoul Station", LatLng(37.5547, 126.9707), 16f),
)

private val initialCamera = CameraPosition(target = LatLng(37.5665, 126.9780), zoom = 15f)

/**
 * The collapsed band of the map sheet: one summary line plus the navigation-bar inset the sheet
 * draws inside its own height, so the line is not clipped at the gesture bar.
 */
private val MapPeekHeight = 112.dp

/**
 * The map tour.
 *
 * A Weft runtime holds one map provider, so the page first lets the visitor choose Kakao Maps or
 * NAVER Maps and type that provider's key; the choice and key go to [DemoSession], the app installs
 * the provider into its Weft runtime, and the same screen then renders `WeftMap` under the sheet.
 *
 * The map is the page here, not a viewport above a panel: it fills the screen and the controls sit
 * in a persistent sheet over it, which is the shape a map has in a Korean app. A drag on the map
 * still pans it everywhere the sheet does not cover, and back still leaves the screen - the sheet has
 * no scrim and takes no back press. The provider is configuration rather than a judgement about the
 * surface, so choosing one happens in a modal sheet over the map, and that chooser starts open when
 * nothing is installed yet.
 */
@Composable
internal fun MapDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val mapPlugin = LocalWeft.current.getOrNull<MapPlugin>()
    var confirmRemove by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var driveName by remember { mutableStateOf("Untitled drive") }
    var providerActions by remember { mutableStateOf(false) }
    var providerActionsAnchor by remember { mutableStateOf<Rect?>(null) }
    var sheetExpanded by remember { mutableStateOf(false) }
    val mapState = rememberWeftMapState(initialCamera)
    var choosingProvider by remember { mutableStateOf(session.mapProvider == null) }

    DemoSurfacePage(
        title = "Map",
        onBack = onBack,
        sheetExpanded = sheetExpanded,
        onSheetExpandedChange = { sheetExpanded = it },
        peekHeight = MapPeekHeight,
        surface = {
            if (mapPlugin == null) {
                MapPlaceholder()
            } else {
                MapViewport(state = mapState, onError = session::reportMapError)
                // Two floating controls over the content, which is what the glass material is for.
                // The `⋯` opens the sheet's provider commands again as an action sheet anchored on
                // this button, which iOS presents as a popover pointing here (where the system drops
                // the cancel row and treats a tap outside as the cancel: the shape `anchor` asks
                // for). The expanded sheet covers the map's lower half, and Apple's own map removes
                // its floating buttons when the sheet grows instead of stacking controls over it,
                // so this demo does the same (`WeftButtonVariant.Glass` is not for bars or sheets).
                if (!sheetExpanded) {
                    WeftButton(
                        text = "\u22EF",
                        onClick = { providerActions = true },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                            .onGloballyPositioned { coordinates ->
                                providerActionsAnchor = coordinates.boundsInWindow()
                            },
                        variant = WeftButtonVariant.Secondary,
                    )
                    WeftButton(
                        text = "Recenter",
                        onClick = { mapState.animateCamera(initialCamera) },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp),
                        variant = WeftButtonVariant.Glass,
                    )
                }
            }
        },
    ) {
        // Everything above the summary is what the sheet reveals: what the map on screen can do now,
        // then the camera it is showing, then the provider step.
        WeftText(
            text = "One MapPlugin contract, two providers. Drag the sheet up for the camera controls.",
            role = WeftTextRole.Caption,
        )
        if (mapPlugin != null) {
            CameraSheetControls(state = mapState)
            CameraReadout(state = mapState)
            session.mapError?.let { message ->
                WeftText(message, role = WeftTextRole.Caption, color = LocalWeftTheme.current.colors.error)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeftButton(
                    text = "Change provider",
                    onClick = { choosingProvider = true },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
                WeftButton(
                    text = "Remove provider",
                    onClick = { confirmRemove = true },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
            }
        } else {
            WeftButton(
                text = "Choose a provider",
                onClick = { choosingProvider = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        WeftButton(
            text = "Name this drive",
            onClick = { renameOpen = true },
            modifier = Modifier.fillMaxWidth(),
            variant = WeftButtonVariant.Text,
        )
        MapSummaryRow(session = session, state = mapState, hasMap = mapPlugin != null)
    }

    // The provider chooser is a modal sheet: a key field answers the keyboard, which a persistent
    // sheet laid out over the surface cannot do without resizing what is behind it.
    WeftBottomSheet(
        visible = choosingProvider,
        onDismissRequest = { choosingProvider = false },
    ) {
        ProviderChooser(
            session = session,
            onInstalled = {
                choosingProvider = false
                sheetExpanded = true
            },
        )
    }

    WeftActionSheet(
        visible = providerActions,
        onDismissRequest = { providerActions = false },
        actions = listOf(
            WeftActionSheetItem("Change provider") {
                providerActions = false
                choosingProvider = true
            },
            WeftActionSheetItem("Remove provider", destructive = true) {
                providerActions = false
                confirmRemove = true
            },
        ),
        cancelLabel = "Cancel",
        title = "Map provider",
        message = "One provider draws the map at a time.",
        anchor = providerActionsAnchor,
    )

    // The data alert, twice: the confirmation this screen used to draw with `WeftDialog`, and a form
    // with a text field. On iOS both are the system's `UIAlertController`: the confirmation shows the
    // destructive style and the form shows the system keyboard, Dynamic Type, and a Return key that
    // fires the preferred action.
    WeftConfirmDialog(
        visible = confirmRemove,
        onDismissRequest = { confirmRemove = false },
        title = "Remove the map provider?",
        text = "The provider key is cleared from memory.",
        confirmLabel = "Remove",
        onConfirm = {
            session.removeMapProvider()
            confirmRemove = false
            session.snackbar.show("Map provider removed")
        },
        dismissLabel = "Cancel",
        destructive = true,
    )

    WeftAlertDialog(
        visible = renameOpen,
        onDismissRequest = { renameOpen = false },
        title = "Name this drive",
        message = "The name is only shown to you.",
        textFields = listOf(
            WeftAlertTextField(
                value = driveName,
                onValueChange = { driveName = it },
                placeholder = "Name",
            ),
        ),
        actions = listOf(
            WeftAlertAction("Cancel", { renameOpen = false }, WeftAlertActionKind.Cancel),
            WeftAlertAction(
                label = "Save",
                onClick = {
                    renameOpen = false
                    session.snackbar.show("Drive renamed to $driveName")
                },
                preferred = true,
            ),
        ),
    )
}

/**
 * The camera commands the sheet holds: three presets, then the zoom pair.
 *
 * A preset moves the camera, so it is a button and not a chip: `WeftChip`'s contract is a selection
 * that stays on, and a row of chips would say the camera is still at the last place it jumped from.
 */
@Composable
private fun CameraSheetControls(
    state: WeftMapState,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        presets.forEach { preset ->
            WeftButton(
                text = preset.label,
                onClick = {
                    state.animateCamera(
                        CameraPosition(target = preset.position, zoom = preset.zoom),
                    )
                },
                modifier = Modifier.weight(1f),
                variant = WeftButtonVariant.Secondary,
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WeftButton(
            text = "Zoom in",
            onClick = { state.zoomIn(animated = true) },
            modifier = Modifier.weight(1f),
            variant = WeftButtonVariant.Secondary,
        )
        WeftButton(
            text = "Zoom out",
            onClick = { state.zoomOut(animated = true) },
            modifier = Modifier.weight(1f),
            variant = WeftButtonVariant.Secondary,
        )
    }
}

/**
 * The line the collapsed sheet shows: which provider is drawing the map and where its camera is.
 *
 * It is the sheet's last block on purpose - a collapsed v1 sheet shows the bottom of its content, so
 * the summary a reader gets before dragging is the one written last.
 */
@Composable
private fun MapSummaryRow(
    session: DemoSession,
    state: WeftMapState,
    hasMap: Boolean,
) {
    val provider = session.mapProvider
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            WeftText(
                text = provider?.label ?: "No provider installed",
                role = WeftTextRole.Label,
                maxLines = 1,
            )
            Spacer(Modifier.height(3.dp))
            WeftText(
                text = if (hasMap) {
                    "zoom ${state.cameraPosition.zoom.toDouble().fixed(2)} · drag up for the controls"
                } else {
                    "choose a provider to draw the map"
                },
                role = WeftTextRole.Caption,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(8.dp))
        DemoPill(
            label = if (hasMap) "live" else "idle",
            tone = if (hasMap) DemoTone.Success else DemoTone.Neutral,
        )
    }
}

/**
 * The provider choice, the key field and the install action, in the modal sheet.
 *
 * One Weft runtime holds one provider, so the two choices are a chip row that stays on screen with the
 * key field under it: the visitor sees which provider the field belongs to while typing, and the note
 * under the row says where that provider's key comes from.
 */
@Composable
private fun ProviderChooser(
    session: DemoSession,
    onInstalled: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WeftText("Map provider", role = WeftTextRole.Title)
        WeftText(
            text = "Keys stay in memory only. Register the demo package id with the provider " +
                "console before using it on a device.",
            role = WeftTextRole.Caption,
        )
        DemoChipRow(
            label = "provider",
            options = DemoMapProvider.entries,
            selected = session.mapProviderChoice,
            optionLabel = { it.label },
            onSelect = { session.selectMapProvider(it) },
        )
        WeftText(session.mapProviderChoice.note, role = WeftTextRole.Caption)
        DemoTextField(
            label = "${session.mapProviderChoice.label} key",
            value = session.enteredMapKey,
            onValueChange = session::updateEnteredMapKey,
            placeholder = session.mapProviderChoice.keyPlaceholder,
        )
        WeftButton(
            text = "Install ${session.mapProviderChoice.label}",
            enabled = session.enteredMapKey.isNotBlank(),
            onClick = {
                val label = session.mapProviderChoice.label
                session.installMapProvider()
                session.snackbar.show("$label installed")
                onInstalled()
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * What the viewport shows before a provider is installed.
 *
 * It fills the page like the map it stands in for, so installing a provider replaces a surface with
 * a surface instead of reflowing the screen.
 */
@Composable
private fun MapPlaceholder() {
    WeftSurface(
        modifier = Modifier.fillMaxSize(),
        shape = LocalWeftTheme.current.shapes.large,
    ) {
        Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WeftText("No map provider installed", role = WeftTextRole.Label)
                Spacer(Modifier.height(4.dp))
                WeftText(
                    text = "Choose a provider and install it with its key. The map fills this screen " +
                        "once it is installed.",
                    role = WeftTextRole.Caption,
                )
            }
        }
    }
}

/** The installed provider's surface with its declarative marker content. */
@Composable
private fun MapViewport(
    state: WeftMapState,
    onError: (Throwable) -> Unit,
) {
    WeftSurface(
        modifier = Modifier.fillMaxSize(),
        shape = LocalWeftTheme.current.shapes.large,
    ) {
        WeftMap(
            state = state,
            modifier = Modifier.fillMaxSize(),
            onError = onError,
            content = {
                Marker(
                    MapMarker(
                        id = "demo-city-hall",
                        position = initialCamera.target,
                        title = "Seoul City Hall",
                        snippet = "37.5665, 126.9780",
                    ),
                )
                Circle(
                    id = "demo-radius",
                    center = initialCamera.target,
                    radiusMeters = 250.0,
                    fillColor = Color(0x223B9B72),
                    strokeColor = Color(0xCC167A52),
                )
            },
        )
    }
}

/**
 * The live camera readout.
 *
 * It reads [WeftMapState.cameraPosition] here rather than in the page, so a drag on the map
 * recomposes this block only instead of every control in the sheet.
 */
@Composable
private fun CameraReadout(state: WeftMapState) {
    val camera = state.cameraPosition
    DemoValueRow("latitude", camera.target.latitude.fixed(5))
    Spacer(Modifier.height(6.dp))
    DemoValueRow("longitude", camera.target.longitude.fixed(5))
    Spacer(Modifier.height(6.dp))
    DemoValueRow("zoom", camera.zoom.toDouble().fixed(2))
    Spacer(Modifier.height(6.dp))
    DemoValueRow("bearing", camera.bearing.toDouble().fixed(1))
    Spacer(Modifier.height(6.dp))
    DemoValueRow("tilt", camera.tilt.toDouble().fixed(1))
    Spacer(Modifier.height(6.dp))
    DemoValueRow("moving", state.isCameraMoving.toString())
    Spacer(Modifier.height(6.dp))
    DemoValueRow("last source", state.cameraChangeSource.name)
}

/** Rounds [this] to [digits] decimals without the JVM-only `String.format`. */
private fun Double.fixed(digits: Int): String {
    var factor = 1.0
    repeat(digits) { factor *= 10.0 }
    val rounded = kotlin.math.round(this * factor) / factor
    return rounded.toString()
}

@Preview
@Composable
private fun MapDemoScreenPreview() {
    DemoPreview {
        MapDemoScreen(session = remember { DemoSession() }, onBack = {})
    }
}
