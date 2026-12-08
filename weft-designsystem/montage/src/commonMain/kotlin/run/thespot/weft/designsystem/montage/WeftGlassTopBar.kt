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
 */
@Composable
internal expect fun WeftGlassTopBar(
    title: String,
    leading: WeftTopBarItem?,
    actions: List<WeftTopBarItem>,
    modifier: Modifier,
): Boolean
