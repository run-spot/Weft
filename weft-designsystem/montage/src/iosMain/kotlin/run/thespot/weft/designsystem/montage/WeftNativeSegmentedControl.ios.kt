@file:OptIn(ExperimentalComposeUiApi::class, ExperimentalForeignApi::class)

package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import kotlinx.cinterop.ExperimentalForeignApi
import run.thespot.weft.core.designsystem.LocalWeftTheme
import kotlinx.cinterop.cValue
import platform.Foundation.NSOperatingSystemVersion
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIAction
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UIControlStateNormal
import platform.UIKit.UIControlStateSelected
import platform.UIKit.UIFont
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UISegmentedControl

/**
 * Draws the segmented control as the system's `UISegmentedControl` on iOS 26 and newer, and reports
 * whether it did.
 *
 * This is the one Liquid Glass component the Kotlin side builds itself. `UISegmentedControl.h`
 * carries no iOS 26 symbol (its header count for the version is zero), so the glass is what the SDK
 * paints on a recompiled app rather than an API to ask for; there is no strong link to guard against
 * and nothing for the `WeftGlassKit` façade to own. On iOS 16 to 25 the same control would draw the
 * pre-glass shape, which is not Montage's, so the hook declines and the leaf draws its own pill.
 *
 * The control is created once per composition so its segments and its tap action survive
 * recomposition; the update block re-describes titles, selection, enabled state, and the token
 * colours. A tap arrives through a `UIAction` handler rather than a target/action pair, so the
 * callback stays a Kotlin lambda and no selector or exported class is involved.
 *
 * `UISegmentedControl` lays itself out, so this path hands it the height the Compose path draws and
 * the width the caller gave the modifier. Its own intrinsic height is not used, which is why a
 * screen's content does not move when the two paths swap.
 */
@Composable
internal actual fun WeftNativeSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    enabled: Boolean,
): Boolean {
    if (!isIos26OrLater()) return false

    val latestOnSelect by rememberUpdatedState(onSelect)
    val holder = remember { SegmentedControlHolder { index -> latestOnSelect(index) } }

    val colors = DesignSystemTheme.colors
    val typography = DesignSystemTheme.typography
    val isDark = LocalWeftTheme.current.isDark
    // Montage's label size carries the token's sp value; a style with no size of its own falls back
    // to 15 points rather than handing UIKit a NaN point size.
    val labelSize = typography.label1Medium.fontSize.value
        .takeIf { size -> size.isFinite() && size > 0f } ?: 15f

    UIKitView(
        factory = { holder.control },
        modifier = modifier
            .height(MontageSegmentedControlHeight)
            .fillMaxWidth(),
        update = { view ->
            view.overrideUserInterfaceStyle = isDark.toUiUserInterfaceStyle()
            holder.update(
                options = options,
                selectedIndex = selectedIndex,
                enabled = enabled,
                labelSize = labelSize.toDouble(),
                labelColor = colors.labelNormal.toUiColor(),
                disabledLabelColor = colors.labelDisable.toUiColor(),
                selectedFillColor = colors.backgroundElevatedNormal.toUiColor(),
            )
        },
        properties = UIKitInteropProperties(placedAsOverlay = true),
    )
    return true
}

/** Whether the running system is iOS 26 or newer, which is where the system control draws glass. */
@OptIn(ExperimentalForeignApi::class)
private fun isIos26OrLater(): Boolean = cValue<NSOperatingSystemVersion> {
    majorVersion = 26
    minorVersion = 0
    patchVersion = 0
}.let { version ->
    NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(version)
}

/**
 * The `UISegmentedControl` a composition keeps, its tap action, and the titles it last drew.
 *
 * The holder exists so the control and its action are created once: a control rebuilt on every
 * recomposition would drop the tap while the finger is on it, and an action added per frame would
 * report one tap several times.
 */
private class SegmentedControlHolder(
    private val onSelect: (Int) -> Unit,
) {
    val control: UISegmentedControl = UISegmentedControl(items = emptyList<Any>())

    /** The titles the control currently carries, so a changed list rebuilds the segments. */
    private var renderedOptions: List<String> = emptyList()

    init {
        control.addAction(
            UIAction.actionWithHandler { _ ->
                // The control reports its own new index; the caller only moves its state, so a tap
                // that UIKit already drew does not need a second update to look selected.
                val index = control.selectedSegmentIndex.toInt()
                if (index >= 0 && index in renderedOptions.indices) onSelect(index)
            },
            UIControlEventValueChanged,
        )
    }

    fun update(
        options: List<String>,
        selectedIndex: Int,
        enabled: Boolean,
        labelSize: Double,
        labelColor: UIColor,
        disabledLabelColor: UIColor,
        selectedFillColor: UIColor,
    ) {
        if (options != renderedOptions) {
            control.removeAllSegments()
            options.forEachIndexed { index, title ->
                control.insertSegmentWithTitle(title, index.toULong(), false)
            }
            renderedOptions = options
        }
        control.enabled = enabled
        // The system tints the whole control with the app's tint colour; the leaf names the fill the
        // selected segment takes, so the control reads as the design system's rather than as a
        // default blue.
        control.selectedSegmentTintColor = selectedFillColor
        val font = UIFont.systemFontOfSize(labelSize)
        val normalColor = if (enabled) labelColor else disabledLabelColor
        val attributes = mapOf<Any?, Any?>(
            NSFontAttributeName to font,
            NSForegroundColorAttributeName to normalColor,
        )
        control.setTitleTextAttributes(attributes, forState = UIControlStateNormal)
        control.setTitleTextAttributes(attributes, forState = UIControlStateSelected)
        if (selectedIndex in options.indices) {
            // `selectedSegmentIndex` is `NSInteger` (a Kotlin `Long`); only the insertion index
            // takes an `NSUInteger`. Widening here to ULong fails the iOS compile.
            control.selectedSegmentIndex = selectedIndex.toLong()
        }
    }
}
