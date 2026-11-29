package run.thespot.weft.core.map

import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf

/**
 * A geographic coordinate in decimal degrees.
 */
public data class LatLng(
    public val latitude: Double,
    public val longitude: Double,
) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0) {
            "latitude must be finite and between -90 and 90"
        }
        require(longitude.isFinite() && longitude in -180.0..180.0) {
            "longitude must be finite and between -180 and 180"
        }
    }
}

/**
 * The camera position rendered by a map provider.
 */
public data class CameraPosition(
    public val target: LatLng,
    public val zoom: Float = 15f,
    public val bearing: Float = 0f,
    public val tilt: Float = 0f,
) {
    init {
        require(zoom.isFinite() && zoom >= 0f) {
            "zoom must be finite and non-negative"
        }
        require(bearing.isFinite()) {
            "bearing must be finite"
        }
        require(tilt.isFinite() && tilt in 0f..90f) {
            "tilt must be finite and between 0 and 90"
        }
    }
}

/** The southwest and northeast corners of a geographic rectangle. */
public data class LatLngBounds(
    public val southwest: LatLng,
    public val northeast: LatLng,
) {
    init {
        require(southwest.latitude <= northeast.latitude) {
            "southwest latitude must not exceed northeast latitude"
        }
    }
}

/** How a marker image should respond when the map camera rotates. */
public enum class MapMarkerOrientation {
    /** Keep the marker upright on screen as the camera rotates. */
    ScreenAligned,

    /** Rotate the marker with the map. */
    MapAligned,
}

/** Normalized image anchor point; (0, 0) is the top-left and (1, 1) the bottom-right. */
public data class MapMarkerAnchor(
    public val x: Float = 0.5f,
    public val y: Float = 1f,
) {
    init {
        require(x.isFinite() && x in 0f..1f) { "marker anchor x must be between 0 and 1" }
        require(y.isFinite() && y in 0f..1f) { "marker anchor y must be between 0 and 1" }
    }

    public companion object {
        public val Center: MapMarkerAnchor = MapMarkerAnchor(0.5f, 0.5f)
        public val BottomCenter: MapMarkerAnchor = MapMarkerAnchor(0.5f, 1f)
    }
}

/** Encoded PNG or JPEG bytes for a provider-neutral marker icon. */
public class MapMarkerIcon(encodedBytes: ByteArray) {
    private val bytes: ByteArray = encodedBytes.copyOf()

    /** Returns a copy so callers cannot mutate an image after it is part of a map snapshot. */
    public val encodedBytes: ByteArray
        get() = bytes.copyOf()

    init {
        require(bytes.isNotEmpty()) { "marker icon bytes must not be empty" }
    }

    override fun equals(other: Any?): Boolean = other is MapMarkerIcon && bytes.contentEquals(other.bytes)

    override fun hashCode(): Int = bytes.contentHashCode()

    override fun toString(): String = "MapMarkerIcon(byteCount=${bytes.size})"
}

/**
 * A marker in a provider-neutral map content snapshot.
 */
public data class MapMarker(
    public val id: String,
    public val position: LatLng,
    public val title: String? = null,
    public val snippet: String? = null,
    public val icon: MapMarkerIcon? = null,
    public val anchor: MapMarkerAnchor = MapMarkerAnchor.BottomCenter,
    public val rotationDegrees: Float = 0f,
    public val orientation: MapMarkerOrientation = MapMarkerOrientation.ScreenAligned,
    public val zIndex: Float = 0f,
    public val visible: Boolean = true,
    public val selected: Boolean = false,
    public val labelText: String? = null,
    public val badgeText: String? = null,
) {
    init {
        require(id.isNotBlank()) {
            "marker id must not be blank"
        }
        require(rotationDegrees.isFinite()) { "marker rotationDegrees must be finite" }
        require(zIndex.isFinite()) { "marker zIndex must be finite" }
    }
}

