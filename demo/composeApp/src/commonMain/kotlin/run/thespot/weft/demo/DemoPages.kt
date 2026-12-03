package run.thespot.weft.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.LocalWeftTheme
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftCard
import run.thespot.weft.core.designsystem.WeftDialog
import run.thespot.weft.core.designsystem.WeftSurface
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextField
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.designsystem.WeftTopBar
import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.Circle
import run.thespot.weft.core.map.LatLng
import run.thespot.weft.core.map.MapMarker
import run.thespot.weft.core.map.MapPlugin
import run.thespot.weft.core.map.Marker
import run.thespot.weft.core.map.Polygon
import run.thespot.weft.core.map.Polyline
import run.thespot.weft.core.map.WeftMap
import run.thespot.weft.core.map.rememberWeftMapState
import run.thespot.weft.navigation.WeftNavController

@Composable
internal fun Header() {
    Column {
        WeftTopBar(title = "Weft Demo")
        Spacer(Modifier.height(4.dp))
        WeftText(
            text = "A Kotlin-only consumer for Weft capability modules",
            role = WeftTextRole.Body,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
internal fun DemoNavigationBar(
    currentRoute: NavKey?,
    onSelect: (NavKey) -> Unit,
) {
    val destinations: List<Pair<String, NavKey>> = listOf(
        "Overview" to OverviewRoute,
        "Map" to MapRoute,
        "Login" to LoginRoute,
        "Push" to PushRoute,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        destinations.forEach { (label, route) ->
            val selected = currentRoute == route
            WeftButton(
                text = label,
                onClick = { onSelect(route) },
                modifier = Modifier.weight(1f),
                variant = if (selected) WeftButtonVariant.Primary else WeftButtonVariant.Secondary,
            )
        }
    }
}

@Composable
internal fun OverviewPage(controller: WeftNavController) {
    val weft = LocalWeft.current
    val mapInstalled = weft.getOrNull<MapPlugin>() != null
    val healthChecks = weft.healthChecks()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WeftCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                WeftText("Runtime", role = WeftTextRole.Title)
                Spacer(Modifier.height(8.dp))
                WeftText(
                    text = "Weft is created once and provided with WeftApp. The map page resolves MapPlugin through LocalWeft.",
                    role = WeftTextRole.Body,
                )
                Spacer(Modifier.height(14.dp))
                StatusLine("weft-core", "Installed", success = true)
                Spacer(Modifier.height(8.dp))
                StatusLine(
                    name = "weft-kakaomap",
                    status = if (mapInstalled) "Installed" else "Add a native app key",
                    success = mapInstalled,
                )
                Spacer(Modifier.height(8.dp))
                StatusLine("weft-login", "M0 · no public API", success = false)
                Spacer(Modifier.height(8.dp))
                StatusLine("weft-push", "M0 · no public API", success = false)
            }
        }

        WeftCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                WeftText("Reported health checks", role = WeftTextRole.Title)
                Spacer(Modifier.height(8.dp))
                WeftText(
                    text = if (healthChecks.isEmpty()) {
                        "No installed plugin reported a probe. Weft collects checks but does not send network requests."
                    } else {
                        healthChecks.joinToString(separator = "\n") { "${it.name} · ${it.method} ${it.url}" }
                    },
                    role = WeftTextRole.Body,
                )
            }
        }

        WeftCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                WeftText("Open a module", role = WeftTextRole.Title)
                Spacer(Modifier.height(12.dp))
                ModuleRow(
                    name = "Map",
                    detail = "Kakao Maps · markers and overlays",
                    status = if (mapInstalled) "Ready" else "Key needed",
                    success = mapInstalled,
                    onClick = { controller.push(MapRoute) },
                )
                Spacer(Modifier.height(10.dp))
                ModuleRow(
                    name = "Login",
                    detail = "OAuth / PKCE API is not implemented",
                    status = "M0",
                    success = false,
                    onClick = { controller.push(LoginRoute) },
                )
                Spacer(Modifier.height(10.dp))
                ModuleRow(
                    name = "Push",
                    detail = "Registration API is not implemented",
                    status = "M0",
                    success = false,
                    onClick = { controller.push(PushRoute) },
                )
            }
        }
    }
}

