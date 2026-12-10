package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import run.thespot.weft.core.designsystem.WeftTopBarItem

/**
 * Height of the top bar's control strip, above the status-bar inset it carries.
 *
 * Both bar paths share it: the Compose bar draws its 56 dp row below the inset, and the iOS glass
 * bar puts its title and controls in the same 56 points, so a screen leaves the content the same
 * amount either way.
 */
internal val MontageTopBarHeight: Dp = 56.dp

/**
 * Height of the same strip when the bar carries a subtitle.
 *
 * A 20 sp title and a 12 sp caption with their line heights do not fit in 56 dp with the row's
 * 8 dp vertical padding, so the strip grows by one caption line and the gap above it. The value
 * is the same on both bar paths, and it is a proposal until it is measured on a device: the
 * Compose row and `WeftGlassTopBarMetrics.barHeight(subtitle:)` must always carry the same number.
 */
internal val MontageTopBarHeightWithSubtitle: Dp = 64.dp

/** Height of the bar's strip for a bar that carries [subtitle] or for a single-line bar. */
internal fun montageTopBarHeight(subtitle: String?): Dp =
    if (subtitle.isNullOrBlank()) MontageTopBarHeight else MontageTopBarHeightWithSubtitle

/**
 * Draws the top bar with the platform's own glass material, and reports whether it did.
 *
 * Every platform keeps the Compose bar from [MontageDesignSystem]; this hook exists so iOS 26 and
 * newer can draw the bar as a `UIGlassEffect` material above the Compose canvas, where it refracts
 * the screen behind it. The platform without that material answers `false`, and the caller draws
 * its Compose bar unchanged.
 *
 * The bar is drawn from [WeftTopBarItem] data rather than slots: content inside a glass material is
 * UIKit's, so the items' icons rasterize to template images and the façade draws the title, the
 * icons, the taps, and the accessibility elements.
 *
 * - `iosMain` answers `true` only when the `WeftGlassKit` façade reports the glass material and
 *   every icon converted to a template image; otherwise `false`.
 * - Android, Desktop, and Web answer `false`: their bars keep the Compose row.
 *
 * [subtitle] is the bar's second line, or `null` for a single-line bar; the path that draws it is
 * taller by one caption line, so both answers keep the same height.
 */
@Composable
internal expect fun WeftGlassTopBar(
    title: String,
    leading: WeftTopBarItem?,
    actions: List<WeftTopBarItem>,
    subtitle: String?,
    modifier: Modifier,
): Boolean
