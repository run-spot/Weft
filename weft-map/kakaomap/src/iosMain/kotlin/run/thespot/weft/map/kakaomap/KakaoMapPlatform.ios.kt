package run.thespot.weft.map.kakaomap

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import run.thespot.weft.core.map.MapContent
import run.thespot.weft.core.map.WeftMapCallbacks
import run.thespot.weft.core.map.WeftMapState
import swiftPMImport.run.thespot.weft.weft.map.kakaomap.KMViewContainer

@Composable
internal actual fun KakaoMapPlatformSurface(
    nativeAppKey: String,
    @Suppress("UNUSED_PARAMETER") javascriptKey: String,
    @Suppress("UNUSED_PARAMETER") webBaseUrl: String,
    state: WeftMapState,
    content: MapContent,
    modifier: Modifier,
    callbacks: WeftMapCallbacks,
    onError: ((Throwable) -> Unit)?,
) {
    key(nativeAppKey) {
        val surface = remember {
            KakaoMapIosSurface(
                appKey = nativeAppKey,
                initialState = state,
                initialContent = content,
                initialCallbacks = callbacks,
                initialOnError = onError,
            )
        }
        DisposableEffect(surface) {
            onDispose(surface::dispose)
        }

        UIKitView(
            factory = { surface },
            modifier = modifier,
            update = { view -> view.update(state, content, callbacks, onError) },
            onRelease = { view -> view.dispose() },
        )
    }
}

@OptIn(ExperimentalForeignApi::class)
private class KakaoMapIosSurface(
    private val appKey: String,
    initialState: WeftMapState,
    initialContent: MapContent,
    initialCallbacks: WeftMapCallbacks,
    initialOnError: ((Throwable) -> Unit)?,
) : KMViewContainer(frame = CGRectMake(0.0, 0.0, 0.0, 0.0)) {
    private val host = KakaoMapIosMapViewHost(this)
    private val coordinator = KakaoMapIosCoordinator(
        host = host,
        appKey = appKey,
        initialState = initialState,
        initialContent = initialContent,
        initialCallbacks = initialCallbacks,
        onError = initialOnError,
    )

    override fun didMoveToWindow() {
        super.didMoveToWindow()
        if (window != null) {
            val (width, height) = bounds.useContents { size.width to size.height }
            coordinator.onWindowAttached(width = width, height = height)
            host.onLayout()
        } else {
            coordinator.onWindowDetached()
        }
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        val (width, height) = bounds.useContents { size.width to size.height }
        coordinator.onLayout(width = width, height = height)
        host.onLayout()
    }

    fun update(
        state: WeftMapState,
        content: MapContent,
        callbacks: WeftMapCallbacks,
        onError: ((Throwable) -> Unit)?,
    ) {
        coordinator.update(state, content, callbacks, onError)
    }

    fun dispose() {
        coordinator.reset()
    }
}
