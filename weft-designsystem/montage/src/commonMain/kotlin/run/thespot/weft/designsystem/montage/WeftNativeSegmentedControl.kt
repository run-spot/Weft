package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Height of the segmented control the Compose path draws, including its pills' padding.
 *
 * The iOS 26 system control lays itself out from its own type and padding, so the two paths reserve
 * the same 32 points the Compose bar draws: a screen that switched systems would otherwise move the
 * content under it by a few points.
 */
internal val MontageSegmentedControlHeight: Dp = 32.dp

/**
 * Draws the segmented control with the platform's own control, and reports whether it did.
 *
 * Only iOS 26 and newer answer `true`, and only because that is where the system's segmented control
 * is drawn in the same Liquid Glass language as the rest of the platform's controls: on iOS 16 to 25
 * the system's shape is the pre-glass one and Montage's own pill is the right answer. Every other
 * platform answers `false` and keeps the Compose control.
 *
 * Unlike the glass hooks this does not ask for a material: `UISegmentedControl` carries no iOS 26 API
 * of its own (its header is at version 0 for iOS 26), so the glass arrives with the recompile and the
 * Kotlin side may create the control itself. The gate is the system version, not a façade.
 */
@Composable
internal expect fun WeftNativeSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
): Boolean
