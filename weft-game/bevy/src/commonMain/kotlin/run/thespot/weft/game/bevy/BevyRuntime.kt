package run.thespot.weft.game.bevy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import run.thespot.weft.core.game.WeftGameState

/**
 * Process-wide view of the native Bevy runtime behind `:weft-game:bevy`.
 *
 * The game contract gives a screen a controller, its state and its messages. Everything that is
 * specific to this engine - the frame counters a HUD shows, the version string the built `.so`
 * reports, and the reason the library could not be loaded - lives here instead, so the contract
 * stays provider-neutral and a screen that wants the extras can ask for them explicitly.
 *
 * Only the Android and iOS source sets report into it. On Desktop and the browser the values stay
 * [BevyFrameStats.Unreported] and empty, because those targets host no Bevy runtime.
 *
 * ```kotlin
 * val stats by BevyRuntime.frameStats.collectAsState()
 * WeftText("${stats.framesPerSecond} fps · ${stats.frameCount} frames")
 * ```
 */
public object BevyRuntime {
    private val frameState = MutableStateFlow(BevyFrameStats.Unreported)

    /** Last frame statistics the loop reported, or [BevyFrameStats.Unreported]. */
    public val frameStats: StateFlow<BevyFrameStats> = frameState.asStateFlow()

    private val loadFailureState = MutableStateFlow<String?>(null)

    /**
     * Why `System.loadLibrary("weft_bevy_runtime")` failed on this Android process, or `null` when
     * the library loaded (or has not been asked for yet).
     *
     * A leaf never ships the engine binary: an app builds it from `runtime/` and packages the
     * `.so`. A surface that finds this value set reports [WeftGameState.Error] with it instead of
     * drawing a black rectangle. On iOS the failure is a link error in the app's own build instead,
     * because a missing symbol there cannot be caught at runtime.
     */
    public val loadError: StateFlow<String?> = loadFailureState.asStateFlow()

    private val versionState = MutableStateFlow<String?>(null)

    /** Version the loaded runtime reports, or `null` before the library answered. */
    public val engineVersion: StateFlow<String?> = versionState.asStateFlow()

    internal fun reportFrame(stats: BevyFrameStats) {
        frameState.value = stats
    }

    internal fun reportLoadError(message: String) {
        loadFailureState.value = message
    }

    internal fun reportVersion(version: String?) {
        versionState.value = version
    }

    /** Drops the reported numbers when a surface goes away, so a new screen starts clean. */
    internal fun reset() {
        frameState.value = BevyFrameStats.Unreported
    }
}
