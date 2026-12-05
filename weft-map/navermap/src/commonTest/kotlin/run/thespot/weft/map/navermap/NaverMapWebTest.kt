package run.thespot.weft.map.navermap

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.Circle
import run.thespot.weft.core.map.LatLng
import run.thespot.weft.core.map.LatLngBounds
import run.thespot.weft.core.map.MapCameraChangeSource
import run.thespot.weft.core.map.MapCameraSnapshot
import run.thespot.weft.core.map.MapCircle
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.MapMarker
import run.thespot.weft.core.map.MapMarkerAnchor
import run.thespot.weft.core.map.MapMarkerEvent
import run.thespot.weft.core.map.MapMarkerIcon
import run.thespot.weft.core.map.MapPolygon
import run.thespot.weft.core.map.MapPolyline
import run.thespot.weft.core.map.MapScope
import run.thespot.weft.core.map.Marker
import run.thespot.weft.core.map.Polygon
import run.thespot.weft.core.map.Polyline
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState
import run.thespot.weft.core.map.rememberMapContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NaverMapWebTest {
    @Test
    fun encodesPayloadWithCameraCommandAndAllOverlayTypes() {
        val factory = NaverWebTestMapContentFactory()
        try {
            val state = WeftMapState(
                CameraPosition(
                    target = LatLng(37.5665, 126.978),
                    zoom = 15f,
                    bearing = 15f,
                    tilt = 10f,
                ),
            )
            state.fitBounds(
                bounds = LatLngBounds(
                    southwest = LatLng(37.50, 126.90),
                    northeast = LatLng(37.60, 127.05),
                ),
                paddingDp = 24f,
                animated = true,
                durationMillis = 350,
            )

            val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A)
            val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
            assertTrue(NaverMapWeb.dataUrl(MapMarkerIcon(jpegBytes)).startsWith("data:image/jpeg;base64,"))
            assertEquals("#112233", NaverMapWeb.colorHex(Color(0xFF112233)))
            assertEquals("#80112233", NaverMapWeb.colorArgbHex(Color(0x80112233)))

            val marker = MapMarker(
                id = "m-1",
                position = LatLng(37.5665, 126.978),
                title = "Seoul City Hall",
                snippet = "Plaza",
                icon = MapMarkerIcon(pngBytes),
                anchor = MapMarkerAnchor(0.25f, 0.75f),
                rotationDegrees = 45f,
                zIndex = 3f,
                visible = true,
                selected = true,
                labelText = "City Hall",
                badgeText = "HQ",
            )
            val polyline = MapPolyline(
                id = "p-1",
                points = listOf(LatLng(37.56, 126.97), LatLng(37.57, 126.98)),
                color = Color(0xFF0B57D0),
                widthDp = 5f,
                zIndex = 2f,
                visible = true,
            )
            val polygon = MapPolygon(
                id = "g-1",
                points = listOf(
                    LatLng(37.55, 126.96),
                    LatLng(37.55, 126.99),
                    LatLng(37.58, 126.97),
                ),
                fillColor = Color(0x403366FF),
                strokeColor = Color(0xCC112233),
                strokeWidthDp = 3f,
                zIndex = 1f,
                visible = false,
            )
            val circle = MapCircle(
                id = "c-1",
                center = LatLng(37.565, 126.975),
                radiusMeters = 250.0,
                fillColor = Color(0x20FF0000),
                strokeColor = Color(0xFFFF0000),
                strokeWidthDp = 2f,
                zIndex = 4f,
                visible = true,
            )

            val content = factory.build(
                markers = listOf(marker),
                polylines = listOf(polyline),
                polygons = listOf(polygon),
                circles = listOf(circle),
            )
            val rawJson = NaverMapWeb.encodePayload(state, content)
            val decoded = NaverMapWeb.json.decodeFromString(NaverMapWebPayload.serializer(), rawJson)

            assertEquals(37.5665, decoded.camera.lat)
            assertEquals(126.978, decoded.camera.lng)
            assertEquals(15.0, decoded.camera.zoom)
            assertEquals(15.0, decoded.camera.bearing)
            assertEquals(10.0, decoded.camera.tilt)

            val cmd = assertNotNull(decoded.command)
            assertEquals("fitBounds", cmd.kind)
            assertEquals(true, cmd.animated)
            assertEquals(350, cmd.duration)
            assertEquals(24.0, cmd.padding)
            assertEquals(37.50, cmd.swLat)
            assertEquals(126.90, cmd.swLng)
            assertEquals(37.60, cmd.neLat)
            assertEquals(127.05, cmd.neLng)

            val m = decoded.content.markers.single()
            assertEquals("m-1", m.id)
            assertEquals(37.5665, m.lat)
            assertEquals(126.978, m.lng)
            assertEquals("Seoul City Hall", m.title)
            assertEquals("Plaza", m.snippet)
            assertTrue(assertNotNull(m.icon).startsWith("data:image/png;base64,"))
            assertEquals(0.25, m.anchorX)
            assertEquals(0.75, m.anchorY)
            assertEquals(45.0, m.rotation)
            assertEquals(3.0, m.zIndex)
            assertTrue(m.visible)
            assertTrue(m.selected)
            assertEquals("City Hall", m.label)
            assertEquals("HQ", m.badge)

            val p = decoded.content.polylines.single()
            assertEquals("p-1", p.id)
            assertEquals(2, p.points.size)
            assertEquals("#FF0B57D0", p.color)
            assertEquals(5.0, p.width)
            assertEquals(2.0, p.zIndex)
            assertTrue(p.visible)

            val g = decoded.content.polygons.single()
            assertEquals("g-1", g.id)
            assertEquals(3, g.points.size)
            assertEquals("#403366FF", g.fill)
            assertEquals("#CC112233", g.stroke)
            assertEquals(3.0, g.strokeWidth)
            assertEquals(1.0, g.zIndex)
            assertFalse(g.visible)

            val c = decoded.content.circles.single()
            assertEquals("c-1", c.id)
            assertEquals(37.565, c.lat)
            assertEquals(126.975, c.lng)
            assertEquals(250.0, c.radius)
            assertEquals("#20FF0000", c.fill)
            assertEquals("#FFFF0000", c.stroke)
            assertEquals(2.0, c.strokeWidth)
            assertEquals(4.0, c.zIndex)
            assertTrue(c.visible)
        } finally {
            factory.close()
        }
    }

    @Test
    fun pageAndApplyScriptIncludeBridgeIdentifiersAndEscapeKey() {
        val rawKey = "demo\"key\\with'special"
        val html = NaverMapWeb.page(rawKey)
        val apply = NaverMapWeb.applyScript("{\"camera\":{}}")

        assertTrue(apply.contains("window.__weftNaverMap.apply("))
        assertTrue(apply.contains(NaverMapWeb.MAP_ELEMENT_ID))
        assertTrue(html.contains(NaverMapWeb.MAP_ELEMENT_ID))
        assertTrue(html.contains("ncpKeyId"))
        assertFalse(html.contains(rawKey), "Raw unescaped key must not appear in generated HTML")
        assertTrue(html.contains("demo\\\"key\\\\with'special"))
    }

    @Test
    fun decodesEventsAndDrivesSessionCallbacksAndCommandAcknowledgement() {
        val state = WeftMapState(CameraPosition(LatLng(37.5665, 126.978), zoom = 14f))
        state.moveCamera(CameraPosition(LatLng(35.1796, 129.0756), zoom = 12f))
        val issuedCommandId = assertNotNull(state.cameraCommand).id

        var readyCount = 0
        val snapshots = mutableListOf<MapCameraSnapshot>()
        val taps = mutableListOf<LatLng>()
        val longPresses = mutableListOf<LatLng>()
        val markerTaps = mutableListOf<MapMarkerEvent>()
        val errors = mutableListOf<Throwable>()

        val session = NaverMapWebSession(
            initialState = state,
            initialCallbacks = WeftMapCallbacks(
                onReady = { readyCount += 1 },
                onCameraChanged = { snapshots += it },
                onMapTap = { taps += it },
                onMapLongPress = { longPresses += it },
                onMarkerTap = { markerTaps += it },
            ),
            initialOnError = { errors += it },
        )

        val batch = listOf(
            """{"type":"ready","minZoom":6,"maxZoom":21}""",
            """not valid json""",
            """{"type":"unknown","extra":123}""",
            """{"type":"camera","lat":37.56,"lng":126.97,"zoom":15,"bearing":0,"tilt":0,"moving":true,"source":"gesture","swLat":37.5,"swLng":126.9,"neLat":37.6,"neLng":127.0}""",
            """{"type":"camera","lat":999.0,"lng":126.97,"zoom":15}""",
            """{"type":"tap","lat":37.561,"lng":126.971}""",
            """{"type":"longPress","lat":37.562,"lng":126.972}""",
            """{"type":"markerTap","markerId":"m-42","lat":37.563,"lng":126.973}""",
            """{"type":"command","id":$issuedCommandId,"ok":true}""",
        ).joinToString("\n")

        val decoded = NaverMapWeb.decodeEvents(batch)
        assertEquals(8, decoded.size)

        session.handle(decoded)

        assertTrue(session.isReady)
        assertEquals(1, readyCount)
        assertEquals(1, snapshots.size)
        val snap = snapshots.single()
        assertEquals(LatLng(37.56, 126.97), snap.position.target)
        assertEquals(15f, snap.position.zoom)
        assertEquals(LatLngBounds(LatLng(37.5, 126.9), LatLng(37.6, 127.0)), snap.visibleBounds)
        assertTrue(snap.isMoving)
        assertEquals(MapCameraChangeSource.Gesture, snap.source)
        assertEquals(listOf(LatLng(37.561, 126.971)), taps)
        assertEquals(listOf(LatLng(37.562, 126.972)), longPresses)
        assertEquals(listOf(MapMarkerEvent("m-42", LatLng(37.563, 126.973))), markerTaps)
        assertNull(state.cameraCommand)
        assertTrue(errors.isEmpty())

        val errorBatch = listOf(
            """{"type":"error","code":"sdk-load","message":"first failure"}""",
            """{"type":"error","code":"sdk-load","message":"second failure"}""",
        ).joinToString("\n")
        session.handle(NaverMapWeb.decodeEvents(errorBatch))

        assertFalse(session.isReady)
        assertEquals(1, errors.size)
        assertIs<NaverMapException>(errors.single())
        assertEquals("first failure", errors.single().message)
    }

    @Test
    fun encodesBase64AcrossPaddingCases() {
        assertEquals("", NaverMapWeb.encodeBase64(ByteArray(0)))
        assertEquals("aGk=", NaverMapWeb.encodeBase64("hi".encodeToByteArray()))
        assertEquals("TWFu", NaverMapWeb.encodeBase64("Man".encodeToByteArray()))
        assertEquals("TQ==", NaverMapWeb.encodeBase64("M".encodeToByteArray()))
    }
}

