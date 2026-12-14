package run.thespot.weft.core.map

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composition
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Recomposer
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftApp
import run.thespot.weft.core.WeftPlugin
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertSame

class WeftMapAndroidTest {
    @Test
    fun delegatesStateFullSizeModifierContentAndErrorCallbackToInstalledPlugin() {
        val fakePlugin = RecordingMapPlugin()
        val weft = Weft { install(FakeMapProvider(fakePlugin)) }
        val state = WeftMapState(CameraPosition(target = LatLng(1.0, 2.0), zoom = 8f))
        val callerModifier = Modifier.padding(12.dp)
        val content: @Composable MapScope.() -> Unit = { Marker(MapMarker("id", LatLng(3.0, 4.0))) }
        val expectedError = IllegalStateException("expected")
        val onError: (Throwable) -> Unit = { assertSame(expectedError, it) }
        var observedCameraSnapshot: MapCameraSnapshot? = null
        val onCameraChanged: (MapCameraSnapshot) -> Unit = { observedCameraSnapshot = it }

        composeOnHost {
            WeftApp(weft) {
                WeftMap(
                    state = state,
                    modifier = callerModifier,
                    content = content,
                    onCameraChanged = onCameraChanged,
                    onError = onError,
                )
            }
        }

        assertSame(state, fakePlugin.state)
        assertEquals(Modifier.fillMaxSize(), fakePlugin.modifier)
        assertSame(content, fakePlugin.content)
        assertNotNull(fakePlugin.callbacks?.onCameraChanged)
        assertSame(onError, fakePlugin.onError)

        val snapshot = MapCameraSnapshot(
            position = CameraPosition(LatLng(5.0, 6.0), zoom = 10f),
            visibleBounds = LatLngBounds(LatLng(4.0, 5.0), LatLng(6.0, 7.0)),
            isMoving = false,
            source = MapCameraChangeSource.Gesture,
        )
        fakePlugin.callbacks?.onCameraChanged?.invoke(snapshot)

        assertSame(snapshot, observedCameraSnapshot)
        assertEquals(snapshot.position, state.cameraPosition)
        assertEquals(snapshot.visibleBounds, state.visibleBounds)
        assertEquals(snapshot.isMoving, state.isCameraMoving)
        assertEquals(snapshot.source, state.cameraChangeSource)
    }
}

private class RecordingMapPlugin : MapPlugin {
    var state: WeftMapState? = null
    var modifier: Modifier? = null
    var content: (@Composable MapScope.() -> Unit)? = null
    var onError: ((Throwable) -> Unit)? = null

    override val renderer: MapContentRenderer = { state, modifier, content, callbacks, onError ->
        this.state = state
        this.modifier = modifier
        this.content = content
        this.callbacks = callbacks
        this.onError = onError
    }

    var callbacks: WeftMapCallbacks? = null
}

private class FakeMapConfig

private class FakeMapProvider(
    private val plugin: RecordingMapPlugin,
) : WeftPlugin<FakeMapConfig, MapPlugin> {
    override val type: KClass<MapPlugin> = MapPlugin::class
    override val pluginName: String = "FakeMapProvider"
    override fun prepare(block: FakeMapConfig.() -> Unit): MapPlugin = plugin
    override fun install(plugin: MapPlugin, scope: Weft) = Unit
}

private fun composeOnHost(content: @Composable () -> Unit) {
    // `runRecomposeAndApplyChanges` reads a MonotonicFrameClock from the context it runs in and
    // throws when there is none — an uncaught exception the test framework reports against whichever
    // test starts next, which is how this helper used to break a neighbour. The clock here never
    // sends a frame: the helper composes once, the tests assert on what composition recorded, and
    // cancellation ends the runner before it needs a tick.
    val frameClock = BroadcastFrameClock()
    val recomposer = Recomposer(Dispatchers.Unconfined)
    val scope = CoroutineScope(Dispatchers.Unconfined + frameClock)
    val recomposerJob = scope.launch { recomposer.runRecomposeAndApplyChanges() }
    val composition = Composition(NoOpUiApplier, recomposer)
    try {
        composition.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(1f),
                LocalLayoutDirection provides LayoutDirection.Ltr,
                LocalViewConfiguration provides TestViewConfiguration,
            ) {
                content()
            }
        }
    } finally {
        composition.dispose()
        recomposerJob.cancel()
        recomposer.cancel()
        scope.cancel()
    }
}

/** Composes Box's layout nodes without an Android owner or a rendered UI scene. */
private object NoOpUiApplier : AbstractApplier<Any>(Any()) {
    override fun insertTopDown(index: Int, instance: Any) = Unit
    override fun insertBottomUp(index: Int, instance: Any) = Unit
    override fun remove(index: Int, count: Int) = Unit
    override fun move(from: Int, to: Int, count: Int) = Unit
    override fun onClear() = Unit
}

private object TestViewConfiguration : ViewConfiguration {
    override val longPressTimeoutMillis: Long = 500L
    override val doubleTapMinTimeMillis: Long = 40L
    override val doubleTapTimeoutMillis: Long = 300L
    override val touchSlop: Float = 18f
}
