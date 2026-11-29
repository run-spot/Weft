package run.thespot.weft.core.map

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import run.thespot.weft.core.LocalWeft

/**
 * Hosts the installed provider's map surface and its declarative marker content.
 */
@Composable
public fun WeftMap(
    state: WeftMapState,
    modifier: Modifier = Modifier,
    content: @Composable MapScope.() -> Unit = {},
    onReady: (() -> Unit)? = null,
    onCameraChanged: ((MapCameraSnapshot) -> Unit)? = null,
    onMapTap: ((LatLng) -> Unit)? = null,
    onMapLongPress: ((LatLng) -> Unit)? = null,
    onMarkerTap: ((MapMarkerEvent) -> Unit)? = null,
    onError: ((Throwable) -> Unit)? = null,
): Unit {
    // Read the command here so calls from effects or callbacks invalidate this composition and
    // reach the provider surface's update hook.
    @Suppress("UNUSED_VARIABLE")
    val observedCameraCommand = state.cameraCommand
    val callbacks = WeftMapCallbacks(
        onReady = onReady,
        onCameraChanged = { snapshot ->
            state.updateFromProvider(snapshot)
            onCameraChanged?.invoke(snapshot)
        },
        onMapTap = onMapTap,
        onMapLongPress = onMapLongPress,
        onMarkerTap = onMarkerTap,
    )
    Box(modifier) {
        LocalWeft.current.get<MapPlugin>().renderer(
            state,
            Modifier.fillMaxSize(),
            content,
            callbacks,
            onError,
        )
    }
}

/** Create a camera state object that survives recomposition. */
@Composable
public fun rememberWeftMapState(initialCameraPosition: CameraPosition): WeftMapState =
    remember { WeftMapState(initialCameraPosition) }
