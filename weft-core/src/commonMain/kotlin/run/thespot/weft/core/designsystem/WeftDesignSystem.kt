package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * One leading or trailing control on a [WeftDesignSystem.topBar].
 *
 * The bar describes its controls as data — an icon, a label an assistive technology reads, an
 * enabled flag, and the handler or the menu — rather than as composable slots. A platform that can
 * draw the bar's material itself (iOS 26's Liquid Glass) draws the whole bar, and the content of a
 * glass material cannot be a Compose slot because the material has to sit above the Compose canvas.
 * The slot-based `topBar` stays for the bars a screen composes itself; a bar that wants the
 * platform's own chrome takes this one.
 *
 * A control either runs something when it is tapped ([onClick]), opens a short list of actions
 * ([menu]), or does both: a tapped action and a menu reached by a long press is the shape iOS gives a
 * bar button with a `primaryAction` and a `menu`, and the shape the Compose row draws as well. The
 * overflow — the `⋯` a header puts on its trailing end — is a control whose whole [menu] is its
 * purpose, with no [onClick] of its own.
 *
 * ```kotlin
 * WeftTopBarItem(DemoIcons.Back, "Back", onClick = onBack)
 * WeftTopBarItem(
 *     icon = DemoIcons.More,
 *     contentDescription = "More",
 *     menu = listOf(WeftMenuItem("Rename", onClick = { renameOpen = true })),
 * )
 * ```
 *
 * @param icon the control's glyph, drawn at 24 dp.
 * @param contentDescription what an assistive technology announces for the control.
 * @param enabled `false` draws the control in the disabled colour and ignores taps.
 * @param onClick invoked when the control is activated, or `null` for a control that only opens its
 *   [menu]. With both, a long press opens the [menu].
 * @param menu the menu the control opens, or `null` for a control with none. A menu with no [onClick]
 *   opens on a tap; a menu beside an [onClick] opens on a long press, which is what a system bar
 *   button does with a primary action and a menu.
 */
