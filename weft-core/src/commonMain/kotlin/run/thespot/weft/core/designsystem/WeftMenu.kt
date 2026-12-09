package run.thespot.weft.core.designsystem

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One row of a top bar control's menu.
 *
 * A menu is the short list a bar control opens in place: the actions that apply to the screen, the
 * sort order of a list, the overflow of a header. Like [WeftActionSheetItem] it is data rather than a
 * composable slot, because the platform may draw the whole menu itself: the iOS 26 glass bar hands
 * the entries to a `UIMenu`, which draws its own rows, its own material, and its own dismissal, and
 * a composable row cannot be placed inside it.
 *
 * What a row carries is what a system menu can draw. Unlike an action sheet or an alert, a menu
 * draws an image (`UIMenuElement.image`), so [icon] travels to iOS as a template image; a row that
 * needs a subtitle, a switch, or two lines of text belongs in a [WeftBottomSheet] instead, because a
 * menu row is one line on every platform.
 *
 * ```kotlin
 * WeftTopBarItem(
 *     icon = AppIcons.More,
 *     contentDescription = "More",
 *     menu = listOf(
 *         WeftMenuItem("Rename", onClick = { renameOpen = true }),
 *         WeftMenuItem("Remove", onClick = { confirmRemove = true }, destructive = true),
 *     ),
 * )
 * ```
 *
 * @param label the row's text; the caller supplies it in the app's language.
 * @param onClick invoked when the row is chosen. Choosing a row closes the menu; the caller's
 *   handler runs after the menu is on its way out.
 * @param icon the glyph drawn before the label, or `null` for a text-only row. The bar tints it,
 *   like the control icon, so it should be a single-colour mark.
 * @param enabled `false` draws the row in the disabled colour and ignores taps.
 * @param destructive `true` draws the row in the error colour, the way a delete or a remove reads. A
 *   destructive row is never the one a Return key or a menu's default gesture fires.
 * @param selected `true` marks the row as the current choice, which a system menu draws with a check
 *   mark. A menu that offers a choice carries the chosen row this way rather than a second control.
 */
public class WeftMenuItem(
    public val label: String,
    public val onClick: () -> Unit,
    public val icon: ImageVector? = null,
    public val enabled: Boolean = true,
    public val destructive: Boolean = false,
    public val selected: Boolean = false,
)
