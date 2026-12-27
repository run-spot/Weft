package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shortest side of a glass button's touch target.
 *
 * A floating control is meant to be pressed with a thumb while the other hand holds the phone, so
 * it keeps the 44 pt minimum Apple asks of every control. The UIKit button fills the height Compose
 * reserves, and the same figure decides that height in the façade's `WeftGlassButtonMetrics`.
 */
internal val MontageGlassButtonMinHeight: Dp = 44.dp

/**
 * Horizontal padding around a glass button's label.
 *
 * One point more than the 16 dp a Compose button keeps, because the label is measured by Compose but
 * drawn by UIKit: the two text shapers disagree by a fraction of a point, and the slack keeps UIKit
 * from truncating a label Compose measured as fitting.
 */
internal val MontageGlassButtonHorizontalPadding: Dp = 17.dp

/** Vertical padding around a glass button's label. */
internal val MontageGlassButtonVerticalPadding: Dp = 10.dp

/**
 * Draws a button with the platform's own glass material, and reports whether it did.
 *
 * The material sits above the Compose canvas, so the label, the tap, and the accessibility element
 * are UIKit's. The caller draws its Compose button - the `WeftButtonVariant.Secondary` look - when
 * this answers `false`, which is every platform except iOS 26 and newer.
 *
 * - `iosMain` answers `true` only when the `WeftGlassKit` façade reports the glass material; its
 *   Compose box reserves the label's size first, so the overlay never changes the layout.
 * - Android, Desktop, and Web answer `false`: a floating button there is the Compose one.
 */
@Composable
internal expect fun WeftGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
): Boolean


@Composable
internal expect fun WeftGlassIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
): Boolean
