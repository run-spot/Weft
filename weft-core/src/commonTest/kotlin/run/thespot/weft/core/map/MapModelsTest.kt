package run.thespot.weft.core.map

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class MapModelsTest {
    @Test
    fun latLngAcceptsFiniteCoordinatesWithinBounds() {
        assertEquals(LatLng(-90.0, -180.0), LatLng(-90.0, -180.0))
        assertEquals(LatLng(90.0, 180.0), LatLng(90.0, 180.0))
    }

    @Test
    fun latLngRejectsNonFiniteAndOutOfRangeCoordinates() {
        assertFailsWith<IllegalArgumentException> {
            LatLng(Double.NaN, 0.0)
        }.also { assertEquals("latitude must be finite and between -90 and 90", it.message) }
        assertFailsWith<IllegalArgumentException> {
            LatLng(91.0, 0.0)
        }.also { assertEquals("latitude must be finite and between -90 and 90", it.message) }
        assertFailsWith<IllegalArgumentException> {
            LatLng(0.0, Double.POSITIVE_INFINITY)
        }.also { assertEquals("longitude must be finite and between -180 and 180", it.message) }
        assertFailsWith<IllegalArgumentException> {
            LatLng(0.0, -181.0)
        }.also { assertEquals("longitude must be finite and between -180 and 180", it.message) }
    }

    @Test
    fun cameraPositionValidatesZoomBearingAndTilt() {
        val target = LatLng(37.5665, 126.9780)
        assertEquals(15f, CameraPosition(target).zoom)

        assertFailsWith<IllegalArgumentException> {
            CameraPosition(target, zoom = -0.1f)
        }.also { assertEquals("zoom must be finite and non-negative", it.message) }
        assertFailsWith<IllegalArgumentException> {
            CameraPosition(target, zoom = Float.POSITIVE_INFINITY)
        }.also { assertEquals("zoom must be finite and non-negative", it.message) }
        assertFailsWith<IllegalArgumentException> {
            CameraPosition(target, bearing = Float.NaN)
        }.also { assertEquals("bearing must be finite", it.message) }
        assertFailsWith<IllegalArgumentException> {
            CameraPosition(target, tilt = 90.1f)
        }.also { assertEquals("tilt must be finite and between 0 and 90", it.message) }
    }

    @Test
    fun markerIdMustNotBeBlank() {
        assertFailsWith<IllegalArgumentException> {
            MapMarker(id = "   ", position = LatLng(0.0, 0.0))
        }.also { assertEquals("marker id must not be blank", it.message) }
    }

    @Test
    fun markerIconCopiesEncodedBytesAndUsesContentEquality() {
        val input = byteArrayOf(1, 2, 3)
        val icon = MapMarkerIcon(input)
        input[0] = 9

        assertContentEquals(byteArrayOf(1, 2, 3), icon.encodedBytes)
        val exportedBytes = icon.encodedBytes
        exportedBytes[1] = 9
        assertContentEquals(byteArrayOf(1, 2, 3), icon.encodedBytes)
        assertEquals(MapMarkerIcon(byteArrayOf(1, 2, 3)), icon)
        assertFailsWith<IllegalArgumentException> { MapMarkerIcon(byteArrayOf()) }
    }

    @Test
    fun markerPresentationValidatesAnchorsAndAngles() {
        assertEquals(MapMarkerAnchor.BottomCenter, MapMarkerAnchor())
        assertFailsWith<IllegalArgumentException> { MapMarkerAnchor(x = 1.1f) }
        assertFailsWith<IllegalArgumentException> { MapMarkerAnchor(y = Float.NaN) }
        assertFailsWith<IllegalArgumentException> {
            MapMarker(id = "bad-rotation", position = LatLng(0.0, 0.0), rotationDegrees = Float.NaN)
        }
        assertFailsWith<IllegalArgumentException> {
            MapMarker(id = "bad-rank", position = LatLng(0.0, 0.0), zIndex = Float.POSITIVE_INFINITY)
        }
    }

    @Test
    fun mapStateExposesAnImmutableCameraPosition() {
        val camera = CameraPosition(LatLng(0.0, 0.0))
        val state = WeftMapState(cameraPosition = camera)

        assertEquals(camera, state.cameraPosition)
        assertEquals(camera, state.initialCameraPosition)
    }

    @Test
    fun mapStatePublishesMoveAndFitBoundsCommands() {
        val state = WeftMapState(CameraPosition(LatLng(0.0, 0.0)))
        val destination = CameraPosition(LatLng(1.0, 2.0), zoom = 8f, bearing = 45f, tilt = 20f)

        state.moveCamera(destination)
        val move = assertIs<MapCameraCommand.Move>(state.cameraCommand)
        assertEquals(destination, move.position)
        assertEquals(false, move.animated)

        state.animateCamera(destination, durationMillis = 250)
        val animatedMove = assertIs<MapCameraCommand.Move>(state.cameraCommand)
        assertEquals(true, animatedMove.animated)
        assertEquals(250, animatedMove.durationMillis)

        val bounds = LatLngBounds(LatLng(-1.0, -2.0), LatLng(3.0, 4.0))
        state.fitBounds(bounds, paddingDp = 12f, animated = false)
        val fit = assertIs<MapCameraCommand.FitBounds>(state.cameraCommand)
        assertEquals(bounds, fit.bounds)
        assertEquals(12f, fit.paddingDp)
        assertEquals(false, fit.animated)
    }

    @Test
    fun mapStateAcknowledgesOnlyTheCurrentCameraCommand() {
        val state = WeftMapState(CameraPosition(LatLng(0.0, 0.0)))
        state.moveCamera(CameraPosition(LatLng(1.0, 2.0)))
        val firstCommand = checkNotNull(state.cameraCommand)

        state.acknowledgeCameraCommand(firstCommand.id)

        assertNull(state.cameraCommand)

        val userCamera = CameraPosition(LatLng(3.0, 4.0), zoom = 9f)
        state.updateFromProvider(
            MapCameraSnapshot(
                position = userCamera,
                visibleBounds = null,
                isMoving = false,
                source = MapCameraChangeSource.Gesture,
            ),
        )
        assertEquals(userCamera, state.cameraPosition)

        state.animateCamera(CameraPosition(LatLng(5.0, 6.0)))
        val newerCommand = checkNotNull(state.cameraCommand)

        state.acknowledgeCameraCommand(firstCommand.id)

        assertEquals(newerCommand, state.cameraCommand)
        state.acknowledgeCameraCommand(newerCommand.id)
        assertNull(state.cameraCommand)
    }

    @Test
    fun mapStateZoomCommandsPreserveOtherCameraFields() {
        val camera = CameraPosition(LatLng(1.0, 2.0), zoom = 8f, bearing = 45f, tilt = 20f)
        val state = WeftMapState(camera)

        state.zoomBy(2f, animated = false)

        val move = assertIs<MapCameraCommand.Move>(state.cameraCommand)
        assertEquals(camera.copy(zoom = 10f), move.position)
        assertEquals(false, move.animated)

        assertFailsWith<IllegalArgumentException> { state.zoomTo(Float.NaN) }
        assertFailsWith<IllegalArgumentException> { state.animateCamera(camera, durationMillis = -1) }
        assertFailsWith<IllegalArgumentException> {
            state.fitBounds(LatLngBounds(LatLng(0.0, 0.0), LatLng(1.0, 1.0)), paddingDp = -1f)
        }
    }

    @Test
    fun mapContentCopiesTheMarkerSnapshot() {
        val markers = mutableListOf(MapMarker(id = "one", position = LatLng(0.0, 0.0)))
        val content = MapContent(markers)

        markers += MapMarker(id = "two", position = LatLng(1.0, 1.0))

        assertEquals(listOf(MapMarker(id = "one", position = LatLng(0.0, 0.0))), content.markers)
    }

    @Test
    fun polylineValidatesIdentityGeometryAndWidthAndCopiesPoints() {
        val input = mutableListOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0))
        val polyline = MapPolyline(id = "route", points = input, widthDp = 0f)

        input += LatLng(2.0, 2.0)

        assertEquals(2, polyline.points.size)
        assertFailsWith<IllegalArgumentException> { MapPolyline(" ", input) }
        assertFailsWith<IllegalArgumentException> { MapPolyline("short", listOf(input.first())) }
        assertFailsWith<IllegalArgumentException> { MapPolyline("bad-width", input, widthDp = -1f) }
        assertFailsWith<IllegalArgumentException> { MapPolyline("nan-width", input, widthDp = Float.NaN) }
        assertFailsWith<IllegalArgumentException> {
            MapPolyline("infinite-width", input, widthDp = Float.POSITIVE_INFINITY)
        }
    }

    @Test
    fun polygonValidatesIdentityGeometryAndWidthsAndCopiesPoints() {
        val input = mutableListOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0), LatLng(2.0, 0.0))
        val polygon = MapPolygon(id = "area", points = input, strokeWidthDp = 0f)

        input.clear()

        assertEquals(3, polygon.points.size)
        assertFailsWith<IllegalArgumentException> { MapPolygon(" ", emptyList()) }
        assertFailsWith<IllegalArgumentException> {
            MapPolygon("short", listOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0)))
        }
        assertFailsWith<IllegalArgumentException> {
            MapPolygon("bad-stroke", polygon.points, strokeWidthDp = -1f)
        }
        assertFailsWith<IllegalArgumentException> {
            MapPolygon("nan-stroke", polygon.points, strokeWidthDp = Float.NaN)
        }
        assertFailsWith<IllegalArgumentException> {
            MapPolygon("infinite-stroke", polygon.points, strokeWidthDp = Float.POSITIVE_INFINITY)
        }
    }

    @Test
    fun circleValidatesIdentityRadiusAndStrokeWidth() {
        val center = LatLng(0.0, 0.0)
        assertEquals(center, MapCircle("circle", center, 0.1).center)
        listOf(Double.NaN, Double.POSITIVE_INFINITY, 0.0, -1.0).forEach { radius ->
            assertFailsWith<IllegalArgumentException> { MapCircle("bad-radius", center, radius) }
        }
        assertFailsWith<IllegalArgumentException> { MapCircle(" ", center, 1.0) }
        assertFailsWith<IllegalArgumentException> { MapCircle("bad-stroke", center, 1.0, strokeWidthDp = -1f) }
        assertFailsWith<IllegalArgumentException> { MapCircle("nan-stroke", center, 1.0, strokeWidthDp = Float.NaN) }
    }

    @Test
    fun mapContentCopiesAllOverlaySnapshots() {
        val polyline = MapPolyline("route", listOf(LatLng(0.0, 0.0), LatLng(1.0, 1.0)))
        val polygon = MapPolygon("area", listOf(LatLng(0.0, 0.0), LatLng(1.0, 0.0), LatLng(0.0, 1.0)))
        val circle = MapCircle("radius", LatLng(0.0, 0.0), 100.0)
        val polylines = mutableListOf(polyline)
        val polygons = mutableListOf(polygon)
        val circles = mutableListOf(circle)

        val content = MapContent(emptyList(), polylines, polygons, circles)
        polylines.clear()
        polygons.clear()
        circles.clear()

        assertEquals(listOf(polyline), content.polylines)
        assertEquals(listOf(polygon), content.polygons)
        assertEquals(listOf(circle), content.circles)
    }

    @Test
    fun mapPluginExposesTheProviderNeutralRendererSignature() {
        val plugin: MapPlugin = object : MapPlugin {
            override val renderer: MapContentRenderer = { _, _, _, _, _ -> }
        }
        assertNotNull(plugin.renderer)
    }
}
