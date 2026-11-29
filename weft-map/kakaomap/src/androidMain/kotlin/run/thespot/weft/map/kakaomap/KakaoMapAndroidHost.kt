package run.thespot.weft.map.kakaomap

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Rect
import com.kakao.vectormap.KakaoMap
import com.kakao.vectormap.KakaoMapReadyCallback
import com.kakao.vectormap.KakaoMapSdk
import com.kakao.vectormap.GestureType
import com.kakao.vectormap.LatLng as KakaoLatLng
import com.kakao.vectormap.LatLngBounds as KakaoLatLngBounds
import com.kakao.vectormap.MapLifeCycleCallback
import com.kakao.vectormap.MapView
import com.kakao.vectormap.camera.CameraPosition as KakaoCameraPosition
import com.kakao.vectormap.camera.CameraUpdateFactory
import com.kakao.vectormap.label.Label
import com.kakao.vectormap.label.LabelLayer
import com.kakao.vectormap.label.LabelLayerOptions
import com.kakao.vectormap.label.LabelManager
import com.kakao.vectormap.label.LabelOptions
import com.kakao.vectormap.label.LabelStyle
import com.kakao.vectormap.label.LabelStyles
import com.kakao.vectormap.label.LabelTextBuilder
import com.kakao.vectormap.label.LabelTextStyle
import com.kakao.vectormap.label.TransformMethod
import com.kakao.vectormap.shape.MapPoints
import com.kakao.vectormap.shape.Polygon as KakaoPolygon
import com.kakao.vectormap.shape.PolygonOptions
import com.kakao.vectormap.shape.PolygonStyle
import com.kakao.vectormap.shape.PolygonStyles
import com.kakao.vectormap.shape.PolygonStylesSet
import com.kakao.vectormap.shape.Polyline as KakaoPolyline
import com.kakao.vectormap.shape.PolylineOptions
import com.kakao.vectormap.shape.PolylineStyle
import com.kakao.vectormap.shape.PolylineStyles
import com.kakao.vectormap.shape.PolylineStylesSet
import com.kakao.vectormap.shape.ShapeLayer
import com.kakao.vectormap.shape.ShapeLayerOptions
import com.kakao.vectormap.shape.ShapeManager
import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.MapMarker
import run.thespot.weft.core.map.MapCameraChangeSource
import run.thespot.weft.core.map.MapCameraCommand
import run.thespot.weft.core.map.MapMarkerAnchor
import run.thespot.weft.core.map.MapMarkerIcon
import run.thespot.weft.core.map.MapMarkerOrientation
import run.thespot.weft.core.map.LatLngBounds
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.roundToLong

