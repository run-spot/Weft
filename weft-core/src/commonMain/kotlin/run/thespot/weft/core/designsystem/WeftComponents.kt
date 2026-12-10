package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import run.thespot.weft.core.LocalWeft

/**
 * The components a Weft screen draws with.
 *
 * Each composable delegates to the design system installed in the current [run.thespot.weft.core.Weft]
 * runtime, so the same screen renders with Montage, Material 3, or MIUIX. Screens must use these
 * instead of importing an underlying UI library: the harness rejects a direct `montage-kmp`,
 * Compose Material, or MIUIX import in an app or feature module.
 *
 * The components cover the structure of an ordinary screen: text, an action, an input, a toggle, a
 * container, a top bar, and a separator. A screen that needs something else composes these, and a
 * genuinely missing primitive is added to `:weft-core` and every `:weft-designsystem:*` leaf through
 * a policy change rather than worked around in the app.
 *
 * Every call needs an installed design system; [run.thespot.weft.core.WeftApp] applies its theme
 * automatically.
 */

/** Draws [text] in the semantic [role] of the installed design system. */
@Composable
public fun WeftText(
    text: String,
    modifier: Modifier = Modifier,
    role: WeftTextRole = WeftTextRole.Body,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
) {
    designSystem().text(
        text = text,
        modifier = modifier,
        role = role,
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign,
    )
}

/**
 * Draws an action labeled [text] with the emphasis of [variant].
 *
 * [WeftButtonVariant.Glass] is a request, not a guarantee: the platform that has a glass material
 * draws one, and every other platform and system version draws [WeftButtonVariant.Secondary]. A
 * screen therefore keeps an ordinary button and must not depend on the material's look.
 */
@Composable
public fun WeftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: WeftButtonVariant = WeftButtonVariant.Primary,
) {
    designSystem().button(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        variant = variant,
    )
}

/** Draws an editable field that reports every text change through [onValueChange]. */
@Composable
public fun WeftTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
) {
    designSystem().textField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        enabled = enabled,
        singleLine = singleLine,
    )
}

/** Draws a binary toggle. */
@Composable
public fun WeftSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    designSystem().switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
    )
}

/** Draws a container for related content, clickable when [onClick] is not `null`. */
@Composable
public fun WeftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    designSystem().card(modifier = modifier, onClick = onClick, content = content)
}

/**
 * Draws a screen frame with the installed design system's scaffold.
 *
 * The frame owns the window-inset policy so no screen has to remember it:
 *
 * ```kotlin
 * WeftScaffold(topBar = { WeftTopBar("Inbox") }) { innerPadding ->
 *     LazyColumn(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) { ... }
 * }
 * ```
 *
 * [contentWindowInsets] defaults to [WindowInsets.safeDrawing], which covers the Android status
 * bar, display cutout, and gesture bar under edge-to-edge and the iOS safe area, so [content] must
 * apply [innerPadding] to its root. A screen with a keyboard uses
 * `Modifier.imePadding()` on its input container; a bottom bar that must clear the gesture bar keeps
 * `navigationBarsPadding()`.
 *
 * @param topBar optional bar above the content, usually a [WeftTopBar].
 * @param bottomBar optional bar below the content.
 * @param snackbarHost optional host for a [WeftSnackbar], placed above the bottom bar and the
 *   bottom safe area.
 * @param contentWindowInsets insets the scaffold keeps clear; [WindowInsets.safeDrawing] by default.
 * @param content screen content; apply the received padding to its root.
 */
@Composable
public fun WeftScaffold(
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    snackbarHost: (@Composable () -> Unit)? = null,
    contentWindowInsets: WindowInsets = WindowInsets.safeDrawing,
    content: @Composable (PaddingValues) -> Unit,
) {
    designSystem().scaffold(
        modifier = modifier,
        topBar = topBar,
        bottomBar = bottomBar,
        snackbarHost = snackbarHost,
        contentWindowInsets = contentWindowInsets,
        content = content,
    )
}

/** Draws a screen's top bar with a title, an optional navigation slot, and actions. */
@Composable
public fun WeftTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    designSystem().topBar(
        title = title,
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
    )
}

/**
 * Draws a screen's top bar from [WeftTopBarItem] data, so the platform can draw the bar itself.
 *
 * ```kotlin
 * WeftTopBar(
 *     title = "Filters",
 *     leading = WeftTopBarItem(DemoIcons.Back, "Back", onClick = onBack),
 *     actions = listOf(WeftTopBarItem(DemoIcons.Search, "Search", onClick = onSearch)),
 * )
 * ```
 *
 * A trailing control can open a menu instead of running an action: pass [WeftTopBarItem.menu] and the
 * control is the screen's overflow (`⋯`), which the platform draws as its own menu where it has one.
 *
 * A screen that names itself in two lines passes [subtitle]: the bar draws it under the title at the
 * caption size, one line, and the bar grows to fit it. A blank line is rejected here rather than
 * drawn, because the height rule reads whether a subtitle is present.
 *
 * On iOS 26 the bar is the system's Liquid Glass material; elsewhere it is the design system's own
 * row, drawn from the same items. A screen that needs an arbitrary composable in the bar keeps
 * [WeftTopBar] with slots.
 *
 * @param leading the leading control, or `null` for none.
 * @param actions trailing controls, in the order listed, laid out from the trailing end.
 * @param subtitle the second line under the title, or `null` for a single-line bar.
 */
@Composable
public fun WeftTopBar(
    title: String,
    leading: WeftTopBarItem?,
    actions: List<WeftTopBarItem> = emptyList(),
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    require(subtitle == null || subtitle.isNotBlank()) {
        "A Weft top bar subtitle must not be blank; pass null for a single-line bar."
    }
    designSystem().topBar(
        title = title,
        leading = leading,
        actions = actions,
        subtitle = subtitle,
        modifier = modifier,
    )
}

/** Draws a divider line between content. */
@Composable
public fun WeftDivider(modifier: Modifier = Modifier) {
    designSystem().divider(modifier)
}

/**
 * Draws a background surface.
 *
 * @param color an explicit fill, or [Color.Unspecified] for the design system's surface color.
 * @param shape an explicit shape, or `null` for the design system's medium shape.
 */
@Composable
public fun WeftSurface(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    shape: Shape? = null,
    content: @Composable () -> Unit,
) {
    designSystem().surface(modifier = modifier, color = color, shape = shape, content = content)
}

/** Resolves the installed design system, failing with the registry's missing-plugin error. */
@Composable
internal fun designSystem(): WeftDesignSystem = LocalWeft.current.get<WeftDesignSystem>()