private class NaverWebTestMapContentFactory {
    private val frameClock = BroadcastFrameClock()
    private val context = Dispatchers.Unconfined + frameClock
    private val recomposer = Recomposer(context)
    private val scope = CoroutineScope(SupervisorJob() + context)
    private val recomposerJob = scope.launch { recomposer.runRecomposeAndApplyChanges() }
    private val composition = Composition(NaverWebTestNoOpApplier, recomposer)
    private val currentContent = mutableStateOf<@Composable MapScope.() -> Unit>(
        {},
        policy = neverEqualPolicy(),
    )
    private val snapshots = mutableListOf<MapContent>()
    private var frameTimeNanos = 0L

    init {
        composition.setContent {
            snapshots += rememberMapContent(currentContent.value)
        }
        recompose()
    }

    fun build(
        markers: List<MapMarker> = emptyList(),
        polylines: List<MapPolyline> = emptyList(),
        polygons: List<MapPolygon> = emptyList(),
        circles: List<MapCircle> = emptyList(),
    ): MapContent {
        currentContent.value = {
            markers.forEach { Marker(it) }
            polylines.forEach { Polyline(it) }
            polygons.forEach { Polygon(it) }
            circles.forEach { Circle(it) }
        }
        recompose()
        return snapshots.last()
    }

    private fun recompose() {
        Snapshot.sendApplyNotifications()
        repeat(4) {
            frameClock.sendFrame(++frameTimeNanos)
            Snapshot.sendApplyNotifications()
        }
    }

    fun close() {
        composition.dispose()
        recomposerJob.cancel()
        recomposer.cancel()
        scope.cancel()
    }
}

private object NaverWebTestNoOpApplier : AbstractApplier<Unit>(Unit) {
    override fun insertTopDown(index: Int, instance: Unit) = Unit
    override fun insertBottomUp(index: Int, instance: Unit) = Unit
    override fun remove(index: Int, count: Int) = Unit
    override fun move(from: Int, to: Int, count: Int) = Unit
    override fun onClear() = Unit
}