public class WeftTopBarItem(
    public val icon: ImageVector,
    public val contentDescription: String,
    public val enabled: Boolean = true,
    public val onClick: (() -> Unit)? = null,
    public val menu: List<WeftMenuItem>? = null,
) {
    init {
        require(onClick != null || menu != null) {
            "A Weft top bar item needs an onClick, a menu, or both."
        }
        require(menu == null || menu.isNotEmpty()) {
            "A Weft top bar item's menu needs a row; pass null for a control without a menu."
        }
        require(menu == null || menu.all { row -> row.label.isNotBlank() }) {
            "A Weft menu row needs a label."
        }
    }
}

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
 *    [WeftButton], [WeftTextField], [WeftSwitch], [WeftCard], [WeftTopBar], [WeftDivider],
 *    [WeftSurface], [WeftListItem], [WeftChip], [WeftSkeleton], [WeftStateView],
 *    [WeftBottomNavigation], and [WeftSegmentedControl] from this package instead of a provider's
 *    composables, and the installed implementation draws them with its own library.
 *
 * An implementation lives in `:weft-designsystem:<id>` and is the only module allowed to depend on
 * its underlying UI library. Implementations are not written by apps.
 *
 * The contract is append-only. A component added in a release arrives as a new abstract member and
 * every `:weft-designsystem:<id>` module implements it in the same release; nothing is removed and
 * no member gets a default implementation, so a module built against an older contract fails to
 * compile instead of silently drawing a fallback. A member addition is therefore a minor release,
 * not a patch.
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
     * Whether the app asked for less motion, from [WeftDesignSystemConfig.reduceMotion].
     *
     * Compose exposes no portable reduced-motion signal, so the app reports the platform setting and
     * the leaf reads this flag. A skeleton stops pulsing and an indeterminate indicator stops
     * spinning when it is `true`; the shape stays, so a screen still shows what is coming.
     */
    public val reduceMotion: Boolean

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

    /**
     * Draws a modal bottom sheet, or nothing when [visible] is false.
     *
     * A platform may present its own modal sheet instead of drawing one in the Compose tree (Montage
     * does on iOS 26). [visible] and [onDismissRequest] are therefore the whole contract an
     * implementation owes a caller; whether a tap outside dismisses is the platform's choice, and
     * [WeftBottomSheet]'s KDoc states what the current leaves do.
     */
    @Composable
    public fun bottomSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        modifier: Modifier,
        content: @Composable ColumnScope.() -> Unit,
    )

    /**
     * Draws a modal action sheet, or nothing when [visible] is false.
     *
     * The rows are data ([WeftActionSheetItem]) rather than a composable slot, because a system action
     * sheet draws text-only rows: a platform that presents its own sheet (Montage does on every
     * supported iOS version) can then draw the whole sheet from the same values. An implementation
     * without a native sheet draws its own bottom sheet with those rows and the cancel row last.
     *
     * [visible], [onDismissRequest], and each action's handler are the whole contract an implementation
     * owes a caller; whether a cancel row is drawn, and whether [anchor] changes the shape, is the
     * platform's choice, and [WeftActionSheet]'s KDoc states what the current leaves do.
     *
     * @param anchor the window rectangle the sheet should point at, or `null` for a centred sheet.
     */
    @Composable
    public fun actionSheet(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String?,
        message: String?,
        actions: List<WeftActionSheetItem>,
        cancelLabel: String,
        anchor: Rect?,
        modifier: Modifier,
    )

    /**
     * Draws a modal confirmation dialog, or nothing when [visible] is false.
     *
     * The body is a composable slot, so this dialog draws whatever a screen composes into it. A dialog
     * whose content is only a title, a message, plain fields, and a few actions is a data alert and
     * takes [alertDialog] instead, which a platform can present as its own.
     */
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

    /**
     * Draws a modal alert, or nothing when [visible] is false.
     *
     * The alert is data ([WeftAlertAction], [WeftAlertTextField]) rather than a composable slot,
     * because a system alert draws titles, styles, and plain fields: a platform that presents its own
     * alert (Montage does on every supported iOS version) can then draw the whole alert from the same
     * values, and a platform without one draws this leaf's dialog with the same content.
     *
     * [visible], [onDismissRequest], and each action's handler are the whole contract an implementation
     * owes a caller; whether a cancel action, a preferred action, or text fields are drawn differently,
     * and whether [onDismissRequest] is ever called, is the platform's choice, and [WeftAlertDialog]'s
     * KDoc states what the current leaves do.
     */
    @Composable
    public fun alertDialog(
        visible: Boolean,
        onDismissRequest: () -> Unit,
        title: String?,
        message: String?,
        textFields: List<WeftAlertTextField>,
        actions: List<WeftAlertAction>,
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

    /**
     * Draws one continuous value on [valueRange], with [value] current.
     *
     * The caller owns the value: every move reports the new value through [onValueChange] and the
     * control draws the value it was given. The range is part of the contract because a platform's
     * own control needs its bounds before it can draw a position (`UISlider`'s `minimumValue` and
     * `maximumValue`), and a position without them means nothing.
     *
     * An implementation on a system whose own control is the design language may draw that control
     * instead of its Compose shape; whether it does is the platform's choice, and [WeftSlider]'s KDoc
     * states what the current leaves do.
     */
    @Composable
    public fun slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        valueRange: ClosedFloatingPointRange<Float>,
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

    /**
     * Draws a screen's top bar from data controls, so the platform can draw the bar itself.
     *
     * A screen with an icon-leading control and icon actions takes this member instead of the
     * slot-based [topBar]. Every design system implements it in the same release: one that has no
     * native bar draws the same row the slot version draws, from [WeftTopBarItem] values. A screen
     * that needs an arbitrary composable in the bar keeps using the slot version, and that screen
     * keeps the design system's own bar rather than the platform's.
     *
     * A control that carries a [WeftTopBarItem.menu] is drawn from that menu: the row opens it on a
     * tap when the control has no [WeftTopBarItem.onClick], and on a long press when it has both. The
     * menu is the design system's own popup on every platform whose bar is Compose, and a `UIMenu`
     * on the iOS glass bar, whose controls UIKit draws.
     *
     * A bar can carry a second line under the title: pass [subtitle] and the bar draws it under
     * [title] at the caption size in the supporting colour, one line with an ellipsis. The line is
     * plain text rather than a slot or annotated text because the platform draws it as its own
     * label — a second `UILabel` on the iOS glass bar — so a composable cannot cross that boundary,
     * and one line is what a system navigation bar keeps. A bar with a subtitle is taller than a
     * bar without one; the leaf owns the number, and the platform's own bar keeps its own.
     *
     * A blank subtitle is not the same as none: the height rule reads presence, so a whitespace-only
     * line would leave a bar that is neither shape. The entry points that build the bar reject it,
     * and a caller with nothing to say passes `null`.
     *
     * @param leading the leading control, normally back, or `null` for none.
     * @param actions trailing controls, laid out from the trailing end in the order given.
     * @param subtitle the second line under [title], or `null` for a single-line bar.
     */
    @Composable
    public fun topBar(
        title: String,
        leading: WeftTopBarItem?,
        actions: List<WeftTopBarItem> = emptyList(),
        subtitle: String? = null,
        modifier: Modifier,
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

    /**
     * Draws one list row: a [headline], optional [supporting] text, side slots, and its decorations.
     *
     * A row with `onClick == null` is static: it carries no click indication and no button role.
     *
     * @param supporting secondary text under the headline, or `null` for a single-line row.
     * @param leading content before the headline, for example an avatar or a status mark.
     * @param trailing content after the headline, before the chevron, for example a value or a
     *   toggle.
     * @param showsChevron marks the row as one that opens a route; it is a promise about the
     *   action's consequence, not decoration.
     * @param divider whether to draw the row's separator. Leaves that own no separator draw the
     *   contract's divider primitive below the row.
     * @param onClick the row's action, or `null` for a static row.
     */
    @Composable
    public fun listItem(
        headline: String,
        modifier: Modifier,
        supporting: String?,
        leading: (@Composable () -> Unit)?,
        trailing: (@Composable () -> Unit)?,
        showsChevron: Boolean,
        divider: Boolean,
        onClick: (() -> Unit)?,
    )

    /**
     * Draws a chip whose [selected] state is both its visual state and its accessibility state.
     *
     * A chip selects or clears one filter value. An action that navigates or submits belongs in
     * [button], so a screen's chips read as one set of toggles to a screen reader.
     */
    @Composable
    public fun chip(
        label: String,
        selected: Boolean,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    )

    /**
     * Draws a content placeholder that animates while the real content loads.
     *
     * The placeholder announces nothing to accessibility services: it is a shape, not content. A
     * screen sizes it with [modifier], because the skeleton carries no text of its own.
     */
    @Composable
    public fun skeleton(modifier: Modifier)

    /**
     * Covers the area [modifier] describes with a dimmed block and a progress indicator.
     *
     * The overlay is what a screen draws over content it already has: a refresh, a hand-off after an
     * action, or a wait that began after the first frame. A screen with nothing drawn yet shows
     * [skeleton] instead. The dim is [WeftStateTiming.OverlayScrimAlpha] of the background colour on
     * every leaf, because the colour set has no scrim role.
     *
     * The indicator is determinate when [progress] is a number and indeterminate when it is `null`,
     * and an indeterminate one does not spin when the app asked for less motion. The overlay is
     * drawn, not presented: it takes no input and covers no control, so a reader can still leave the
     * screen while it waits.
     *
     * @param progress completion in `0f..1f`, or `null` for an indeterminate indicator.
     * @param message what is happening, in the reader's words, or `null` for no label.
     */
    @Composable
    public fun loadingOverlay(
        progress: Float?,
        message: String?,
        modifier: Modifier,
    )

    /**
     * Draws an empty, error, or offline state: a [title], optional [body], and one or two actions.
     *
     * At most two actions are drawn, and [actionLabel] is the primary one. A state with nothing to
     * do passes `null` for both labels.
     *
     * @param body one or two sentences of explanation, or `null` for a title-only state.
     * @param actionLabel the primary action's label, or `null` when the state offers no action.
     * @param secondaryActionLabel the alternative action's label, drawn with less emphasis.
     */
    @Composable
    public fun stateView(
        title: String,
        body: String?,
        actionLabel: String?,
        onAction: () -> Unit,
        secondaryActionLabel: String?,
        onSecondaryAction: () -> Unit,
        modifier: Modifier,
    )

    /**
     * Draws an empty or failed state with a mark above its [title].
     *
     * An overload rather than a wider [stateView]: a caller that passes no icon keeps the signature
     * it already compiles against, and a caller that has a mark — usually one of [WeftIcons] — says
     * so. The mark is drawn in the supporting colour and announces nothing, because [title] already
     * says what the state is.
     *
     * @param icon the mark above [title], or `null` to draw the same shape as the overload without
     *   it. A null icon is a caller's decision, not a missing implementation.
     */
    @Composable
    public fun stateView(
        title: String,
        body: String?,
        icon: ImageVector?,
        actionLabel: String?,
        onAction: () -> Unit,
        secondaryActionLabel: String?,
        onSecondaryAction: () -> Unit,
        modifier: Modifier,
    )

    /**
     * Draws a bottom navigation bar of two to five [items], with [selectedIndex] as the current one.
     *
     * The caller owns the selection: the bar reports a tap through [onSelect] and draws the index it
     * was given, so a screen switches destinations and passes the new index back. A bar with one
     * item or six items, or a [selectedIndex] outside [items], is a screen-design error rather than
     * a runtime state, and the core wrapper rejects it before an implementation is reached.
     *
     * An implementation draws [WeftNavItem.icon] in its own tint and keeps the item's label and its
     * selected, tappable role visible to accessibility services. A [WeftNavItem.badge] is drawn as a
     * short mark on the icon in the leaf's own colour for a mark, and reaches a screen reader with
     * the label; an implementation that has no mark to draw leaves the destination unchanged rather
     * than dropping it.
     */
    @Composable
    public fun bottomNavigation(
        items: List<WeftNavItem>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        modifier: Modifier,
    )

    /**
     * Draws two to five mutually exclusive [options] as one control, with [selectedIndex] current.
     *
     * The titles are data rather than a composable slot because a platform's own control draws one
     * title per segment and nothing else — `UISegmentedControl` accepts a title or an image for a
     * segment and never both — so an implementation can draw the whole control from the same values.
     * The caller owns the selection: a tap reports its index through [onSelect] and the drawn index
     * is the one passed back.
     *
     * An implementation on a system whose own control is the design language may draw that control
     * instead of its Compose shape; whether it does is the platform's choice, and
     * [WeftSegmentedControl]'s KDoc states what the current leaves do.
     */
    @Composable
    public fun segmentedControl(
        options: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
    )

    /** Renders the icon, semantics and tap target as one control. */
    @Composable
    public fun iconButton(
        icon: ImageVector,
        contentDescription: String,
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        variant: WeftButtonVariant,
    )
}