/** A provider-neutral geographic line in a map content snapshot. */
public class MapPolyline(
    public val id: String,
    points: List<LatLng>,
    public val color: Color = Color(0xFF0B57D0),
    public val widthDp: Float = 6f,
    public val zIndex: Float = 0f,
    public val visible: Boolean = true,
) {
    /** Defensive copy so a caller cannot mutate geometry after constructing a snapshot. */
    public val points: List<LatLng> = points.toList()

    init {
        require(id.isNotBlank()) { "polyline id must not be blank" }
        require(this.points.size >= 2) { "polyline must have at least two points" }
        require(widthDp.isFinite() && widthDp >= 0f) { "polyline width must be finite and non-negative" }
        require(zIndex.isFinite()) { "polyline zIndex must be finite" }
    }

    public fun copy(
        id: String = this.id,
        points: List<LatLng> = this.points,
        color: Color = this.color,
        widthDp: Float = this.widthDp,
        zIndex: Float = this.zIndex,
        visible: Boolean = this.visible,
    ): MapPolyline = MapPolyline(id, points, color, widthDp, zIndex, visible)

    override fun equals(other: Any?): Boolean = other is MapPolyline &&
        id == other.id && points == other.points && color == other.color &&
        widthDp == other.widthDp && zIndex == other.zIndex && visible == other.visible

    override fun hashCode(): Int =
        (((((id.hashCode() * 31 + points.hashCode()) * 31 + color.hashCode()) * 31 + widthDp.hashCode()) * 31 +
            zIndex.hashCode()) * 31 + visible.hashCode())

    override fun toString(): String =
        "MapPolyline(id=$id, points=$points, color=$color, widthDp=$widthDp, zIndex=$zIndex, visible=$visible)"
}

/** A provider-neutral filled polygon in a map content snapshot. */
public class MapPolygon(
    public val id: String,
    points: List<LatLng>,
    public val fillColor: Color = Color(0x1F3366FF),
    public val strokeColor: Color = Color(0x803366FF),
    public val strokeWidthDp: Float = 2f,
    public val zIndex: Float = 0f,
    public val visible: Boolean = true,
) {
    /** Defensive copy so a caller cannot mutate geometry after constructing a snapshot. */
    public val points: List<LatLng> = points.toList()

    init {
        require(id.isNotBlank()) { "polygon id must not be blank" }
        require(this.points.size >= 3) { "polygon must have at least three points" }
        require(strokeWidthDp.isFinite() && strokeWidthDp >= 0f) {
            "polygon strokeWidthDp must be finite and non-negative"
        }
        require(zIndex.isFinite()) { "polygon zIndex must be finite" }
    }

    public fun copy(
        id: String = this.id,
        points: List<LatLng> = this.points,
        fillColor: Color = this.fillColor,
        strokeColor: Color = this.strokeColor,
        strokeWidthDp: Float = this.strokeWidthDp,
        zIndex: Float = this.zIndex,
        visible: Boolean = this.visible,
    ): MapPolygon = MapPolygon(id, points, fillColor, strokeColor, strokeWidthDp, zIndex, visible)

    override fun equals(other: Any?): Boolean = other is MapPolygon &&
        id == other.id && points == other.points && fillColor == other.fillColor &&
        strokeColor == other.strokeColor && strokeWidthDp == other.strokeWidthDp &&
        zIndex == other.zIndex && visible == other.visible

    override fun hashCode(): Int =
        ((((((id.hashCode() * 31 + points.hashCode()) * 31 + fillColor.hashCode()) * 31 +
            strokeColor.hashCode()) * 31 + strokeWidthDp.hashCode()) * 31 + zIndex.hashCode()) * 31 + visible.hashCode())

    override fun toString(): String =
        "MapPolygon(id=$id, points=$points, fillColor=$fillColor, strokeColor=$strokeColor, " +
            "strokeWidthDp=$strokeWidthDp, zIndex=$zIndex, visible=$visible)"
}

