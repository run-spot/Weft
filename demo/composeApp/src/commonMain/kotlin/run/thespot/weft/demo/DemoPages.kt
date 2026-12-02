package run.thespot.weft.demo

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import run.thespot.weft.core.LocalWeft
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
import run.thespot.weft.demo.LoginRoute
import run.thespot.weft.demo.MapRoute
import run.thespot.weft.demo.OverviewRoute
import run.thespot.weft.demo.PushRoute
import run.thespot.weft.navigation.WeftNavController

private val Ink = Color(0xFF172033)
private val MutedInk = Color(0xFF647087)
internal val Canvas = Color(0xFFF3F5F9)
private val PanelColor = Color.White
private val BorderColor = Color(0xFFE0E5EF)
private val Accent = Color(0xFF3859D8)
private val Success = Color(0xFF167A52)
private val Notice = Color(0xFF9A6200)

@Composable
internal fun Header() {
    Column {
        BasicText(
            text = "Weft Demo",
            style = TextStyle(color = Ink, fontSize = 28.sp, fontWeight = FontWeight.Bold),
        )
        Spacer(Modifier.height(4.dp))
        BasicText(
            text = "A Kotlin-only consumer for Weft capability modules",
            style = TextStyle(color = MutedInk, fontSize = 14.sp),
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
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(if (selected) Accent else PanelColor, RoundedCornerShape(12.dp))
                    .border(
                        BorderStroke(1.dp, if (selected) Accent else BorderColor),
                        RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(route) }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = label,
                    style = TextStyle(
                        color = if (selected) Color.White else MutedInk,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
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
        Panel {
            BasicText("Runtime", style = titleStyle())
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = "Weft is created once and provided with WeftApp. The map page resolves MapPlugin through LocalWeft.",
                style = bodyStyle(),
            )
            Spacer(Modifier.height(14.dp))
            StatusLine("weft-core", "Installed", Success)
            Spacer(Modifier.height(8.dp))
            StatusLine(
                name = "weft-kakaomap",
                status = if (mapInstalled) "Installed" else "Add a native app key",
                color = if (mapInstalled) Success else Notice,
            )
            Spacer(Modifier.height(8.dp))
            StatusLine("weft-login", "M0 · no public API", Notice)
            Spacer(Modifier.height(8.dp))
            StatusLine("weft-push", "M0 · no public API", Notice)
        }

        Panel {
            BasicText("Reported health checks", style = titleStyle())
            Spacer(Modifier.height(8.dp))
            BasicText(
                text = if (healthChecks.isEmpty()) {
                    "No installed plugin reported a probe. Weft collects checks but does not send network requests."
                } else {
                    healthChecks.joinToString(separator = "\n") { "${it.name} · ${it.method} ${it.url}" }
                },
                style = bodyStyle(),
            )
        }

        Panel {
            BasicText("Open a module", style = titleStyle())
            Spacer(Modifier.height(12.dp))
            ModuleRow(
                name = "Map",
                detail = "Kakao Maps · markers and overlays",
                status = if (mapInstalled) "Ready" else "Key needed",
                statusColor = if (mapInstalled) Success else Notice,
                onClick = { controller.push(MapRoute) },
            )
            Spacer(Modifier.height(10.dp))
            ModuleRow(
                name = "Login",
                detail = "OAuth / PKCE API is not implemented",
                status = "M0",
                statusColor = Notice,
                onClick = { controller.push(LoginRoute) },
            )
            Spacer(Modifier.height(10.dp))
            ModuleRow(
                name = "Push",
                detail = "Registration API is not implemented",
                status = "M0",
                statusColor = Notice,
                onClick = { controller.push(PushRoute) },
            )
        }
    }
}

@Composable
internal fun MapPage(session: DemoSession) {
    val enteredNativeAppKey = session.enteredNativeAppKey
    val activeNativeAppKey = session.activeNativeAppKey
    val mapError = session.mapError
    val mapPluginInstalled = LocalWeft.current.getOrNull<MapPlugin>() != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Panel {
            BasicText("Kakao map provider", style = titleStyle())
            Spacer(Modifier.height(6.dp))
            BasicText(
                text = "This page installs KakaoMap as the MapPlugin capability, then renders the same map contract on Android and iOS.",
                style = bodyStyle(),
            )
            if (!mapPluginInstalled) {
                Spacer(Modifier.height(16.dp))
                BasicText("Kakao native app key", style = labelStyle())
                Spacer(Modifier.height(7.dp))
                BasicTextField(
                    value = enteredNativeAppKey,
                    onValueChange = session::updateEnteredNativeAppKey,
                    singleLine = true,
                    textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelColor, RoundedCornerShape(10.dp))
                        .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 13.dp),
                )
                Spacer(Modifier.height(10.dp))
                ActionButton(
                    label = "Install map provider",
                    enabled = enteredNativeAppKey.isNotBlank(),
                    onClick = session::installMapProvider,
                )
                Spacer(Modifier.height(8.dp))
                BasicText(
                    text = "The key stays in memory and is not written to a file.",
                    style = captionStyle(),
                )
            } else {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill("Provider installed", Success)
                    Spacer(Modifier.width(10.dp))
                    BasicText(
                        text = "${activeNativeAppKey.length} characters",
                        style = captionStyle(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                ActionButton("Remove provider", onClick = session::removeMapProvider)
            }
        }

        if (mapPluginInstalled) {
            mapError?.let { message ->
                Panel {
                    BasicText("Map reported an error", style = titleStyle())
                    Spacer(Modifier.height(6.dp))
                    BasicText(message, style = bodyStyle())
                }
            }

            val mapState = rememberWeftMapState(
                CameraPosition(
                    target = LatLng(37.5665, 126.9780),
                    zoom = 15f,
                ),
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp)
                    .background(PanelColor, RoundedCornerShape(16.dp))
                    .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(16.dp)),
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
                            color = Accent,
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

            BasicText(
                text = "The sample renders one marker, a polyline, a polygon, and a circle through WeftMap.",
                style = captionStyle(),
            )
        }
    }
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
        Panel {
            StatusPill(milestone, Notice)
            Spacer(Modifier.height(14.dp))
            BasicText(title, style = TextStyle(color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Bold))
            Spacer(Modifier.height(6.dp))
            BasicText(artifact, style = captionStyle())
            Spacer(Modifier.height(14.dp))
            BasicText(message, style = bodyStyle())
        }
        Panel {
            BasicText("How to exercise it later", style = titleStyle())
            Spacer(Modifier.height(7.dp))
            BasicText(
                text = "When this module gains a public capability API, add its WeftPlugin to the runtime and expose an interactive flow on this page.",
                style = bodyStyle(),
            )
        }
    }
}

@Composable
private fun ModuleRow(
    name: String,
    detail: String,
    status: String,
    statusColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFFF8F9FC), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(name, style = labelStyle())
            Spacer(Modifier.height(3.dp))
            BasicText(detail, style = captionStyle())
        }
        Spacer(Modifier.width(8.dp))
        StatusPill(status, statusColor)
    }
}

@Composable
private fun StatusLine(name: String, status: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(name, style = labelStyle())
        StatusPill(status, color)
    }
}

@Composable
private fun StatusPill(label: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color.copy(alpha = 0.10f), RoundedCornerShape(20.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        BasicText(
            text = label,
            style = TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun ActionButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val color = if (enabled) Accent else Color(0xFFAFB7C6)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(color, RoundedCornerShape(11.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PanelColor, RoundedCornerShape(16.dp))
            .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(16.dp))
            .padding(16.dp),
    ) {
        content()
    }
}

private fun titleStyle() = TextStyle(color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)

private fun labelStyle() = TextStyle(color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

private fun bodyStyle() = TextStyle(color = MutedInk, fontSize = 13.sp, lineHeight = 19.sp)

private fun captionStyle() = TextStyle(color = MutedInk, fontSize = 11.sp, lineHeight = 16.sp)
