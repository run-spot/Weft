package run.thespot.weft.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Semantic color roles a screen uses instead of a provider's palette names.
 *
 * A design-system implementation maps these roles to its own tokens, so a screen written with
 * [WeftColors] renders with Montage, Material 3, or MIUIX without changing a line. Roles describe
 * meaning (a surface, an outline, a disabled fill), never a palette entry, so switching the
 * implementation never requires a screen to learn a new color vocabulary.
 */
public data class WeftColors(
    /** Fill of the primary action and the strongest brand emphasis. */
    public val primary: Color,
    /** Content drawn on [primary]. */
    public val onPrimary: Color,
    /** Fill of a secondary action, one step below [primary] in emphasis. */
    public val secondary: Color,
    /** Content drawn on [secondary]. */
    public val onSecondary: Color,
    /** Page background behind every surface. */
    public val background: Color,
    /** Text and icons drawn directly on [background]. */
    public val onBackground: Color,
    /** Default container for cards, bars, and panels. */
    public val surface: Color,
    /** Text and icons drawn on [surface]. */
    public val onSurface: Color,
    /** Alternate container for grouped content inside [surface]. */
    public val surfaceVariant: Color,
    /** Secondary text and icons drawn on [surface]. */
    public val onSurfaceVariant: Color,
    /** Divider lines and container borders. */
    public val outline: Color,
    /** Fill for an error state. */
    public val error: Color,
    /** Content drawn on [error]. */
    public val onError: Color,
    /** Fill for a success or positive state. */
    public val success: Color,
    /** Content drawn on [success]. */
    public val onSuccess: Color,
    /** Fill of a disabled control. */
    public val disabledContainer: Color,
    /** Content drawn on [disabledContainer]. */
    public val onDisabled: Color,
)

/**
 * Type styles a screen selects by [WeftTextRole].
 *
 * The values are Compose [TextStyle]s, because a design system owns its font family, weight, line
 * height, and letter spacing together. A screen names a role and inherits all of that.
 */
public data class WeftTypography(
    /** Largest statement type, for a hero or a splash headline. */
    public val display: TextStyle,
    /** Section headline above a group of content. */
    public val headline: TextStyle,
    /** Title of a screen, card, or dialog. */
    public val title: TextStyle,
    /** Default reading text. */
    public val body: TextStyle,
    /** Control labels and short emphasized text. */
    public val label: TextStyle,
    /** Supporting text, metadata, and footnotes. */
    public val caption: TextStyle,
)

/**
 * Spacing steps a screen uses for padding and gaps.
 *
 * Steps are named by size rather than by destination, so the same step means the same rhythm in
 * every implementation. Implementations may replace the defaults with their own scale.
 */
public data class WeftSpacing(
    public val xxs: Dp = 2.dp,
    public val xs: Dp = 4.dp,
    public val sm: Dp = 8.dp,
    public val md: Dp = 12.dp,
    public val lg: Dp = 16.dp,
    public val xl: Dp = 24.dp,
    public val xxl: Dp = 32.dp,
)

/**
 * Corner shapes a screen uses for containers and controls.
 *
 * Implementations supply their own corner geometry, which keeps a screen from hard-coding a radius
 * that belongs to one design system.
 */
public data class WeftShapes(
    /** Small controls such as chips and compact buttons. */
    public val small: Shape,
    /** Default containers such as cards and text fields. */
    public val medium: Shape,
    /** Large containers such as sheets and hero panels. */
    public val large: Shape,
    /** Fully rounded ends, for pills and switch tracks. */
    public val pill: Shape,
)

/**
 * The semantic tokens of the design system installed in the current composition.
 *
 * A design system maps its own palette, type scale, spacing, and shapes onto this contract. Read the
 * active tokens through [LocalWeftTheme] inside [WeftThemeProvider], or from a `@Composable` that
 * receives them as parameters. Screens must not read a provider's palette directly.
 */
public interface WeftTheme {
    /** Identifier of the design-system implementation that produced these tokens. */
    public val designSystemId: String
    /** Whether these tokens describe the dark scheme. */
    public val isDark: Boolean
    /** Semantic colors for this scheme. */
    public val colors: WeftColors
    /** Type styles for this scheme. */
    public val typography: WeftTypography
    /** Spacing steps. */
    public val spacing: WeftSpacing
    /** Corner shapes. */
    public val shapes: WeftShapes
}

/**
 * Semantic text roles a screen can ask for, in descending emphasis.
 *
 * A role resolves to the matching [WeftTypography] entry of the installed design system. The one
 * exception is [WeftTextRole.Amount], which resolves to the body style with tabular figures: a
 * price, a quantity, and a balance keep their digit widths, so a changing value does not shuffle
 * the text beside it and a column of numbers stays aligned.
 */
public enum class WeftTextRole {
    Display,
    Headline,
    Title,
    Body,
    Label,
    Caption,

    /**
     * Numeric content such as a price, a quantity, or a balance.
     *
     * Implementations resolve it to their body style with tabular figures
     * (`fontFeatureSettings = "tnum"`). The ordinal stays after [Caption] so the six roles that
     * existed before keep their order.
     */
    Amount,
}

/**
 * Emphasis levels of [WeftButton].
 *
 * [Primary] is the main action of a screen, [Secondary] an alternative action, and [Text] a
 * low-emphasis action that reads as a link.
 */
public enum class WeftButtonVariant {
    Primary,
    Secondary,
    Text,

    /**
     * A control that floats over content — a map, a camera preview, a media surface — and asks the
     * platform for its own glass material.
     *
     * Montage draws it with the system's Liquid Glass button on iOS 26 and newer; every other leaf
     * and every earlier iOS version draws the [Secondary] look instead, so a screen keeps a button
     * it can press. Use it for one or two floating controls, never inside a bar or a sheet and
     * never in a list row: Apple reserves the material for a small control layer above content.
     */
    Glass,
}