/** A provider-neutral geographic circle in a map content snapshot. */
public class MapCircle(
    public val id: String,
    public val center: LatLng,
    public val radiusMeters: Double,
    public val fillColor: Color = Color(0x1F3366FF),
    public val strokeColor: Color = Color(0x803366FF),
    public val strokeWidthDp: Float = 2f,
    public val zIndex: Float = 0f,
    public val visible: Boolean = true,
) {
    init {
        require(id.isNotBlank()) { "circle id must not be blank" }
        require(radiusMeters.isFinite() && radiusMeters > 0.0) {
            "circle radiusMeters must be finite and positive"
        }
        require(strokeWidthDp.isFinite() && strokeWidthDp >= 0f) {
            "circle strokeWidthDp must be finite and non-negative"
        }
        require(zIndex.isFinite()) { "circle zIndex must be finite" }
    }

    public fun copy(
        id: String = this.id,
        center: LatLng = this.center,
        radiusMeters: Double = this.radiusMeters,
        fillColor: Color = this.fillColor,
        strokeColor: Color = this.strokeColor,
        strokeWidthDp: Float = this.strokeWidthDp,
        zIndex: Float = this.zIndex,
        visible: Boolean = this.visible,
    ): MapCircle = MapCircle(id, center, radiusMeters, fillColor, strokeColor, strokeWidthDp, zIndex, visible)

    override fun equals(other: Any?): Boolean = other is MapCircle &&
        id == other.id && center == other.center && radiusMeters == other.radiusMeters &&
        fillColor == other.fillColor && strokeColor == other.strokeColor &&
        strokeWidthDp == other.strokeWidthDp && zIndex == other.zIndex && visible == other.visible

    override fun hashCode(): Int =
        (((((((id.hashCode() * 31 + center.hashCode()) * 31 + radiusMeters.hashCode()) * 31 +
            fillColor.hashCode()) * 31 + strokeColor.hashCode()) * 31 + strokeWidthDp.hashCode()) * 31 +
            zIndex.hashCode()) * 31 + visible.hashCode())

    override fun toString(): String =
        "MapCircle(id=$id, center=$center, radiusMeters=$radiusMeters, fillColor=$fillColor, " +
            "strokeColor=$strokeColor, strokeWidthDp=$strokeWidthDp, zIndex=$zIndex, visible=$visible)"
}

/** The origin of a camera state notification. */
public enum class MapCameraChangeSource {
    Gesture,
    Programmatic,
}

/** A provider-neutral camera snapshot emitted while the camera moves and when it settles. */
public data class MapCameraSnapshot(
    public val position: CameraPosition,
    public val visibleBounds: LatLngBounds?,
    public val isMoving: Boolean,
    public val source: MapCameraChangeSource,
)

/** A single camera request issued by an app through [WeftMapState]. */
public sealed interface MapCameraCommand {
    public val id: Long
    public val animated: Boolean
    public val durationMillis: Int

    public data class Move(
        override val id: Long,
        public val position: CameraPosition,
        override val animated: Boolean,
        override val durationMillis: Int,
    ) : MapCameraCommand

    public data class FitBounds(
        override val id: Long,
        public val bounds: LatLngBounds,
        public val paddingDp: Float,
        override val animated: Boolean,
        override val durationMillis: Int,
    ) : MapCameraCommand
}

/**
 * Remember this state for the lifetime of a map. It stores the latest native camera snapshot and
 * provides commands that move the camera without putting follow/location policy in a provider.
 */