@Composable
internal fun MapPage(session: DemoSession) {
    val enteredNativeAppKey = session.enteredNativeAppKey
    val activeNativeAppKey = session.activeNativeAppKey
    val mapError = session.mapError
    val mapPluginInstalled = LocalWeft.current.getOrNull<MapPlugin>() != null
    var confirmRemove by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WeftCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                WeftText("Kakao map provider", role = WeftTextRole.Title)
                Spacer(Modifier.height(6.dp))
                WeftText(
                    text = "This page installs KakaoMap as the MapPlugin capability, then renders the same map contract on Android and iOS.",
                    role = WeftTextRole.Body,
                )
                if (!mapPluginInstalled) {
                    Spacer(Modifier.height(16.dp))
                    WeftText("Kakao native app key", role = WeftTextRole.Label)
                    Spacer(Modifier.height(7.dp))
                    WeftTextField(
                        value = enteredNativeAppKey,
                        onValueChange = session::updateEnteredNativeAppKey,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    WeftButton(
                        text = "Install map provider",
                        enabled = enteredNativeAppKey.isNotBlank(),
                        onClick = {
                            session.installMapProvider()
                            session.snackbar.show("Kakao map provider installed")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        variant = WeftButtonVariant.Primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    WeftText(
                        text = "The key stays in memory and is not written to a file.",
                        role = WeftTextRole.Caption,
                    )
                } else {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusPill("Provider installed", success = true)
                        Spacer(Modifier.width(10.dp))
                        WeftText(
                            text = "${activeNativeAppKey.length} characters",
                            role = WeftTextRole.Caption,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    WeftButton(
                        text = "Remove provider",
                        onClick = { confirmRemove = true },
                        modifier = Modifier.fillMaxWidth(),
                        variant = WeftButtonVariant.Secondary,
                    )
                }
            }
        }

        if (mapPluginInstalled) {
            mapError?.let { message ->
                WeftCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        WeftText("Map reported an error", role = WeftTextRole.Title)
                        Spacer(Modifier.height(6.dp))
                        WeftText(message, role = WeftTextRole.Body)
                    }
                }
            }

            val mapState = rememberWeftMapState(
                CameraPosition(
                    target = LatLng(37.5665, 126.9780),
                    zoom = 15f,
                ),
            )

            WeftSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                shape = LocalWeftTheme.current.shapes.large,
            ) {
                WeftMap(
                    state = mapState,
                    modifier = Modifier.fillMaxSize(),
                    onError = session::reportMapError,
                    content = {
                        Marker(
                            MapMarker(
                                id = "weft-demo-city-hall",
                                position = LatLng(37.5665, 126.9780),
                                title = "Weft Demo",
                                snippet = "Seoul City Hall",
                            ),
                        )
                        Polyline(
                            id = "weft-demo-route",
                            points = listOf(
                                LatLng(37.5665, 126.9780),
                                LatLng(37.5680, 126.9810),
                                LatLng(37.5700, 126.9820),
                            ),
                            color = Color(0xFF3859D8),
                            widthDp = 6f,
                        )
                        Polygon(
                            id = "weft-demo-area",
                            points = listOf(
                                LatLng(37.5658, 126.9755),
                                LatLng(37.5678, 126.9765),
                                LatLng(37.5684, 126.9795),
                                LatLng(37.5662, 126.9802),
                            ),
                            fillColor = Color(0x333859D8),
                            strokeColor = Color(0xCC3859D8),
                        )
                        Circle(
                            id = "weft-demo-pickup-radius",
                            center = LatLng(37.5665, 126.9780),
                            radiusMeters = 250.0,
                            fillColor = Color(0x223B9B72),
                            strokeColor = Color(0xCC167A52),
                        )
                    },
                )
            }

            WeftText(
                text = "The sample renders one marker, a polyline, a polygon, and a circle through WeftMap.",
                role = WeftTextRole.Caption,
            )
        }
    }

    WeftDialog(
        visible = confirmRemove,
        onDismissRequest = { confirmRemove = false },
        title = "Remove the map provider?",
        text = "The Kakao native app key stays in memory only and is cleared.",
        confirmButton = {
            WeftButton(
                text = "Remove",
                variant = WeftButtonVariant.Primary,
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
                variant = WeftButtonVariant.Text,
                onClick = { confirmRemove = false },
            )
        },
    )
}

@Composable
internal fun CapabilityStatusPage(
    title: String,
    artifact: String,
    milestone: String,
    message: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WeftCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                StatusPill(milestone, success = false)
                Spacer(Modifier.height(14.dp))
                WeftText(title, role = WeftTextRole.Headline)
                Spacer(Modifier.height(6.dp))
                WeftText(artifact, role = WeftTextRole.Caption)
                Spacer(Modifier.height(14.dp))
                WeftText(message, role = WeftTextRole.Body)
            }
        }
        WeftCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                WeftText("How to exercise it later", role = WeftTextRole.Title)
                Spacer(Modifier.height(7.dp))
                WeftText(
                    text = "When this module gains a public capability API, add its WeftPlugin to the runtime and expose an interactive flow on this page.",
                    role = WeftTextRole.Body,
                )
            }
        }
    }
}

@Composable
private fun ModuleRow(
    name: String,
    detail: String,
    status: String,
    success: Boolean,
    onClick: () -> Unit,
) {
    WeftCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                WeftText(name, role = WeftTextRole.Label)
                Spacer(Modifier.height(3.dp))
                WeftText(detail, role = WeftTextRole.Caption)
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(status, success = success)
        }
    }
}

@Composable
private fun StatusLine(name: String, status: String, success: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WeftText(name, role = WeftTextRole.Label)
        StatusPill(status, success = success)
    }
}

@Composable
private fun StatusPill(label: String, success: Boolean) {
    val theme = LocalWeftTheme.current
    val color = if (success) theme.colors.success else theme.colors.secondary
    WeftSurface(
        color = color.copy(alpha = 0.10f),
        shape = theme.shapes.pill,
    ) {
        WeftText(
            text = label,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            role = WeftTextRole.Label,
            color = color,
        )
    }
}
