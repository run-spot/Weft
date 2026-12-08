package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.WeftNavItem

/**
 * Height of the destination strip the Montage bar shows, above the bottom safe-area inset.
 *
 * Both bar paths share it: the Compose strip draws at this height, and the iOS glass bar puts its
 * icon and label row in the same 56 points so the two leave the screen the same amount of content.
 */
internal val MontageBottomBarHeight: Dp = 56.dp

/**
 * Draws the bottom bar with the platform's own glass material, and reports whether it did.
 *
 * Every platform keeps the Compose bar from [MontageDesignSystem]; this hook exists so iOS 26 and
 * newer can draw the destination strip as a `UIGlassEffect` material above the Compose canvas,
 * where it refracts the screen behind it. The platform without that material answers `false`, and
 * the caller draws its Compose bar unchanged.
 *
 * - `iosMain` answers `true` only when the `WeftGlassKit` façade reports the glass material and
 *   every icon converted to a template image; otherwise `false`.
 * - Android, Desktop, and Web answer `false`: their bars keep the Compose strip.
 */
@Composable
internal expect fun WeftGlassBottomBar(
    items: List<WeftNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
): Boolean
