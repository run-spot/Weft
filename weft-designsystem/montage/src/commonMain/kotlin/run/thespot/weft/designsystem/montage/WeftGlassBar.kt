package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.WeftNavItem

/**
 * Height of the destination strip the Compose bar shows, above the bottom safe-area inset.
 *
 * Only the Compose bar uses it: a 56 dp strip with the gesture-bar inset below, reaching both
 * window edges. The iOS 26 glass bar is not this shape — it is the system's floating capsule, 62 pt
 * tall and 21 pt above the window's bottom edge — so it reserves its own height, reported by the
 * `WeftGlassKit` façade's `heightWithBottomInset:`, instead of borrowing this one. The two bars
 * leaving the screen different amounts of content is deliberate: Apple's own tab bar floats too.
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
