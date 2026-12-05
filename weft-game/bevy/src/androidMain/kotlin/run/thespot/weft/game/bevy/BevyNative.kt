package run.thespot.weft.game.bevy

import android.content.res.AssetManager
import android.view.Surface

/**
 * The JNI surface of `libweft_bevy_runtime.so`.
 *
 * Public on purpose: the Rust entry points are looked up by JVM name
 * (`Java_run_thespot_weft_game_bevy_BevyNative_<method>`), so neither this object nor its members may
 * be renamed or made `internal` without renaming the exported symbols in `runtime/src/ffi.rs`.
 *
 * The library is built from `runtime/` and packaged by the app, never by this artifact:
 * [load] returns the reason when the app shipped no `.so`, and a surface reports it as
 * [run.thespot.weft.core.game.WeftGameState.Error] with the build command in the message.
 */
public object BevyNative {
    private const val LIBRARY = "weft_bevy_runtime"

    @Volatile
    private var loadFailure: String? = null

    /**
     * Loads the runtime once per process.
     *
     * @return `null` when the library is usable, otherwise the reason it is not.
     */
    public fun load(): String? {
        loadFailure?.let { return it }
        synchronized(this) {
            loadFailure?.let { return it }
            val failure = try {
                System.loadLibrary(LIBRARY)
                null
            } catch (error: UnsatisfiedLinkError) {
                "System.loadLibrary($LIBRARY) failed: ${error.message ?: "no detail"}. Build the " +
                    "runtime with ./gradlew :weft-game:bevy:buildBevyRust and package " +
                    "build/rust/jniLibs/arm64-v8a/$LIBRARY.so in the consuming app."
            }
            loadFailure = failure
            return failure
        }
    }

    /** Installs the `AAssetManager` the scene reads packaged assets through; `false` when it is null. */
    public external fun nativePrepare(assetManager: AssetManager): Boolean

    /** Hands the surface to the runtime and starts the loop on its own thread; `0` when it refused. */
    public external fun nativeCreate(
        surface: Surface,
        width: Int,
        height: Int,
        density: Float,
        configJson: String,
        callback: BevyNativeCallback,
    ): Long

    /** Reports the new surface size; the loop applies it on its next frame. */
    public external fun nativeSurfaceChanged(width: Int, height: Int)

    /** Stops the loop and releases the `ANativeWindow`; the world is rebuilt on the next surface. */
    public external fun nativeSurfaceDestroyed()

    /** Stops frame consumption while keeping the world. */
    public external fun nativePause()

    /** Continues a paused loop. */
    public external fun nativeResume()

    /** Queues one game message; the schedule drains the queue once per frame. */
    public external fun nativeSend(target: String, method: String, payload: String)

    /** Stops the loop and drops the callback reference; the process keeps the loaded library. */
    public external fun nativeDestroy()

    /** `true` while a loop is running or paused on this process. */
    public external fun nativeIsRunning(): Boolean

    /** Version the runtime was built with, for diagnostics. */
    public external fun nativeVersion(): String
}

/**
 * Reverse channel the Rust loop calls for readiness, frame statistics, game messages and errors.
 *
 * The loop runs on its own thread, so every callback is posted to the main looper before it touches
 * controller state or Compose - the same threading rule the Weft game contract sets for platform
 * adapters.
 */
public class BevyNativeCallback(
    private val onReadyState: () -> Unit,
    private val onFrameState: (framesPerSecond: Float, frameCount: Long) -> Unit,
    private val onMessageState: (target: String, method: String, payload: String) -> Unit,
    private val onErrorState: (message: String) -> Unit,
) {
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /** The first frame is on screen. */
    public fun onReady() {
        main.post(onReadyState)
    }

    /** A frame statistics tick, sent a few times per second rather than every frame. */
    public fun onFrame(framesPerSecond: Float, frameCount: Long) {
        main.post { onFrameState(framesPerSecond, frameCount) }
    }

    /** The game sent a message to Weft code. */
    public fun onMessage(target: String, method: String, payload: String) {
        main.post { onMessageState(target, method, payload) }
    }

    /** The loop failed, or the runtime rejected a command. */
    public fun onError(message: String) {
        main.post { onErrorState(message) }
    }
}
