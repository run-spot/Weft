package run.thespot.weft.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Draws one row of a list: a headline, optional supporting text, side slots, and its decorations.
 *
 * A Korean screen builds a list almost entirely from these rows: an order, a saved place, a
 * setting, a menu entry. Drawn by hand, the row's height (8/12/16 dp of vertical padding), its
 * chevron, and its separator diverged from app to app, so the row is a component instead.
 *
 * ```kotlin
 * WeftListItem(
 *     headline = "Delivery address",
 *     supporting = "110 Sejong-daero, Jung-gu, Seoul",
 *     showsChevron = true,
 *     onClick = { openAddresses() },
 * )
 * ```
 *
 * @param headline the row's main text, in the [WeftTextRole.Body] style of the installed design
 *   system.
 * @param supporting secondary text under the headline, or `null` for a single-line row.
 * @param leading content before the headline, for example an avatar, an icon, or a status mark.
 * @param trailing content after the headline, before the chevron, for example a value or a switch.
 * @param showsChevron marks the row as one that opens a route.
 * @param divider draws the row's separator.
 * @param onClick the row's action, or `null` for a static row. A static row carries no click
 *   indication and no button role, so a list of read-only values does not tell a screen reader that
 *   anything is tappable.
 */
@Composable
public fun WeftListItem(
    headline: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showsChevron: Boolean = false,
    divider: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    designSystem().listItem(
        headline = headline,
        modifier = modifier,
        supporting = supporting,
        leading = leading,
        trailing = trailing,
        showsChevron = showsChevron,
        divider = divider,
        onClick = onClick,
    )
}

/**
 * Draws a chip that selects or clears one filter value.
 *
 * [selected] is both the visual state and the accessibility state: the installed design system
 * draws the selected fill and reports the chip as selected, so a screen does not pass a colour and
 * a role of its own. An action that submits or navigates is a [WeftButton], not a chip.
 *
 * ```kotlin
 * var nearby by rememberSaveable { mutableStateOf(true) }
 * WeftChip(label = "Nearby", selected = nearby, onClick = { nearby = !nearby })
 * ```
 *
 * @param label the chip's text; it is also what a screen reader announces with the state.
 * @param selected whether the chip is on.
 * @param onClick toggles [selected] in the caller.
 * @param enabled whether the chip reacts to input; a disabled chip keeps its selected state.
 */
@Composable
public fun WeftChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    designSystem().chip(
        label = label,
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
    )
}
