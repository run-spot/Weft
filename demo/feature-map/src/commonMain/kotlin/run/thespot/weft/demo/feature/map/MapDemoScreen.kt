package run.thespot.weft.demo.feature.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import run.thespot.weft.core.designsystem.WeftDialog
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextField
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.Circle
import run.thespot.weft.core.map.LatLng
import run.thespot.weft.core.map.MapMarker
import run.thespot.weft.core.map.MapPlugin
import run.thespot.weft.core.map.Marker
import run.thespot.weft.core.map.WeftMap
import run.thespot.weft.core.map.rememberWeftMapState
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoSession
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow

/** Camera presets the map page can jump to. */
private data class CameraPreset(val label: String, val position: LatLng, val zoom: Float)

private val presets = listOf(
    CameraPreset("Pangyo", LatLng(37.3948, 127.1112), 16f),
    CameraPreset("Gangnam", LatLng(37.4979, 127.0276), 16f),
    CameraPreset("Seoul Station", LatLng(37.5547, 126.9707), 16f),
)

/**
 * The map tour.
 *
 * The Kakao provider needs a native app key, so the page first asks for one and hands it to
 * [DemoSession]: the app installs `KakaoMap` into its Weft runtime and the same screen then renders
 * the map. Camera commands and the live camera readout exercise `WeftMapState`.
 */
@Composable
internal fun MapDemoScreen(
    session: DemoSession,
    onBack: () -> Unit,
) {
    val mapPlugin = LocalWeft.current.getOrNull<MapPlugin>()
    var confirmRemove by remember { mutableStateOf(false) }

    DemoPage(
        title = "Map",
        subtitle = "Kakao Maps through the provider-neutral MapPlugin contract.",
        onBack = onBack,
    ) {
        if (mapPlugin == null) {
            DemoCard(
                title = "Install the Kakao map provider",
                caption = "The key stays in memory only. Add the demo package id to the Kakao app configuration before using it on a device.",
            ) {
                WeftTextField(
                    value = session.enteredNativeAppKey,
                    onValueChange = session::updateEnteredNativeAppKey,
                    placeholder = "Kakao native app key",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                WeftButton(
                    text = "Install map provider",
                    enabled = session.enteredNativeAppKey.isNotBlank(),
                    onClick = {
                        session.installMapProvider()
                        session.snackbar.show("Kakao map provider installed")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                DemoValueRow("weft-kakaomap", "not installed")
            }
        } else {
            DemoCard(title = "Provider") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DemoPill("Kakao installed", DemoTone.Success)
                    Spacer(Modifier.width(10.dp))
                    WeftText(
                        "${session.activeNativeAppKey.length} characters in memory",
                        role = WeftTextRole.Caption,
                    )
                }
            }

            session.mapError?.let { message ->
                DemoCard(title = "Provider error") {
                    WeftText(message, role = WeftTextRole.Body, color = LocalWeftTheme.current.colors.error)
                }
            }

            val mapState = rememberWeftMapState(
                CameraPosition(target = LatLng(37.5665, 126.9780), zoom = 15f),
            )
            val camera = mapState.cameraPosition

            WeftSurface(
                modifier = Modifier.fillMaxWidth().height(360.dp),
                shape = LocalWeftTheme.current.shapes.large,
            ) {
                WeftMap(
                    state = mapState,
                    modifier = Modifier.fillMaxSize(),
                    onError = session::reportMapError,
                    content = {
                        Marker(
                            MapMarker(
                                id = "demo-camera-target",
                                position = camera.target,
                                title = "Camera target",
                                snippet = "${camera.target.latitude.fixed(4)}, ${camera.target.longitude.fixed(4)}",
                            ),
                        )
                        Circle(
                            id = "demo-radius",
                            center = LatLng(37.5665, 126.9780),
                            radiusMeters = 250.0,
                            fillColor = Color(0x223B9B72),
                            strokeColor = Color(0xCC167A52),
                        )
                    },
                )
            }

            DemoCard(title = "Camera presets") {
                presets.forEach { preset ->
                    WeftButton(
                        text = preset.label,
                        onClick = {
                            mapState.animateCamera(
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
                        onClick = { mapState.zoomIn(animated = true) },
                        modifier = Modifier.weight(1f),
                        variant = WeftButtonVariant.Secondary,
                    )
                    WeftButton(
                        text = "Zoom out",
                        onClick = { mapState.zoomOut(animated = true) },
                        modifier = Modifier.weight(1f),
                        variant = WeftButtonVariant.Secondary,
                    )
                }
            }

            DemoCard(title = "Live camera state") {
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
                DemoValueRow("moving", mapState.isCameraMoving.toString())
                Spacer(Modifier.height(6.dp))
                DemoValueRow("last source", mapState.cameraChangeSource.name)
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
        text = "The Kakao native app key is cleared from memory.",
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
