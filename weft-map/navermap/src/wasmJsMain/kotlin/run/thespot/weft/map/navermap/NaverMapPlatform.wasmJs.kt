@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.map.navermap

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState
import kotlin.js.ExperimentalWasmJsInterop

/**
 * Browser (`wasmJs`) NAVER Maps surface backed by the official NAVER Maps Web JS v3 SDK.
 *
 * Compose for Web renders onto a canvas, so the map container is mounted as a fixed-position DOM
 * `div` above the canvas and kept aligned with Compose's layout coordinates. The browser's own
 * page origin authorizes the JS SDK, so [webBaseUrl] is ignored on Web.
 */
@Composable
internal actual fun NaverMapPlatformSurface(
    ncpKeyId: String,
    @Suppress("UNUSED_PARAMETER") webBaseUrl: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
) {
    if (ncpKeyId.isBlank()) {
        NaverMapNoticeSurface(
            modifier = modifier,
            message = naverMapMissingNcpKeyId().message.orEmpty(),
            onError = onError,
        )
        return
    }

    val density = LocalDensity.current.density
    val elementId = remember { "weft-naver-map-" + nextNaverMapSurfaceId() }
    val session = remember { NaverMapWebSession(state, callbacks, onError) }
    SideEffect { session.update(state, callbacks, onError) }

    var bounds by remember { mutableStateOf<NaverMapSurfaceBounds?>(null) }
    var failure by remember { mutableStateOf<Throwable?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coordinates ->
                if (!coordinates.isAttached) return@onGloballyPositioned
                // `boundsInWindow()` reports physical Compose pixels; divide by the window density
                // to obtain CSS pixels for `style.left/top/width/height`.
                val window = coordinates.boundsInWindow()
                bounds = NaverMapSurfaceBounds(
                    left = (window.left / density).toDouble(),
                    top = (window.top / density).toDouble(),
                    width = (window.width / density).toDouble(),
                    height = (window.height / density).toDouble(),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        failure?.let { error ->
            NaverMapNoticeCard(error.message ?: "NAVER Maps could not start.")
        }
    }

    DisposableEffect(elementId, ncpKeyId) {
        injectNaverMapRuntime(NaverMapWeb.runtimeScript)
        createNaverMapContainer(elementId)
        createNaverMap(elementId, ncpKeyId)
        onDispose { destroyNaverMap(elementId) }
    }

    LaunchedEffect(elementId, bounds) {
        val current = bounds ?: return@LaunchedEffect
        placeNaverMapContainer(
            elementId,
            current.left,
            current.top,
            current.width,
            current.height,
        )
    }

    val payload = remember(state.cameraPosition, state.cameraCommand, content) {
        NaverMapWeb.encodePayload(state, content)
    }
    LaunchedEffect(elementId, payload) {
        applyNaverMap(elementId, payload)
    }

    LaunchedEffect(elementId) {
        while (true) {
            delay(NAVER_MAP_EVENT_POLL_MILLIS)
            val raw = popNaverMapEvents()
            if (raw.isEmpty()) continue
            session.handle(NaverMapWeb.decodeEvents(raw))
            if (!session.isReady && session.failure != null) {
                failure = session.failure
            }
        }
    }
}

private data class NaverMapSurfaceBounds(
    val left: Double,
    val top: Double,
    val width: Double,
    val height: Double,
)
