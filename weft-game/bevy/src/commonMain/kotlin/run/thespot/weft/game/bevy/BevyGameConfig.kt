package run.thespot.weft.game.bevy

/**
 * Configuration for the Bevy engine leaf.
 *
 * ```kotlin
 * val weft = Weft {
 *     install(BevyGame) {
 *         autoPauseOnBackground = true
 *         initialSpeed = 1f
 *         initialColor = "#ff7a1a"
 *     }
 * }
 * ```
 *
 * The values reach the native runtime once, when the surface hands it the `ANativeWindow`; a HUD
 * changes them afterwards through `WeftGameController.sendMessage("scene", "setSpeed", ...)` and
 * `sendMessage("scene", "setColor", ...)`, which is the channel the scene already listens on.
 */
public class BevyGameConfig {
    /**
     * Pause the loop when the host leaves the foreground and resume it when the host returns.
     *
     * A paused loop keeps its scene and its `ANativeWindow`, so it stops drawing without a reload.
     * Set it to `false` when the app drives the engine itself through
     * `WeftGameController.pause()` and `resume()`.
     */
    public var autoPauseOnBackground: Boolean = true

    /**
     * Turn speed the scene starts with, in turns per second.
     *
     * Values outside `0f..20f` are clamped, and a non-finite value falls back to `1f`, so a bad
     * constant in an app degrades to a visible scene instead of a frozen or runaway one.
     */
    public var initialSpeed: Float = 1f

    /**
     * Cube colour the scene starts with: `#rrggbb` or three `0..1` channels as `r,g,b`.
     *
     * Anything else falls back to the module default, because the native side parses the same two
     * forms and reports an error for the rest.
     */
    public var initialColor: String = DEFAULT_BEVY_SCENE_COLOR

    /** JSON document the native scene reads when it builds the world; see [buildSceneConfigJson]. */
    internal fun sceneJson(): String = buildSceneConfigJson(speed = initialSpeed, color = initialColor)
}

/** Scene colour used when an app sets none, or sets one the native parser rejects. */
internal const val DEFAULT_BEVY_SCENE_COLOR: String = "#ff7a1a"

/** Highest turn speed the scene accepts, matching the clamp in `runtime/src/scene.rs`. */
internal const val MAX_BEVY_SCENE_SPEED: Float = 20f

/**
 * Builds the `{"speed":…,"color":"…"}` document `BevyNative.nativeCreate` hands to the scene.
 *
 * The document is assembled by hand rather than through a serializer: it carries two primitives, and
 * keeping it here lets a common test read exactly the text the native parser will receive.
 */
internal fun buildSceneConfigJson(speed: Float, color: String): String {
    val safeSpeed = normalizeSceneSpeed(speed)
    val safeColor = normalizeSceneColor(color)
    return """{"speed":$safeSpeed,"color":"$safeColor"}"""
}

/** [speed] clamped to `0f..[MAX_BEVY_SCENE_SPEED]`, with a non-finite value replaced by `1f`. */
internal fun normalizeSceneSpeed(speed: Float): Float =
    if (speed.isFinite()) speed.coerceIn(0f, MAX_BEVY_SCENE_SPEED) else 1f

/**
 * [color] when the native parser accepts it, otherwise [DEFAULT_BEVY_SCENE_COLOR].
 *
 * The two accepted forms are the ones `parse_color` in `runtime/src/scene.rs` implements:
 * `#rrggbb` and three comma-separated channels between `0` and `1`.
 */
internal fun normalizeSceneColor(color: String): String {
    val candidate = color.trim()
    if (HEX_COLOR.matches(candidate)) return candidate
    val channels = candidate.split(',').map { it.trim() }
    if (channels.size == 3 && channels.all { channel -> channel.toFloatOrNull()?.let { it in 0f..1f } == true }) {
        return candidate
    }
    return DEFAULT_BEVY_SCENE_COLOR
}

private val HEX_COLOR = Regex("^#[0-9a-fA-F]{6}$")
