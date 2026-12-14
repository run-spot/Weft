package run.thespot.weft.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * One destination of [WeftBottomNavigation].
 *
 * Every item carries both a label and an icon. A Korean bottom bar labels all of its destinations
 * (home, search, orders, my, all), and the two native bars the leaves delegate to — Material 3 and
 * MIUIX — both take an icon, so an icon-less destination is not something the contract could draw
 * the same way on every leaf.
 *
 * A destination may also carry a [badge]: a short mark drawn on its icon, which a Korean app uses
 * for a count it already knows — orders waiting, messages unread, items in a cart. The mark is
 * display text, not a number, because the two native bars take it as text: UIKit's `badgeValue` is
 * a `String` it draws as given, and the Korean guidance that caps a count ("99+") and allows a
 * mark on at most two destinations belongs to the screen that knows the count. The bar never
 * parses, rounds, or limits the string.
 *
 * @param label the destination's name, drawn under the icon and announced by a screen reader.
 * @param icon the destination's mark, drawn above the label in the leaf's tint.
 * @param enabled whether the destination reacts to input; a disabled item stays visible and keeps
 *   its selected state.
 * @param badge a short mark drawn on the icon — a count, a capped count, or one word — or `null`
 *   for no mark. A screen reader announces it together with [label], so it must not repeat the
 *   label's own words; the screen keeps any wording, cap, or rounding.
 */
public data class WeftNavItem(
    public val label: String,
    public val icon: ImageVector,
    public val enabled: Boolean = true,
    public val badge: String? = null,
)

/**
 * Draws a bottom navigation bar of two to five destinations.
 *
 * The bar is the app's primary route switch, so the screen owns its state: [selectedIndex] says
 * which destination is current, and a tap reports the tapped index through [onSelect] without
 * changing anything by itself. Two to five items and an in-range [selectedIndex] are checked here,
 * before the installed design system is reached, because a bar of one or six items is a
 * screen-design error rather than a runtime state.
 *
 * ```kotlin
 * var tab by rememberSaveable { mutableStateOf(0) }
 * WeftBottomNavigation(
 *     items = listOf(
 *         WeftNavItem(label = "Home", icon = HomeIcon),
 *         WeftNavItem(label = "Orders", icon = OrdersIcon),
 *         WeftNavItem(label = "My", icon = MyIcon),
 *     ),
 *     selectedIndex = tab,
 *     onSelect = { tab = it },
 * )
 * ```
 *
 * Icons are `ImageVector`s: `WeftIcons` in this module ships the basic set, and a screen may still
 * build or import its own vector. When `WeftIcon` lands as a named type, this contract is expected to
 * take that type instead.
 * A [WeftNavItem.badge] travels with its item: the leaf draws it on the icon and announces it with
 * the label, and a bar that cannot draw one still switches destinations exactly the same way.
 *
 * @param items the destinations, left to right, two to five of them.
 * @param selectedIndex the index of the drawn selection.
 * @param onSelect called with the index of the tapped destination; the caller moves the selection.
 * @throws IllegalArgumentException when [items] does not hold two to five entries or
 *   [selectedIndex] is outside [items].
 */
@Composable
public fun WeftBottomNavigation(
    items: List<WeftNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(items.size in 2..5) {
        "A Weft bottom navigation shows two to five items, not ${items.size}."
    }
    require(selectedIndex in items.indices) {
        "selectedIndex $selectedIndex is outside 0 until ${items.size}."
    }
    designSystem().bottomNavigation(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
    )
}
