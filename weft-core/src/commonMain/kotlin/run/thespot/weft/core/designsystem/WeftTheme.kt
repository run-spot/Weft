package run.thespot.weft.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import run.thespot.weft.core.LocalWeft

/**
 * The semantic tokens of the design system active in the current composition.
 *
 * [WeftThemeProvider] provides this value, and [run.thespot.weft.core.WeftApp] provides it once the
 * runtime has a design system installed, so screens usually read it without wrapping anything:
 *
 * ```kotlin
 * val colors = LocalWeftTheme.current.colors
 * val spacing = LocalWeftTheme.current.spacing
 * ```
 *
 * Reading it without a provider is a programming error and fails during composition, because a
 * missing theme would otherwise surface as an unstyled screen. The value is static: switching the
 * scheme or the design system requires a new composition, which matches the lifecycle of an
 * app-level choice.
 */
public val LocalWeftTheme: ProvidableCompositionLocal<WeftTheme> = staticCompositionLocalOf {
    error(
        "A Weft theme is not provided. Wrap your UI with WeftApp(weft) { ... } or " +
            "WeftThemeProvider { ... }.",
    )
}

/**
 * Applies the installed design system's theme to [content] and provides its tokens through
 * [LocalWeftTheme].
 *
 * The installed implementation draws the components and owns the color, type, spacing, and shape
 * values; this wrapper only selects the scheme and publishes the tokens:
 *
 * ```kotlin
 * WeftThemeProvider {
 *     WeftSurface(modifier = Modifier.fillMaxSize()) {
 *         WeftText("Hello", role = WeftTextRole.Headline)
 *     }
 * }
 * ```
 *
 * @param isDarkTheme `true` for the dark scheme, `false` for the light scheme, or `null` to use the
 *   configured preference of the installed design system and then the system setting.
 * @throws IllegalStateException when no design system is installed.
 */
@Composable
public fun WeftThemeProvider(
    isDarkTheme: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val designSystem = LocalWeft.current.getOrNull<WeftDesignSystem>()
        ?: error(
            "No Weft design system is installed. Install exactly one with " +
                "Weft { install(MontageDesignSystem) } (or Material3DesignSystem / " +
                "MiuixDesignSystem) before rendering Weft UI.",
        )
    val darkTheme = isDarkTheme ?: designSystem.preferredDarkTheme ?: isSystemInDarkTheme()
    designSystem.provideTheme(darkTheme) {
        CompositionLocalProvider(
            LocalWeftTheme provides designSystem.theme(darkTheme),
            content = content,
        )
    }
}
