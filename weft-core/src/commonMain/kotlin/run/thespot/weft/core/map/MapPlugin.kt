package run.thespot.weft.core.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A provider's composable renderer for the shared map contract. */
public typealias MapContentRenderer = @Composable (
    state: WeftMapState,
    modifier: Modifier,
    content: @Composable MapScope.() -> Unit,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
) -> Unit

/** Provider-neutral callbacks for map lifecycle, camera, and pointer interactions. */
public data class WeftMapCallbacks(
    public val onReady: (() -> Unit)? = null,
    public val onCameraChanged: ((MapCameraSnapshot) -> Unit)? = null,
    public val onMapTap: ((LatLng) -> Unit)? = null,
    public val onMapLongPress: ((LatLng) -> Unit)? = null,
    public val onMarkerTap: ((MapMarkerEvent) -> Unit)? = null,
)

/** A marker tap reports the stable common marker ID and the current native marker position. */
public data class MapMarkerEvent(
    public val markerId: String,
    public val position: LatLng,
)

/**
 * Provider-neutral map capability exposed through the Weft plugin registry.
 *
 * Provider implementations declare [run.thespot.weft.core.WeftPlugin.type] as
 * [MapPlugin]::class so applications resolve the active provider by this shared contract.
 */
public interface MapPlugin {
    /** Renderer supplied by the active provider. */
    public val renderer: MapContentRenderer
}
