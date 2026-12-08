package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * Provider-neutral design-system capability exposed through the Weft plugin registry.
 *
 * One interface plays both roles a design system has:
 *
 * 1. It is the capability a `WeftPlugin` installs. Every implementation declares
 *    `type = WeftDesignSystem::class`, so installing two design systems in one runtime fails with
 *    [run.thespot.weft.core.DuplicateWeftPluginException] and installing none fails when a screen
 *    resolves the capability.
 * 2. It renders the shared components and tokens. Screens use [WeftText], [WeftAnnotatedText],
 *    [WeftButton], [WeftTextField], [WeftSwitch], [WeftCard], [WeftTopBar], [WeftDivider], and
 *    [WeftSurface] from this package instead of a provider's composables, and the installed
 *    implementation draws them with its own library.
 *
 * An implementation lives in `:weft-designsystem:<id>` and is the only module allowed to depend on
 * its underlying UI library. Implementations are not written by apps.
 */
public interface WeftDesignSystem {
    /** Stable identifier used by the harness, for example `montage`. */
    public val id: String

    /** Human-readable name used in diagnostics. */
    public val displayName: String

    /**
     * Dark-scheme preference configured for this installation, or `null` to follow the system.
     *
     * [WeftThemeProvider] uses it when the caller does not pass an explicit mode.
     */
    public val preferredDarkTheme: Boolean?

    /**
     * Applies the underlying library theme to [content], for example a `DesignSystemTheme` or a
     * `MaterialTheme` wrapper. Every component below assumes it is inside this call.
     */
    @Composable
    public fun provideTheme(isDarkTheme: Boolean, content: @Composable () -> Unit)

    /** Returns the semantic tokens for [isDarkTheme], read from the active library theme. */
    @Composable
    public fun theme(isDarkTheme: Boolean): WeftTheme

    /**
     * Draws a screen frame: optional bars, the content slot, and the window insets that keep the
     * content clear of the status bar, notch, gesture bar, and keyboard.
     *
     * The content slot receives the padding left after [contentWindowInsets] and the bars are laid
     * out. An implementation that applies the insets itself on the outer container passes zero.
     */
    @Composable
    public fun scaffold(
        modifier: Modifier,
        topBar: (@Composable () -> Unit)?,
        bottomBar: (@Composable () -> Unit)?,
        snackbarHost: (@Composable () -> Unit)?,
        contentWindowInsets: WindowInsets,
        content: @Composable (PaddingValues) -> Unit,
    )

    /** Draws a modal bottom sheet, or nothing when [visible] is false. */
    @Composable
    public fun bottomSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    )

    /** Draws a modal confirmation dialog, or nothing when [visible] is false. */
    @Composable
    public fun dialog(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String,
        text: String?,
        confirmButton: (@Composable () -> Unit)?,
        dismissButton: (@Composable () -> Unit)?,
        content: (@Composable ColumnScope.() -> Unit)?,
        modifier: Modifier,
    )

    /** Draws one snackbar message above the bottom edge. */
    @Composable
    public fun snackbar(
        data: WeftSnackbarData,
        onDismiss: () -> Unit,
        modifier: Modifier,
    )

    /** Draws [text] in [role], with the optional overrides a screen may need. */
    @Composable
    public fun text(
        text: String,
        modifier: Modifier,
        role: WeftTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
    )

    /** Draws an action button with [text] as its label. */
    @Composable
    public fun button(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    )

    /** Draws an editable single-value field. */
    @Composable
    public fun textField(
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier,
        placeholder: String,
        enabled: Boolean,
        singleLine: Boolean,
    )

    /** Draws a binary toggle. */
    @Composable
    public fun switch(
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    )

    /** Draws a container for related content, optionally clickable. */
    @Composable
    public fun card(
        modifier: Modifier,
        onClick: (() -> Unit)?,
        content: @Composable ColumnScope.() -> Unit,
    )

    /** Draws a screen's top bar with a title, an optional navigation slot, and actions. */
    @Composable
    public fun topBar(
        title: String,
        modifier: Modifier,
        navigationIcon: (@Composable () -> Unit)?,
        actions: @Composable RowScope.() -> Unit,
    )

    /** Draws a divider line between content. */
    @Composable
    public fun divider(modifier: Modifier)

    /** Draws a background surface, the base of a screen or a grouped panel. */
    @Composable
    public fun surface(
        modifier: Modifier,
        color: Color,
        shape: Shape?,
        content: @Composable () -> Unit,
    )

    /**
     * Draws [text] in [role], preserving its spans, inline content, and paragraph line-break policy.
     *
     * A screen builds [text] with `buildAnnotatedString` when it needs a Korean particle chosen by
     * the rendered final syllable, an emphasized price range, a policy link, or an inline badge.
     * The line-break policy applies to the paragraph, so Korean prose can wrap between words
     * instead of inside one.
     *
     * @param inlineContent placeholders referenced by `appendInlineContent` in [text].
     * @param lineBreak paragraph line-breaking policy; [LineBreak.Unspecified] applies the role's
     *   own value.
     */
    @Composable
    public fun annotatedText(
        text: AnnotatedString,
        modifier: Modifier,
        role: WeftTextRole,
        color: Color,
        maxLines: Int,
        overflow: TextOverflow,
        textAlign: TextAlign?,
        inlineContent: Map<String, InlineTextContent>,
        lineBreak: LineBreak,
    )
}
