package run.thespot.weft.core.designsystem

/**
 * Configuration every design-system plugin accepts.
 *
 * ```kotlin
 * Weft {
 *     install(MontageDesignSystem) {
 *         darkTheme = true
 *     }
 * }
 * ```
 *
 * Both installation paths accept it: a manual `install(...)` block and a [WeftContribution] that
 * registers the plugin with defaults.
 */
public class WeftDesignSystemConfig {
    /**
     * Forces the dark scheme (`true`) or the light scheme (`false`); `null` follows the system.
     *
     * The value becomes [WeftDesignSystem.preferredDarkTheme], which [WeftThemeProvider] uses when
     * its caller does not pass an explicit mode.
     */
    public var darkTheme: Boolean? = null

    /**
     * Reports that the reader asked the platform for less motion.
     *
     * Compose publishes no portable reduced-motion signal — Android's animator duration scale, iOS's
     * `UIAccessibility.isReduceMotionEnabled`, and the browser's media query are three different
     * APIs with no common surface — so the app reads the platform setting and tells Weft here. The
     * value becomes [WeftDesignSystem.reduceMotion]: skeletons stop pulsing and indeterminate
     * indicators stop spinning, while shapes, layout, and timing of state changes stay the same.
     *
     * ```kotlin
     * Weft {
     *     install(MontageDesignSystem) {
     *         reduceMotion = Settings.Global.getFloat(
     *             context.contentResolver,
     *             Settings.Global.ANIMATOR_DURATION_SCALE,
     *             1f,
     *         ) == 0f
     *     }
     * }
     * ```
     */
    public var reduceMotion: Boolean = false
}
