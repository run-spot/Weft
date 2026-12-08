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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftDialog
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
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoMapProvider
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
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

/** Share of the page height the map keeps; the controls read as the sheet under it. */
private const val MapViewportShare = 0.52f

/**
 * The map tour.
 *
 * A Weft runtime holds one map provider, so the page first lets the visitor choose Kakao Maps or
 * NAVER Maps and type that provider's key; the choice and key go to [DemoSession], the app installs
 * the provider into its Weft runtime, and the same screen then renders `WeftMap` above this panel.
 * Camera commands and the live camera readout exercise `WeftMapState`.
 *
 * The map surface is the page's fixed viewport and takes the larger share: it keeps the most of the
 * screen while the controls sit under it as a sheet, so a drag on the map never scrolls the controls
 * away and the controls never scroll the map out of view. Before a provider is installed the slot
 * holds a placeholder of the same height, so installing one grows the map instead of jumping the
 * page.
 */
@Composable
internal fun MapDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val mapPlugin = LocalWeft.current.getOrNull<MapPlugin>()
    var confirmRemove by remember { mutableStateOf(false) }
    val mapState = rememberWeftMapState(initialCamera)
    // An installed provider shrinks its card to one summary row; `Change provider` opens the chooser
    // again. The chooser starts open whenever there is nothing installed yet.
    var choosingProvider by remember { mutableStateOf(session.mapProvider == null) }

    DemoPage(
        title = "Map",
        subtitle = "One MapPlugin contract, two providers: Kakao Maps and NAVER Maps.",
        onBack = onBack,
        viewportShare = MapViewportShare,
        viewport = {
            if (mapPlugin == null) {
                MapPlaceholder()
            } else {
                MapViewport(state = mapState, onError = session::reportMapError)
            }
        },
    ) {
        // The cameras come before the provider card: they are what the map on screen can do now, and
        // the provider chooser is configuration a visitor opens once.
        if (mapPlugin != null) {
            CameraPresetCard(state = mapState)
        }

        DemoCard(
            title = "Map provider",
            caption = "Keys stay in memory only.",
            details = "Register the demo package id with the provider console before using it on a device.",
        ) {
            val installed = session.mapProvider
            if (installed != null && !choosingProvider) {
                DemoValueRow(
                    label = "installed",
                    value = "${installed.label} · ${session.activeMapKey.length} characters in memory",
                )
                Spacer(Modifier.height(8.dp))
                WeftButton(
                    text = "Change provider",
                    onClick = { choosingProvider = true },
                    modifier = Modifier.fillMaxWidth(),
                    variant = WeftButtonVariant.Secondary,
                )
            } else {
                DemoMapProvider.entries.forEach { provider ->
                    MapProviderRow(
                        provider = provider,
                        selected = session.mapProviderChoice == provider,
                        installed = session.mapProvider == provider,
                        onSelect = { session.selectMapProvider(provider) },
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(2.dp))
                DemoTextField(
                    label = "${session.mapProviderChoice.label} key",
                    value = session.enteredMapKey,
                    onValueChange = session::updateEnteredMapKey,
                    placeholder = session.mapProviderChoice.keyPlaceholder,
                )
                Spacer(Modifier.height(10.dp))
                WeftButton(
                    text = "Install ${session.mapProviderChoice.label}",
                    enabled = session.enteredMapKey.isNotBlank(),
                    onClick = {
                        val label = session.mapProviderChoice.label
                        session.installMapProvider()
                        choosingProvider = false
                        session.snackbar.show("$label installed")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        session.mapError?.let { message ->
            DemoCard(title = "Provider error") {
                WeftText(message, role = WeftTextRole.Body, color = LocalWeftTheme.current.colors.error)
            }
        }

        if (mapPlugin != null) {
            DemoCard(title = "Live camera state") {
                CameraReadout(state = mapState)
            }

            WeftButton(
                text = "Remove provider",
                onClick = { confirmRemove = true },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
        }
    }

    WeftDialog(
        visible = confirmRemove,
        onDismissRequest = { confirmRemove = false },
        title = "Remove the map provider?",
        text = "The provider key is cleared from memory.",
        confirmButton = {
            WeftButton(
                text = "Remove",
                onClick = {
                    session.removeMapProvider()
                    confirmRemove = false
                    session.snackbar.show("Map provider removed")
                },
            )
        },
        dismissButton = {
            WeftButton(
                text = "Cancel",
                onClick = { confirmRemove = false },
                variant = WeftButtonVariant.Text,
            )
        },
    )
}

/**
 * The camera presets and the zoom pair.
 *
 * It sits above the provider chooser: this is what the map on screen can do now, while the chooser
 * is configuration a visitor opens once.
 */
@Composable
private fun CameraPresetCard(state: WeftMapState) {
    DemoCard(
        title = "Camera presets",
        caption = "Each preset animates the camera; the zoom pair keeps its centre.",
    ) {
        presets.forEach { preset ->
            WeftButton(
                text = preset.label,
                onClick = {
                    state.animateCamera(
                        CameraPosition(target = preset.position, zoom = preset.zoom),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
            )
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
}

/**
 * What the viewport shows before a provider is installed.
 *
 * It takes the viewport's whole height, so installing a provider replaces a surface with a surface
 * instead of pushing every control down the page.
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
                    text = "Choose a provider below and install it with its key.",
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
 * One provider choice row.
 *
 * The row is a card the visitor taps to choose which provider the key field and the install button
 * configure; the pill reports whether that provider is the installed one.
 */
@Composable
private fun MapProviderRow(
    provider: DemoMapProvider,
    selected: Boolean,
    installed: Boolean,
    onSelect: () -> Unit,
) {
    WeftCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onSelect,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                WeftText(provider.label, role = WeftTextRole.Label)
                Spacer(Modifier.height(3.dp))
                WeftText(provider.note, role = WeftTextRole.Caption)
            }
            Spacer(Modifier.width(10.dp))
            DemoPill(
                label = when {
                    installed -> "Installed"
                    selected -> "Selected"
                    else -> "Configure"
                },
                tone = when {
                    installed -> DemoTone.Success
                    selected -> DemoTone.Notice
                    else -> DemoTone.Neutral
                },
            )
        }
    }
}

/**
 * The live camera readout.
 *
 * It reads [WeftMapState.cameraPosition] here rather than in the page, so a drag on the map
 * recomposes this card only instead of every card on the page.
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
