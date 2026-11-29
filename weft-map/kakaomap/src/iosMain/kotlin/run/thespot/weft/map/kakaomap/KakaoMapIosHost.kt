@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package run.thespot.weft.map.kakaomap

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.cValue
import kotlinx.cinterop.useContents
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGSizeMake
import platform.UIKit.UIEdgeInsetsMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.darwin.NSObject
import platform.UIKit.UIColor
import platform.UIKit.UIImage
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import androidx.compose.ui.graphics.Color as ComposeColor
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapPolygon
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapPolygonShape
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapPolygonShapeOptions
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapPolyline
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapPolylineShape
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapPolylineShapeOptions
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PerLevelPolygonStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PerLevelPolylineStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PolygonStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PolygonStyleSet
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PolylineStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PolylineStyleSet
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.ShapeLayer
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.ShapeLayerPassTypeOverlay
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.ShapeManager
import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.LatLngBounds
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.MapCameraChangeSource
import run.thespot.weft.core.map.MapCameraCommand
import run.thespot.weft.core.map.MapMarker
import run.thespot.weft.core.map.MapMarkerIcon
import run.thespot.weft.core.map.MapMarkerAnchor
import run.thespot.weft.core.map.MapMarkerOrientation
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.CameraUpdate
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.AreaRect
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.CameraAnimationOptions
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.CompetitionTypeAll
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.CompetitionUnitPoi
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.KAPhaseReal
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.KMController
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.KMViewContainer
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.KakaoMap
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.LabelLayer
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.LabelLayerOptions
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.LabelManager
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapControllerDelegateProtocol
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.KakaoMapEventDelegateProtocol
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapPoint
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MapviewInfo
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.OrderingTypeRank
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PerLevelPoiStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.Poi
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiIconStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiOptions
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiText
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiTextLineStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiTextStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiTransition
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.PoiTransformType
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MoveBy
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.MoveByNotUserAction
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.SDKInitializer
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.TextStyle
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.TransitionTypeNone
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.create
import kotlin.math.roundToInt

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class KakaoMapIosMapViewHost(
    private val container: KMViewContainer,
) : KakaoMapIosHost {
    private var controller: KMController? = null
    private var delegate: MapControllerDelegateProtocol? = null
    private var eventDelegate: KakaoMapEventDelegateProtocol? = null
    private var kakaoMap: KakaoMap? = null
    private var pendingMapInfo: MapviewInfo? = null
    private var didRequestMapView = false
    private var readyCallback: ((KakaoMapIosZoomBounds) -> Unit)? = null
    private var errorCallback: ((Throwable) -> Unit)? = null
    private var eventCallback: ((KakaoMapNativeEvent) -> Unit)? = null
    private var initialCamera: CameraPosition? = null
    private var markerLayer: LabelLayer? = null
    private var markerReconciler: KakaoMapIosMarkerReconciler? = null
    private val markerIdByNativeId = mutableMapOf<String, String>()
    private var shapeLayer: ShapeLayer? = null
    private var shapeReconciler: KakaoMapIosShapeReconciler? = null
    private var authenticated = false
    private var activationRequested = false
    private var engineActive = false

    override fun prepare(
        appKey: String,
        initialCamera: CameraPosition,
        onReady: (KakaoMapIosZoomBounds) -> Unit,
        onEvent: (KakaoMapNativeEvent) -> Unit,
        onError: (Throwable) -> Unit,
    ) {
        check(controller == null) { "Kakao Maps iOS engine was prepared more than once." }
        authenticated = false
        activationRequested = false
        engineActive = false
        readyCallback = onReady
        eventCallback = onEvent
        errorCallback = onError
        this.initialCamera = initialCamera
        try {
            KakaoMapIosSdkInitializer.initialize(appKey) { key ->
                SDKInitializer.InitSDKWithAppKey(key, KAPhaseReal)
            }
            val newController = KMController(viewContainer = container)
            val newDelegate = ControllerDelegate(appKey)
            controller = newController
            delegate = newDelegate
            newController.delegate = newDelegate
            val prepared = newController.prepareEngine()
            if (!prepared) {
                val state = safeEngineStateDescription(newController, appKey)
                throw KakaoMapException(
                    "Kakao Maps iOS engine rejected prepareEngine(). SDK state: $state",
                )
            }
        } catch (throwable: Throwable) {
            onError(throwable)
            throw throwable
        }
    }

    override fun activate() {
        checkNotNull(controller) { "Kakao Maps iOS engine is not prepared." }
        activationRequested = true
        activateEngineIfAuthenticated()
    }

    private fun activateEngineIfAuthenticated() {
        if (!authenticated || !activationRequested || engineActive) return
        checkNotNull(controller) { "Kakao Maps iOS engine is not prepared." }.activateEngine()
        engineActive = true
    }

    override fun render(camera: CameraPosition?, command: MapCameraCommand?, content: MapContent) {
        val map = checkNotNull(kakaoMap) { "Kakao Maps iOS view is not ready." }
        val markers = markerReconciler ?: createMarkerReconciler(map).also { markerReconciler = it }
        val shapes = shapeReconciler ?: createShapeReconciler(map).also { shapeReconciler = it }
        val previousMarkers = markers.snapshot
        val previousShapes = shapes.snapshot
        try {
            markers.render(content)
            shapes.render(content)
            if (camera != null || command is MapCameraCommand.FitBounds) {
                val previousMargins = if (command is MapCameraCommand.FitBounds) map.margins else null
                try {
                    if (command is MapCameraCommand.FitBounds) {
                        val padding = command.paddingDp.toDouble()
                        map.setMargins(UIEdgeInsetsMake(padding, padding, padding, padding))
                    }
                    val cameraUpdate = command.toIosCameraUpdate(camera, map)
                    if (command?.animated == true) {
                        map.animateCameraWithCameraUpdate(
                            cameraUpdate = cameraUpdate,
                            options = cValue<CameraAnimationOptions> {
                                autoElevation = false
                                consecutive = false
                                durationInMillis = command.durationMillis.toULong()
                            },
                            callback = null,
                        )
                    } else {
                        map.moveCamera(cameraUpdate, callback = null)
                    }
                } finally {
                    previousMargins?.let(map::setMargins)
                }
            }
            markers.releaseUnusedStyles(content.markers)
        } catch (failure: Throwable) {
            var markersRestored = false
            try {
                markers.restore(previousMarkers)
                markersRestored = true
            } catch (rollbackFailure: Throwable) {
                if (failure !== rollbackFailure) failure.addSuppressed(rollbackFailure)
            }
            try {
                shapes.restore(previousShapes)
            } catch (rollbackFailure: Throwable) {
                if (failure !== rollbackFailure) failure.addSuppressed(rollbackFailure)
            }
            if (markersRestored) {
                try {
                    markers.releaseUnusedStyles(previousMarkers)
                } catch (cleanupFailure: Throwable) {
                    if (failure !== cleanupFailure) failure.addSuppressed(cleanupFailure)
                }
            }
            throw failure
        }
    }

    override fun pause() {
        activationRequested = false
        if (engineActive) {
            controller?.pauseEngine()
            engineActive = false
        }
    }

    override fun reset() {
        val activeController = controller ?: return
        runKakaoMapHostTeardown(
            cleanupShapes = { shapeLayer?.clearAllShapes() },
            finishEngine = {
                activeController.delegate = null
                kakaoMap?.eventDelegate = null
                activeController.resetEngine()
            },
            clearReferences = {
                controller = null
                delegate = null
                eventDelegate = null
                kakaoMap = null
                authenticated = false
                activationRequested = false
                engineActive = false
                pendingMapInfo = null
                readyCallback = null
                errorCallback = null
                eventCallback = null
                markerLayer = null
                markerReconciler = null
                markerIdByNativeId.clear()
                shapeLayer = null
                shapeReconciler = null
            },
        )
    }

    fun onLayout() {
        updateMapViewRect()
        addPendingViewIfReady()
    }

    private fun updateMapViewRect() {
        val (width, height) = container.bounds.useContents { size.width to size.height }
        if (width <= 0.0 || height <= 0.0) return
        kakaoMap?.viewRect = CGRectMake(0.0, 0.0, width, height)
    }

    private fun createMapInfo(): MapviewInfo {
        val camera = checkNotNull(initialCamera)
        return MapviewInfo.create(
            viewName = VIEW_NAME,
            appName = "openmap",
            viewInfoName = "map",
            defaultPosition = MapPoint(
                longitude = camera.target.longitude,
                latitude = camera.target.latitude,
            ),
            defaultLevel = camera.toKakaoMapIosDefaultLevel(),
            enabled = true,
        )
    }

    private fun addPendingViewIfReady() {
        if (didRequestMapView) return
        val (width, height) = container.bounds.useContents { size.width to size.height }
        if (width <= 0.0 || height <= 0.0) return
        val mapInfo = pendingMapInfo ?: return
        val activeController = controller ?: return
        didRequestMapView = true
        activeController.addView(mapInfo)
    }

    private fun createShapeReconciler(map: KakaoMap): KakaoMapIosShapeReconciler {
        val manager: ShapeManager = checkNotNull(map.getShapeManager()) {
            "Kakao Maps iOS did not provide a shape manager."
        }
        val layer = checkNotNull(
            manager.addShapeLayerWithLayerID(
                layerID = KAKAO_MAP_IOS_SHAPE_LAYER_ID,
                zOrder = KAKAO_MAP_IOS_SHAPE_LAYER_Z_ORDER,
                passType = ShapeLayerPassTypeOverlay,
            ),
        ) { "Kakao Maps iOS could not create the overlay shape layer." }
        shapeLayer = layer
        val nativeShapes = mutableMapOf<String, Any>()
        val nativeZOrders = mutableMapOf<String, Int>()
        val polylineStyles = KakaoMapOverlayStyleRegistry("weft:polyline-style") { styleId, style ->
            val width = style.strokeWidthDp.toKakaoMapIosStrokeWidth()
            val perLevel = PerLevelPolylineStyle(
                bodyColor = style.strokeColor.toKakaoUIColor(),
                bodyWidth = width,
                strokeColor = UIColor.clearColor,
                strokeWidth = 0u,
                level = 0L,
            )
            val nativeStyle = PolylineStyle(styles = listOf(perLevel))
            val set = PolylineStyleSet(styleSetID = styleId).apply { addStyle(nativeStyle) }
            manager.addPolylineStyleSet(set)
            styleId to set
        }
        val polygonStyles = KakaoMapOverlayStyleRegistry("weft:polygon-style") { styleId, style ->
            val perLevel = PerLevelPolygonStyle(
                color = (style.fillColor ?: ComposeColor.Transparent).toKakaoUIColor(),
                strokeWidth = style.strokeWidthDp.toKakaoMapIosStrokeWidth(),
                strokeColor = style.strokeColor.toKakaoUIColor(),
                level = 0L,
            )
            val nativeStyle = PolygonStyle(styles = listOf(perLevel))
            val set = PolygonStyleSet(styleSetID = styleId).apply { addStyle(nativeStyle) }
            manager.addPolygonStyleSet(set)
            styleId to set
        }

        fun nextPolylineStyle(shape: KakaoMapOverlayShape): Pair<String, PolylineStyleSet> =
            polylineStyles.getOrCreate(shape)

        fun nextPolygonStyle(shape: KakaoMapOverlayShape): Pair<String, PolygonStyleSet> =
            polygonStyles.getOrCreate(shape)

        fun lines(shape: KakaoMapOverlayShape): List<MapPolyline> = listOf(
            MapPolyline(
                line = shape.points.map { MapPoint(longitude = it.longitude, latitude = it.latitude) },
                styleIndex = 0u,
            ),
        )

        fun polygons(shape: KakaoMapOverlayShape): List<MapPolygon> = listOf(
            MapPolygon(
                exteriorRing = shape.points.map { MapPoint(longitude = it.longitude, latitude = it.latitude) },
                holes = null,
                styleIndex = 0u,
            ),
        )

        fun updateVisibility(shape: Any, visible: Boolean) {
            when (shape) {
                is MapPolylineShape -> if (visible) shape.show() else shape.hide()
                is MapPolygonShape -> if (visible) shape.show() else shape.hide()
            }
        }

        return KakaoMapIosShapeReconciler(
            object : KakaoMapIosShapeLayer {
                override fun add(shape: KakaoMapOverlayShape) {
                    when (shape.kind) {
                        KakaoMapOverlayKind.Polyline -> {
                            val (styleId, _) = nextPolylineStyle(shape)
                            val options = MapPolylineShapeOptions(
                                shapeID = shape.nativeId,
                                styleID = styleId,
                                zOrder = shape.zIndex.toKakaoMapIosZOrder().toLong(),
                            ).also { it.polylines = lines(shape) }
                            val native = checkNotNull(
                                layer.addMapPolylineShape(shapeOptions = options, callback = null),
                            ) { "Kakao Maps iOS could not add polyline '${shape.nativeId}'." }
                            nativeShapes[shape.nativeId] = native
                            nativeZOrders[shape.nativeId] = shape.zIndex.toKakaoMapIosZOrder()
                            updateVisibility(native, shape.visible)
                        }
                        KakaoMapOverlayKind.Polygon -> {
                            val (styleId, _) = nextPolygonStyle(shape)
                            val options = MapPolygonShapeOptions(
                                shapeID = shape.nativeId,
                                styleID = styleId,
                                zOrder = shape.zIndex.toKakaoMapIosZOrder().toLong(),
                            ).also { it.polygons = polygons(shape) }
                            val native = checkNotNull(
                                layer.addMapPolygonShape(shapeOptions = options, callback = null),
                            ) { "Kakao Maps iOS could not add polygon '${shape.nativeId}'." }
                            nativeShapes[shape.nativeId] = native
                            nativeZOrders[shape.nativeId] = shape.zIndex.toKakaoMapIosZOrder()
                            updateVisibility(native, shape.visible)
                        }
                    }
                }

                override fun update(shape: KakaoMapOverlayShape) {
                    val nextZOrder = shape.zIndex.toKakaoMapIosZOrder()
                    if (nativeZOrders[shape.nativeId] != nextZOrder) {
                        remove(shape.nativeId)
                        add(shape)
                        return
                    }
                    when (shape.kind) {
                        KakaoMapOverlayKind.Polyline -> {
                            val native = checkNotNull(nativeShapes[shape.nativeId] as? MapPolylineShape) {
                                "Kakao Maps iOS polyline '${shape.nativeId}' is not present."
                            }
                            val (styleId, _) = nextPolylineStyle(shape)
                            native.changeStyleAndDataWithStyleID(styleID = styleId, lines = lines(shape))
                            updateVisibility(native, shape.visible)
                        }
                        KakaoMapOverlayKind.Polygon -> {
                            val native = checkNotNull(nativeShapes[shape.nativeId] as? MapPolygonShape) {
                                "Kakao Maps iOS polygon '${shape.nativeId}' is not present."
                            }
                            val (styleId, _) = nextPolygonStyle(shape)
                            native.changeStyleAndDataWithStyleID(styleID = styleId, polygons = polygons(shape))
                            updateVisibility(native, shape.visible)
                        }
                    }
                }

                override fun remove(nativeId: String) {
                    nativeZOrders.remove(nativeId)
                    when (nativeShapes.remove(nativeId)) {
                        is MapPolylineShape -> layer.removeMapPolylineShapeWithShapeID(
                            shapeID = nativeId,
                            callback = null,
                        )
                        is MapPolygonShape -> layer.removeMapPolygonShapeWithShapeID(
                            shapeID = nativeId,
                            callback = null,
                        )
                    }
                }

                override fun restore(shapes: List<KakaoMapOverlayShape>) {
                    layer.clearAllShapes()
                    nativeShapes.clear()
                    nativeZOrders.clear()
                    shapes.forEach(::add)
                }
            },
        )
    }

    private fun ComposeColor.toKakaoUIColor(): UIColor = toKakaoMapIosOverlayColor().let { rgba ->
        UIColor(red = rgba.red, green = rgba.green, blue = rgba.blue, alpha = rgba.alpha)
    }

    private fun createMarkerReconciler(map: KakaoMap): KakaoMapIosMarkerReconciler {
        val manager: LabelManager = checkNotNull(map.getLabelManager()) {
            "Kakao Maps iOS did not provide a label manager."
        }
        var nextStyleId = 0
        val poiTextStyle = PoiTextStyle(
            transition = cValue<PoiTransition> {
                entrance = TransitionTypeNone
                exit = TransitionTypeNone
            },
            enableEntranceTransition = false,
            enableExitTransition = false,
            textLineStyles = List(4) {
                PoiTextLineStyle().apply {
                    textStyle = TextStyle(fontSize = 14u, fontColor = UIColor.blackColor)
                }
            },
        )
        val layer = checkNotNull(
            manager.addLabelLayerWithOption(
                LabelLayerOptions(
                    layerID = KAKAO_MAP_IOS_LAYER_ID,
                    competitionType = CompetitionTypeAll,
                    competitionUnit = CompetitionUnitPoi,
                    orderType = OrderingTypeRank,
                    zOrder = 0,
                ),
            ),
        ) { "Kakao Maps iOS could not create its marker layer." }
        markerLayer = layer
        val styles = KakaoMapRetainedResourceRegistry<IosMarkerStyleKey, String>(
            create = { key ->
                val styleId = "weft_marker_style_${nextStyleId++}"
                val image = key.icon?.decodeIosImage()?.let { icon ->
                    if (key.selected) icon.scaled(SELECTED_MARKER_SCALE) else icon
                }
                val iconStyle = PoiIconStyle(
                    symbol = image,
                    anchorPoint = CGPointMake(key.anchor.x.toDouble(), key.anchor.y.toDouble()),
                    transition = cValue<PoiTransition> {
                        entrance = TransitionTypeNone
                        exit = TransitionTypeNone
                    },
                    enableEntranceTransition = false,
                    enableExitTransition = false,
                    badges = null,
                )
                manager.addPoiStyle(
                    PoiStyle(
                        styleID = styleId,
                        styles = listOf(
                            PerLevelPoiStyle(
                                iconStyle = iconStyle,
                                textStyle = poiTextStyle,
                                padding = 0f,
                                level = 0L,
                            ),
                        ),
                    ),
                )
                styleId
            },
            release = { styleId -> manager.removePoiStyle(styleId) },
        )
        return KakaoMapIosMarkerReconciler(
            object : KakaoMapIosMarkerLayer {
                private val pois = mutableMapOf<String, Poi>()
                private val styleKeysByMarkerId = mutableMapOf<String, IosMarkerStyleKey>()
                private val pendingRemovalStyleReferences = mutableMapOf<IosMarkerStyleKey, Int>()
                private var committedStyleKeys = emptySet<IosMarkerStyleKey>()
                override val styleId: String = KAKAO_MAP_IOS_STYLE_ID
                override val layerId: String = KAKAO_MAP_IOS_LAYER_ID

                private fun styleId(marker: MapMarker): String {
                    return styles.getOrCreate(marker.toStyleKey())
                }

                private fun pruneUnusedStyles() {
                    styles.retainOnly(committedStyleKeys + pendingRemovalStyleReferences.keys)
                }

                override fun releaseUnusedStyles(markers: List<MapMarker>) {
                    committedStyleKeys = markers.mapTo(mutableSetOf()) { it.toStyleKey() }
                    pruneUnusedStyles()
                }

                private fun MapMarker.toTexts(): List<PoiText> = listOfNotNull(
                    title,
                    snippet,
                    labelText,
                    badgeText,
                ).mapIndexed { index, text -> PoiText(text = text, styleIndex = index.toULong()) }

                private fun MapMarker.toOptions(): PoiOptions {
                    val nativeId = kakaoMapNativeElementId(KakaoMapNativeElementKind.Marker, id)
                    return PoiOptions(styleID = styleId(this), poiID = nativeId).apply {
                        transformType = when (orientation) {
                            MapMarkerOrientation.ScreenAligned -> PoiTransformType.PoiTransformTypeDefault
                            MapMarkerOrientation.MapAligned -> PoiTransformType.PoiTransformTypeAbsoluteRotation
                        }
                        rank = zIndex.toKakaoMapIosZOrder().toLong()
                        clickable = true
                        toTexts().forEach(::addText)
                    }
                }

                private fun applyMarker(marker: MapMarker, poi: Poi) {
                    poi.position = marker.position.toKakaoMapPoint()
                    poi.orientation = marker.rotationDegrees.toRadians()
                    poi.rank = marker.zIndex.toKakaoMapIosZOrder().toLong()
                    poi.clickable = true
                    poi.changeTextAndStyleWithTexts(
                        texts = marker.toTexts(),
                        styleID = styleId(marker),
                        enableTransition = false,
                    )
                    styleKeysByMarkerId[marker.id] = marker.toStyleKey()
                    if (marker.visible) poi.show() else poi.hide()
                }

                override fun add(marker: MapMarker) {
                    val nativeId = kakaoMapNativeElementId(KakaoMapNativeElementKind.Marker, marker.id)
                    val poi = checkNotNull(
                        layer.addPoiWithOption(
                            option = marker.toOptions(),
                            at = marker.position.toKakaoMapPoint(),
                            callback = null,
                        ),
                    ) {
                        "Kakao Maps iOS could not add marker '${marker.id}'."
                    }
                    pois[marker.id] = poi
                    markerIdByNativeId[nativeId] = marker.id
                    styleKeysByMarkerId[marker.id] = marker.toStyleKey()
                    applyMarker(marker, poi)
                }

                override fun update(marker: MapMarker) {
                    val poi = checkNotNull(pois[marker.id]) {
                        "Kakao Maps iOS marker '${marker.id}' is not present."
                    }
                    applyMarker(marker, poi)
                }

                override fun remove(markerId: String) {
                    val nativeId = kakaoMapNativeElementId(KakaoMapNativeElementKind.Marker, markerId)
                    val removedStyleKey = styleKeysByMarkerId.remove(markerId)
                    if (removedStyleKey != null) {
                        pendingRemovalStyleReferences[removedStyleKey] =
                            (pendingRemovalStyleReferences[removedStyleKey] ?: 0) + 1
                    }
                    var removalReferenceReleased = removedStyleKey == null
                    fun releasePendingStyleReference() {
                        if (removedStyleKey != null && !removalReferenceReleased) {
                            val remainingReferences = pendingRemovalStyleReferences[removedStyleKey] ?: 0
                            if (remainingReferences <= 1) {
                                pendingRemovalStyleReferences.remove(removedStyleKey)
                            } else {
                                pendingRemovalStyleReferences[removedStyleKey] = remainingReferences - 1
                            }
                            removalReferenceReleased = true
                        }
                        pruneUnusedStyles()
                    }
                    try {
                        layer.removePoiWithPoiID(
                            poiID = nativeId,
                            callback = {
                                dispatchToMainThread(::releasePendingStyleReference)
                            },
                        )
                    } catch (failure: Throwable) {
                        dispatchToMainThread(::releasePendingStyleReference)
                        throw failure
                    }
                    pois.remove(markerId)
                    markerIdByNativeId.remove(nativeId)
                }

                override fun restore(markers: List<MapMarker>) {
                    layer.clearAllItems()
                    pois.clear()
                    styleKeysByMarkerId.clear()
                    markerIdByNativeId.clear()
                    markers.forEach(::add)
                }
            },
        )
    }

    private inner class ControllerDelegate(
        private val appKey: String,
    ) : NSObject(), MapControllerDelegateProtocol {
        override fun authenticationSucceeded() {
            authenticated = true
            activateEngineIfAuthenticated()
        }

        override fun addViews() {
            pendingMapInfo = createMapInfo()
            addPendingViewIfReady()
        }

        override fun addViewSucceeded(viewName: String, viewInfoName: String) {
            if (viewName != VIEW_NAME || viewInfoName != "map") return
            val map = controller?.getView(viewName) as? KakaoMap ?: run {
                errorCallback?.invoke(KakaoMapException("Kakao Maps iOS addView succeeded without a map instance."))
                return
            }
            kakaoMap = map
            val mapEvents = MapEventDelegate()
            eventDelegate = mapEvents
            map.eventDelegate = mapEvents
            updateMapViewRect()
            pendingMapInfo = null
            dispatchToMainThread {
                readyCallback?.invoke(
                    KakaoMapIosZoomBounds(min = map.minLevel.toInt(), max = map.maxLevel.toInt()),
                )
            }
        }

        override fun addViewFailed(viewName: String, viewInfoName: String) {
            if (viewName != VIEW_NAME || viewInfoName != "map") return
            errorCallback?.invoke(KakaoMapException("Kakao Maps iOS addViewFailed for '$viewName/$viewInfoName'."))
        }

        override fun authenticationFailed(errorCode: Long, desc: String) {
            authenticated = false
            engineActive = false
            val safeDescription = redactKakaoMapSdkText(desc, appKey).take(500)
            errorCallback?.invoke(
                KakaoMapException("Kakao Maps iOS authenticationFailed ($errorCode): $safeDescription"),
            )
        }
    }

    private inner class MapEventDelegate : NSObject(), KakaoMapEventDelegateProtocol {
        override fun cameraWillMoveWithKakaoMap(kakaoMap: KakaoMap, by: MoveBy) {
            kakaoMap.toCameraEvent(by, moving = true)?.let { eventCallback?.invoke(it) }
        }

        override fun cameraDidStoppedWithKakaoMap(kakaoMap: KakaoMap, by: MoveBy) {
            kakaoMap.toCameraEvent(by, moving = false)?.let { eventCallback?.invoke(it) }
        }

        override fun terrainDidTappedWithKakaoMap(kakaoMap: KakaoMap, position: MapPoint) {
            eventCallback?.invoke(KakaoMapNativeEvent.MapTapped(position.toWeftLatLng()))
        }

        override fun terrainDidLongPressedWithKakaoMap(kakaoMap: KakaoMap, position: MapPoint) {
            eventCallback?.invoke(KakaoMapNativeEvent.MapLongPressed(position.toWeftLatLng()))
        }

        override fun poiDidTappedWithKakaoMap(kakaoMap: KakaoMap, layerID: String, poiID: String, position: MapPoint) {
            if (layerID != KAKAO_MAP_IOS_LAYER_ID) return
            val markerId = markerIdByNativeId[poiID] ?: return
            eventCallback?.invoke(
                KakaoMapNativeEvent.MarkerTapped(
                    run.thespot.weft.core.map.MapMarkerEvent(markerId, position.toWeftLatLng()),
                ),
            )
        }
    }

    private companion object {
        const val VIEW_NAME = "weft_kakao_map"
        const val KAKAO_MAP_IOS_SHAPE_LAYER_ID = "weft_overlays"
        const val KAKAO_MAP_IOS_SHAPE_LAYER_Z_ORDER = 1L
        const val SELECTED_MARKER_SCALE = 1.15
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun safeEngineStateDescription(controller: KMController, appKey: String): String =
    runCatching {
        redactKakaoMapSdkText(controller.getStateDescMessage(), appKey)
            .take(1_000)
            .ifBlank { "unavailable" }
    }.getOrElse { "unavailable" }

private fun redactKakaoMapSdkText(message: String, appKey: String): String {
    var safeMessage = message
    if (appKey.isNotEmpty()) safeMessage = safeMessage.replace(appKey, "[redacted]")
    val trimmedAppKey = appKey.trim()
    if (trimmedAppKey.isNotEmpty()) safeMessage = safeMessage.replace(trimmedAppKey, "[redacted]")
    return Regex(
        "(?i)((?:native\\s+app\\s+key|app[-_ ]?key|api[-_ ]?key)\\s*[:=]\\s*)[^,\\s;]+",
    ).replace(safeMessage) { match -> "${match.groupValues[1]}[redacted]" }
}

@OptIn(ExperimentalForeignApi::class)
private fun run.thespot.weft.core.map.LatLng.toKakaoMapPoint(): MapPoint =
    MapPoint(longitude = longitude, latitude = latitude)

private fun MapPoint.toWeftLatLng(): run.thespot.weft.core.map.LatLng {
    val coordinate = wgsCoord
    val (latitude, longitude) = coordinate.useContents { latitude to longitude }
    return run.thespot.weft.core.map.LatLng(latitude = latitude, longitude = longitude)
}

private fun KakaoMap.toCameraEvent(by: MoveBy, moving: Boolean): KakaoMapNativeEvent? = runCatching {
    val (width, height) = viewRect.useContents { size.width to size.height }
    if (width <= 0.0 || height <= 0.0) return null
    val position = CameraPosition(
        target = getPosition(CGPointMake(width / 2.0, height / 2.0)).toWeftLatLng(),
        zoom = zoomLevel.toFloat(),
        bearing = (rotationAngle * 180.0 / kotlin.math.PI).toFloat(),
        tilt = (tiltAngle * 180.0 / kotlin.math.PI).toFloat().coerceIn(0f, 90f),
    )
    val corners = listOf(
        getPosition(CGPointMake(0.0, 0.0)),
        getPosition(CGPointMake(width, 0.0)),
        getPosition(CGPointMake(0.0, height)),
        getPosition(CGPointMake(width, height)),
    ).map { it.toWeftLatLng() }
    val visibleBounds = LatLngBounds(
        southwest = run.thespot.weft.core.map.LatLng(
            latitude = corners.minOf { it.latitude },
            longitude = corners.minOf { it.longitude },
        ),
        northeast = run.thespot.weft.core.map.LatLng(
            latitude = corners.maxOf { it.latitude },
            longitude = corners.maxOf { it.longitude },
        ),
    )
    val source = if (by == MoveByNotUserAction) {
        MapCameraChangeSource.Programmatic
    } else {
        MapCameraChangeSource.Gesture
    }
    if (moving) {
        KakaoMapNativeEvent.CameraMoving(position, visibleBounds, source)
    } else {
        KakaoMapNativeEvent.CameraSettled(position, visibleBounds, source)
    }
}.getOrNull()

private data class IosMarkerStyleKey(
    val icon: MapMarkerIcon?,
    val anchor: MapMarkerAnchor,
    val selected: Boolean,
)

private fun MapMarker.toStyleKey(): IosMarkerStyleKey = IosMarkerStyleKey(icon, anchor, selected)

private fun MapMarkerIcon.decodeIosImage(): UIImage {
    val imageBytes = encodedBytes
    val data = imageBytes.usePinned { bytes ->
        NSData.create(bytes = bytes.addressOf(0), length = imageBytes.size.toULong())
    }
    return checkNotNull(UIImage(data = data)) {
        "Kakao Maps could not decode a marker image. Provide PNG or JPEG bytes."
    }
}

private fun UIImage.scaled(scale: Double): UIImage {
    val (width, height) = size.useContents { width * scale to height * scale }
    UIGraphicsBeginImageContextWithOptions(CGSizeMake(width, height), false, 0.0)
    return try {
        drawInRect(CGRectMake(0.0, 0.0, width, height))
        checkNotNull(UIGraphicsGetImageFromCurrentImageContext()) {
            "Kakao Maps could not resize a selected marker image."
        }
    } finally {
        UIGraphicsEndImageContext()
    }
}

private fun Float.toRadians(): Double = this.toDouble() * kotlin.math.PI / 180.0

@OptIn(ExperimentalForeignApi::class)
private fun CameraPosition.toIosCameraUpdate(map: KakaoMap): CameraUpdate = CameraUpdate.makeWithTarget(
    target = MapPoint(longitude = target.longitude, latitude = target.latitude),
    zoomLevel = zoom.roundToInt().toLong(),
    rotation = (((bearing % 360f) + 360f) % 360f).toRadians(),
    tilt = tilt.coerceIn(0f, 90f).toRadians(),
    mapView = map,
)

private fun MapCameraCommand?.toIosCameraUpdate(camera: CameraPosition?, map: KakaoMap): CameraUpdate = when (this) {
    is MapCameraCommand.FitBounds -> {
        CameraUpdate.makeWithArea(
            area = AreaRect(
                southWest = MapPoint(
                    longitude = bounds.southwest.longitude,
                    latitude = bounds.southwest.latitude,
                ),
                northEast = MapPoint(
                    longitude = bounds.northeast.longitude,
                    latitude = bounds.northeast.latitude,
                ),
            ),
            levelLimit = -1,
        )
    }
    else -> checkNotNull(camera) { "A camera position is required for this update." }.toIosCameraUpdate(map)
}
