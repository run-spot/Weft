package run.thespot.weft.map.kakaomap

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.CameraPosition
import run.thespot.weft.core.map.LatLng
import run.thespot.weft.core.map.LatLngBounds
import run.thespot.weft.core.map.MapCameraChangeSource
import run.thespot.weft.core.map.MapCameraCommand
import run.thespot.weft.core.map.MapCameraSnapshot
import run.thespot.weft.core.map.MapMarkerEvent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState

@Composable
internal expect fun KakaoMapPlatformSurface(
    nativeAppKey: String,
    javascriptKey: String,
    webBaseUrl: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
)

internal sealed interface KakaoMapNativeEvent {
    data class CameraMoving(
        val position: CameraPosition,
        val visibleBounds: LatLngBounds?,
        val source: MapCameraChangeSource,
    ) : KakaoMapNativeEvent

    data class CameraSettled(
        val position: CameraPosition,
        val visibleBounds: LatLngBounds?,
        val source: MapCameraChangeSource,
    ) : KakaoMapNativeEvent

    data class MapTapped(val position: LatLng) : KakaoMapNativeEvent

    data class MapLongPressed(val position: LatLng) : KakaoMapNativeEvent

    data class MarkerTapped(val event: MapMarkerEvent) : KakaoMapNativeEvent
}