internal class KakaoMapAndroidMapViewHost(
    private val context: Context,
    private val mapView: MapView,
) : KakaoMapAndroidHost {
    private var kakaoMap: KakaoMap? = null
    private var markerLayer: LabelLayer? = null
    private var markerReconciler: KakaoMapAndroidMarkerReconciler? = null
    private var shapeLayer: ShapeLayer? = null
    private var shapeReconciler: KakaoMapAndroidShapeReconciler? = null

    override fun start(
        appKey: String,
        initialCamera: CameraPosition,
        onReady: (KakaoMapZoomBounds) -> Unit,
        onEvent: (KakaoMapNativeEvent) -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        KakaoMapAndroidSdkInitializer.initialize(appKey) { key -> KakaoMapSdk.init(context, key) }
        mapView.start(
            object : MapLifeCycleCallback() {
                override fun onMapDestroy() {
                    kakaoMap = null
                    markerLayer = null
                    markerReconciler = null
                    shapeLayer = null
                    shapeReconciler = null
                }

                override fun onMapError(exception: Exception) {
                    onError(exception)
                }
            },
            object : KakaoMapReadyCallback() {
                override fun getPosition(): KakaoLatLng = initialCamera.target.toKakaoLatLng()

                override fun getZoomLevel(): Int = initialCamera.zoom.roundToInt()

                override fun onMapReady(map: KakaoMap) {
                    kakaoMap = map
                    installListeners(map, onEvent)
                    onReady(
                        KakaoMapZoomBounds(
                            min = map.minZoomLevel,
                            max = map.maxZoomLevel,
                        ),
                    )
                }
            },
        )
    }

    override fun render(
        camera: CameraPosition?,
        command: MapCameraCommand?,
        content: MapContent,
        onCameraUpdateAttempted: () -> Unit,
    ) {
        val readyMap = checkNotNull(kakaoMap) { "KakaoMap is not ready." }
        val markers = markerReconciler ?: createMarkerReconciler(readyMap).also { markerReconciler = it }
        val shapes = shapeReconciler ?: createShapeReconciler(readyMap).also { shapeReconciler = it }
        val previousMarkers = markers.snapshot
        val previousShapes = shapes.snapshot

        if (camera == null && command !is MapCameraCommand.FitBounds) {
            try {
                markers.render(content)
                shapes.render(content)
            } catch (failure: Throwable) {
                restoreContent(markers, previousMarkers, shapes, previousShapes, failure)
                throw failure
            }
            return
        }

        val previousNativeCamera = checkNotNull(readyMap.cameraPosition) {
            "Kakao Maps did not provide its current camera position."
        }
        var cameraAttempted = false
        try {
            markers.render(content)
            shapes.render(content)
            val cameraUpdate = command.toAndroidCameraUpdate(camera, readyMap)
            onCameraUpdateAttempted()
            cameraAttempted = true
            if (command?.animated == true) {
                readyMap.moveCamera(cameraUpdate, com.kakao.vectormap.camera.CameraAnimation.from(command.durationMillis))
            } else {
                readyMap.moveCamera(cameraUpdate)
            }
        } catch (failure: Throwable) {
            restoreContent(markers, previousMarkers, shapes, previousShapes, failure)
            if (cameraAttempted) {
                try {
                    readyMap.moveCamera(CameraUpdateFactory.newCameraPosition(previousNativeCamera))
                } catch (rollbackFailure: Throwable) {
                    failure.addSuppressedSafely(rollbackFailure)
                }
            }
            throw failure
        }
    }

    private fun restoreContent(
        markers: KakaoMapAndroidMarkerReconciler,
        previousMarkers: List<MapMarker>,
        shapes: KakaoMapAndroidShapeReconciler,
        previousShapes: List<KakaoMapOverlayShape>,
        failure: Throwable,
    ) {
        try {
            markers.restore(previousMarkers)
        } catch (rollbackFailure: Throwable) {
            failure.addSuppressedSafely(rollbackFailure)
        }
        try {
            shapes.restore(previousShapes)
        } catch (rollbackFailure: Throwable) {
            failure.addSuppressedSafely(rollbackFailure)
        }
    }

    override fun resume() {
        mapView.resume()
    }

    override fun pause() {
        mapView.pause()
    }

    override fun finish() {
        runKakaoMapHostTeardown(
            cleanupShapes = { shapeLayer?.removeAll() },
            finishEngine = { mapView.finish() },
            clearReferences = {
                kakaoMap = null
                markerLayer = null
                markerReconciler = null
                shapeLayer = null
                shapeReconciler = null
            },
        )
    }

    private fun createShapeReconciler(map: KakaoMap): KakaoMapAndroidShapeReconciler {
        val manager: ShapeManager = checkNotNull(map.shapeManager) {
            "Kakao Maps did not provide a shape manager."
        }
        val layer = checkNotNull(
            manager.addLayer(ShapeLayerOptions.from(SHAPE_LAYER_ID).setZOrder(SHAPE_LAYER_Z_ORDER)),
        ) { "Kakao Maps could not create the overlay shape layer." }
        shapeLayer = layer
        val nativeShapes = mutableMapOf<String, Any>()
        val density = context.resources.displayMetrics.density
        val polylineStyles = KakaoMapOverlayStyleRegistry("weft:polyline-style") { styleId, style ->
            val mapped = style.toKakaoMapAndroidStyle(density)
            val styles = PolylineStylesSet.from(
                styleId,
                PolylineStyles.from(PolylineStyle.from(mapped.strokeWidthPx, mapped.strokeColorArgb)),
            )
            checkNotNull(manager.addPolylineStyles(styles)) { "Kakao Maps rejected polyline style '$styleId'." }
        }
        val polygonStyles = KakaoMapOverlayStyleRegistry("weft:polygon-style") { styleId, style ->
            val mapped = style.toKakaoMapAndroidStyle(density)
            val fillArgb = mapped.fillColorArgb ?: Color.TRANSPARENT
            val styles = PolygonStylesSet.from(
                styleId,
                PolygonStyles.from(
                    PolygonStyle.from(0, fillArgb, mapped.strokeWidthPx, mapped.strokeColorArgb),
                ),
            )
            checkNotNull(manager.addPolygonStyles(styles)) { "Kakao Maps rejected polygon style '$styleId'." }
        }

        fun nextPolylineStyle(shape: KakaoMapOverlayShape): PolylineStylesSet = polylineStyles.getOrCreate(shape)

        fun nextPolygonStyle(shape: KakaoMapOverlayShape): PolygonStylesSet = polygonStyles.getOrCreate(shape)

        fun mapPoints(shape: KakaoMapOverlayShape): List<MapPoints> = listOf(
            MapPoints.fromLatLng(shape.points.map { KakaoLatLng.from(it.latitude, it.longitude) }),
        )

        return KakaoMapAndroidShapeReconciler(
            object : KakaoMapAndroidShapeLayer {
                override fun add(shape: KakaoMapOverlayShape) {
                    when (shape.kind) {
                        KakaoMapOverlayKind.Polyline -> {
                            val options = PolylineOptions.from()
                                .setMapPoints(mapPoints(shape))
                                .setStylesSet(nextPolylineStyle(shape))
                                .setZOrder(shape.zIndex.toKakaoMapAndroidZOrder())
                                .setVisible(shape.visible)
                                .apply { polylineId = shape.nativeId }
                            val native = checkNotNull(layer.addPolyline(options)) {
                                "Kakao Maps could not add polyline '${shape.nativeId}'."
                            }
                            nativeShapes[shape.nativeId] = native
                        }
                        KakaoMapOverlayKind.Polygon -> {
                            val options = PolygonOptions.from()
                                .setMapPoints(mapPoints(shape))
                                .setStylesSet(nextPolygonStyle(shape))
                                .setZOrder(shape.zIndex.toKakaoMapAndroidZOrder())
                                .setVisible(shape.visible)
                                .apply { polygonId = shape.nativeId }
                            val native = checkNotNull(layer.addPolygon(options)) {
                                "Kakao Maps could not add polygon '${shape.nativeId}'."
                            }
                            nativeShapes[shape.nativeId] = native
                        }
                    }
                }

                override fun update(shape: KakaoMapOverlayShape) {
                    when (shape.kind) {
                        KakaoMapOverlayKind.Polyline -> {
                            val native = checkNotNull(nativeShapes[shape.nativeId] as? KakaoPolyline) {
                                "Kakao Maps polyline '${shape.nativeId}' is not present."
                            }
                            native.changeStylesAndMapPoints(nextPolylineStyle(shape), mapPoints(shape))
                            native.setZOrder(shape.zIndex.toKakaoMapAndroidZOrder())
                            if (shape.visible) native.show() else native.hide()
                        }
                        KakaoMapOverlayKind.Polygon -> {
                            val native = checkNotNull(nativeShapes[shape.nativeId] as? KakaoPolygon) {
                                "Kakao Maps polygon '${shape.nativeId}' is not present."
                            }
                            native.changeStylesAndMapPoints(nextPolygonStyle(shape), mapPoints(shape))
                            native.setZOrder(shape.zIndex.toKakaoMapAndroidZOrder())
                            if (shape.visible) native.show() else native.hide()
                        }
                    }
                }

                override fun remove(nativeId: String) {
                    when (val native = nativeShapes.remove(nativeId)) {
                        is KakaoPolyline -> native.remove()
                        is KakaoPolygon -> native.remove()
                    }
                }

                override fun restore(shapes: List<KakaoMapOverlayShape>) {
                    layer.removeAll()
                    nativeShapes.clear()
                    shapes.forEach(::add)
                }
            },
        )
    }

    private fun createMarkerReconciler(map: KakaoMap): KakaoMapAndroidMarkerReconciler {
        val manager: LabelManager = checkNotNull(map.labelManager) {
            "Kakao Maps did not provide a label manager."
        }
        val layer = checkNotNull(manager.addLayer(LabelLayerOptions.from(MARKER_LAYER_ID))) {
            "Kakao Maps could not create the marker layer."
        }
        markerLayer = layer
        val labels = mutableMapOf<String, Label>()
        val styles = mutableMapOf<AndroidMarkerStyleKey, LabelStyles>()
        var styleIndex = 0

        fun stylesFor(marker: MapMarker): LabelStyles {
            val key = AndroidMarkerStyleKey(marker.icon, marker.anchor)
            return styles.getOrPut(key) {
                val styleId = "weft_marker_${styleIndex++}"
                val iconBitmap = marker.icon?.decodeAndroidBitmap()
                val style = (iconBitmap?.let { bitmap -> LabelStyle.from(bitmap) }
                    ?: LabelStyle.from(android.R.drawable.ic_menu_mylocation))
                    .setAnchorPoint(marker.anchor.x, marker.anchor.y)
                    .setTextStyles(LabelTextStyle.from(14, Color.BLACK))
                checkNotNull(manager.addLabelStyles(LabelStyles.from(styleId, style))) {
                    "Kakao Maps rejected marker style '$styleId'."
                }
            }
        }

        fun applyMarker(marker: MapMarker, label: Label) {
            label.moveTo(marker.position.toKakaoLatLng())
            label.changeStyles(stylesFor(marker))
            label.changeText(marker.toLabelText())
            label.setRank(marker.zIndex.roundToLong())
            label.setClickable(true)
            label.rotateTo((marker.rotationDegrees * PI / 180.0).toFloat())
            val scale = if (marker.selected) SELECTED_MARKER_SCALE else 1f
            label.scaleTo(scale, scale)
            if (marker.visible) label.show() else label.hide()
        }

        return KakaoMapAndroidMarkerReconciler(
            object : KakaoMapAndroidMarkerLayer {
                override fun add(marker: MapMarker) {
                    val label = checkNotNull(
                        layer.addLabel(marker.toLabelOptions(stylesFor(marker))),
                    ) { "Kakao Maps could not add marker '${marker.id}'." }
                    applyMarker(marker, label)
                    labels[marker.id] = label
                }

                override fun update(marker: MapMarker) {
                    val label = checkNotNull(labels[marker.id]) {
                        "Kakao Maps marker '${marker.id}' is not present."
                    }
                    applyMarker(marker, label)
                }

                override fun remove(markerId: String) {
                    labels.remove(markerId)?.remove()
                }

                override fun restore(markers: List<MapMarker>) {
                    layer.removeAll()
                    labels.clear()
                    markers.forEach(::add)
                }
            },
        )
    }

    private fun MapMarker.toLabelOptions(styles: LabelStyles): LabelOptions =
        LabelOptions.from(kakaoMapNativeElementId(KakaoMapNativeElementKind.Marker, id), position.toKakaoLatLng())
            .setStyles(styles)
            .setTexts(toLabelText())
            .setTransform(
                when (orientation) {
                    MapMarkerOrientation.ScreenAligned -> TransformMethod.Default
                    MapMarkerOrientation.MapAligned -> TransformMethod.Decal
                },
            )
            .setRank(zIndex.roundToLong())
            .setVisible(visible)
            .setClickable(true)
            .setTag(id)

    private fun MapMarker.toLabelText(): LabelTextBuilder = LabelTextBuilder().setTexts(
        *listOfNotNull(title, snippet, labelText, badgeText).toTypedArray(),
    )

    private fun installListeners(map: KakaoMap, onEvent: (KakaoMapNativeEvent) -> Unit) {
        map.setOnCameraMoveStartListener { nativeMap, gestureType ->
            val position = nativeMap.cameraPosition?.toWeftCameraPosition() ?: return@setOnCameraMoveStartListener
            onEvent(
                KakaoMapNativeEvent.CameraMoving(
                    position = position,
                    visibleBounds = nativeMap.toWeftVisibleBounds(),
                    source = gestureType.toChangeSource(),
                ),
            )
        }
        map.setOnCameraMoveEndListener { nativeMap, position, gestureType ->
            onEvent(
                KakaoMapNativeEvent.CameraSettled(
                    position = position.toWeftCameraPosition(),
                    visibleBounds = nativeMap.toWeftVisibleBounds(),
                    source = gestureType.toChangeSource(),
                ),
            )
        }
        map.setOnTerrainClickListener { _, position, _ ->
            onEvent(KakaoMapNativeEvent.MapTapped(position.toWeftLatLng()))
        }
        map.setOnTerrainLongClickListener { _, position, _ ->
            onEvent(KakaoMapNativeEvent.MapLongPressed(position.toWeftLatLng()))
        }
        map.setOnLabelClickListener { _, clickedLayer, label ->
            if (clickedLayer.layerId != MARKER_LAYER_ID) {
                false
            } else {
                val markerId = label.tag as? String
                if (markerId != null) {
                    onEvent(
                        KakaoMapNativeEvent.MarkerTapped(
                            run.thespot.weft.core.map.MapMarkerEvent(markerId, label.position.toWeftLatLng()),
                        ),
                    )
                }
                true
            }
        }
    }

    private fun CameraPosition.toAndroidNative(): KakaoCameraPosition = KakaoCameraPosition.from(
        target.latitude,
        target.longitude,
        zoom.roundToInt(),
        tilt.coerceIn(0f, 90f).toRadians(),
        normalizeBearing(bearing).toRadians(),
        0.0,
    )

    private fun MapCameraCommand?.toAndroidCameraUpdate(
        camera: CameraPosition?,
        map: KakaoMap,
    ): com.kakao.vectormap.camera.CameraUpdate = when (this) {
        is MapCameraCommand.FitBounds -> {
            val southwest = bounds.southwest.toKakaoLatLng()
            val northeast = bounds.northeast.toKakaoLatLng()
            CameraUpdateFactory.fitMapPoints(
                KakaoLatLngBounds(southwest, northeast),
                (paddingDp * context.resources.displayMetrics.density).roundToInt(),
            )
        }
        else -> CameraUpdateFactory.newCameraPosition(
            checkNotNull(camera) { "A camera position is required for this update." }.toAndroidNative(),
        )
    }

    private fun KakaoMap.toWeftVisibleBounds(): LatLngBounds? = runCatching {
        val viewportRect: Rect = viewport
        if (viewportRect.width() <= 0 || viewportRect.height() <= 0) return null
        val corners = listOf(
            fromScreenPoint(viewportRect.left, viewportRect.top),
            fromScreenPoint(viewportRect.right, viewportRect.top),
            fromScreenPoint(viewportRect.left, viewportRect.bottom),
            fromScreenPoint(viewportRect.right, viewportRect.bottom),
        ).mapNotNull { it?.toWeftLatLng() }
        if (corners.size != 4) return null
        LatLngBounds(
            southwest = run.thespot.weft.core.map.LatLng(
                corners.minOf { it.latitude },
                corners.minOf { it.longitude },
            ),
            northeast = run.thespot.weft.core.map.LatLng(
                corners.maxOf { it.latitude },
                corners.maxOf { it.longitude },
            ),
        )
    }.getOrNull()

    private fun com.kakao.vectormap.camera.CameraPosition.toWeftCameraPosition(): CameraPosition {
        val nativeTarget = position
        return CameraPosition(
            target = nativeTarget.toWeftLatLng(),
            zoom = zoomLevel.toFloat(),
            bearing = rotationAngle.toDegrees().toFloat(),
            tilt = tiltAngle.toDegrees().toFloat().coerceIn(0f, 90f),
        )
    }

    private fun KakaoLatLng.toWeftLatLng(): run.thespot.weft.core.map.LatLng =
        run.thespot.weft.core.map.LatLng(latitude, longitude)

    private fun GestureType.toChangeSource(): MapCameraChangeSource =
        if (this == GestureType.Unknown) MapCameraChangeSource.Programmatic else MapCameraChangeSource.Gesture

    private fun Float.toRadians(): Double = this.toDouble() * PI / 180.0

    private fun Double.toDegrees(): Double = this * 180.0 / PI

    private fun run.thespot.weft.core.map.LatLng.toKakaoLatLng(): KakaoLatLng =
        KakaoLatLng.from(latitude, longitude)

    private fun normalizeBearing(bearing: Float): Float = ((bearing % 360f) + 360f) % 360f

    private companion object {
        const val MARKER_LAYER_ID = "weft_markers"
        const val MARKER_STYLE_ID = "weft_default_marker"
        const val SHAPE_LAYER_ID = "weft_overlays"
        const val SHAPE_LAYER_Z_ORDER = 1
        const val SELECTED_MARKER_SCALE = 1.15f
    }
}

private data class AndroidMarkerStyleKey(
    val icon: MapMarkerIcon?,
    val anchor: MapMarkerAnchor,
)

private fun MapMarkerIcon.decodeAndroidBitmap(): Bitmap {
    val imageBytes = encodedBytes
    return checkNotNull(BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)) {
        "Kakao Maps could not decode a marker image. Provide PNG or JPEG bytes."
    }
}