@Stable
public class WeftMapState(
    cameraPosition: CameraPosition,
) {
    /** Camera position used when a provider surface is first created. */
    public val initialCameraPosition: CameraPosition = cameraPosition

    private val positionState = mutableStateOf(cameraPosition)
    private val boundsState = mutableStateOf<LatLngBounds?>(null)
    private val movingState = mutableStateOf(false)
    private val sourceState = mutableStateOf(MapCameraChangeSource.Programmatic)
    private val commandState = mutableStateOf<MapCameraCommand?>(null)
    private var nextCommandId = 0L

    /** Latest camera target, zoom, bearing, and tilt reported by the provider. */
    public val cameraPosition: CameraPosition
        get() = positionState.value

    /** Latest visible geographic bounds reported by the provider, when available. */
    public val visibleBounds: LatLngBounds?
        get() = boundsState.value

    /** Whether a native camera gesture or animation is currently in progress. */
    public val isCameraMoving: Boolean
        get() = movingState.value

    /** Whether the latest camera event came from a user gesture or an app command. */
    public val cameraChangeSource: MapCameraChangeSource
        get() = sourceState.value

    /** Latest camera command, consumed by the installed provider. */
    public val cameraCommand: MapCameraCommand?
        get() = commandState.value

    /**
     * Acknowledge [commandId] after a provider successfully applies that camera command.
     *
     * The acknowledgement is ignored when a newer command has replaced it.
     */
    public fun acknowledgeCameraCommand(commandId: Long): Unit {
        if (commandState.value?.id == commandId) commandState.value = null
    }

    /** Move the camera immediately to [position]. */
    public fun moveCamera(position: CameraPosition): Unit = issueMove(position, animated = false, durationMillis = 0)

    /** Animate the camera to [position]. */
    public fun animateCamera(position: CameraPosition, durationMillis: Int = DEFAULT_CAMERA_ANIMATION_MILLIS): Unit {
        require(durationMillis >= 0) { "durationMillis must be non-negative" }
        issueMove(position, animated = true, durationMillis = durationMillis)
    }

    /** Fit [bounds] into the map viewport with optional edge padding. */
    public fun fitBounds(
        bounds: LatLngBounds,
        paddingDp: Float = DEFAULT_CAMERA_PADDING_DP,
        animated: Boolean = true,
        durationMillis: Int = DEFAULT_CAMERA_ANIMATION_MILLIS,
    ): Unit {
        require(paddingDp.isFinite() && paddingDp >= 0f) { "paddingDp must be finite and non-negative" }
        require(durationMillis >= 0) { "durationMillis must be non-negative" }
        commandState.value = MapCameraCommand.FitBounds(
            id = nextId(),
            bounds = bounds,
            paddingDp = paddingDp,
            animated = animated,
            durationMillis = durationMillis,
        )
    }

    /** Set the zoom while preserving the latest target, bearing, and tilt. */
    public fun zoomTo(zoom: Float, animated: Boolean = true): Unit {
        require(zoom.isFinite() && zoom >= 0f) { "zoom must be finite and non-negative" }
        issueMove(cameraPosition.copy(zoom = zoom), animated, if (animated) DEFAULT_CAMERA_ANIMATION_MILLIS else 0)
    }

    /** Change zoom while preserving the latest target, bearing, and tilt. */
    public fun zoomBy(delta: Float, animated: Boolean = true): Unit {
        require(delta.isFinite()) { "zoom delta must be finite" }
        zoomTo((cameraPosition.zoom + delta).coerceAtLeast(0f), animated)
    }

    /** Zoom in by one provider level. */
    public fun zoomIn(animated: Boolean = true): Unit = zoomBy(1f, animated)

    /** Zoom out by one provider level. */
    public fun zoomOut(animated: Boolean = true): Unit = zoomBy(-1f, animated)

    internal fun updateFromProvider(snapshot: MapCameraSnapshot) {
        positionState.value = snapshot.position
        boundsState.value = snapshot.visibleBounds
        movingState.value = snapshot.isMoving
        sourceState.value = snapshot.source
    }

    private fun issueMove(position: CameraPosition, animated: Boolean, durationMillis: Int) {
        commandState.value = MapCameraCommand.Move(
            id = nextId(),
            position = position,
            animated = animated,
            durationMillis = durationMillis,
        )
    }

    private fun nextId(): Long {
        nextCommandId += 1L
        return nextCommandId
    }

    private companion object {
        const val DEFAULT_CAMERA_ANIMATION_MILLIS = 500
        const val DEFAULT_CAMERA_PADDING_DP = 32f
    }
}

/**
 * Immutable marker content materialized from a map child composition.
 *
 * The constructor is internal because provider modules receive instances from
 * [run.thespot.weft.core.map.rememberMapContent], while the snapshot itself is public API.
 */
public class MapContent internal constructor(
    markers: List<MapMarker>,
    polylines: List<MapPolyline> = emptyList(),
    polygons: List<MapPolygon> = emptyList(),
    circles: List<MapCircle> = emptyList(),
) {
    /** Defensive copy of the marker snapshot produced by the child composition. */
    public val markers: List<MapMarker> = markers.toList()

    /** Defensive ordered snapshot of polyline overlays. */
    public val polylines: List<MapPolyline> = polylines.toList()

    /** Defensive ordered snapshot of polygon overlays. */
    public val polygons: List<MapPolygon> = polygons.toList()

    /** Defensive ordered snapshot of circle overlays. */
    public val circles: List<MapCircle> = circles.toList()
}
