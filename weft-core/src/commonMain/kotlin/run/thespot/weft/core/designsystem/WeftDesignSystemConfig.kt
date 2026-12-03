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
}
