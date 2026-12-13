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
import platform.UIKit.UIControlEventValueChanged
import platform.UIKit.UIColor
import platform.UIKit.UISlider

/**
 * Draws the slider as the system's `UISlider` on iOS 26 and newer, and reports whether it did.
 *
 * This is a Kotlin-built system control, like the segmented control: `UISlider.h` adds exactly two
 * iOS 26 properties and both are optional for a continuous slider — `sliderStyle` only chooses a
 * thumbless playback shape, and `trackConfiguration` carries ticks, a neutral value, and an enabled
 * sub-range — so nothing here names an iOS 26 symbol and there is no strong link to guard against.
 * The glass is what the SDK paints on a recompiled app: the knob becomes a glass bead under the
 * finger. On iOS 16 to 25 the same control draws the pre-glass shape, which is not Montage's, so the
 * hook declines and the leaf keeps its own track.
 *
 * The control is created once per composition, so its value, its touches, and its accessibility
 * element survive recomposition; the update block re-describes the value, the range, the enabled
 * state, and the token colours. Setting `value` from here never sends a change event, so a caller
 * that stores the reported value cannot hear its own write as a second move.
 *
 * `UISlider` sizes itself, so this path hands it the height the Compose path reserves and the width
 * the caller gave the modifier; its own intrinsic height is not used, which is why a screen's content
 * does not move when the two paths swap.
 */
@Composable
internal actual fun WeftNativeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier,
    enabled: Boolean,
): Boolean {
    if (!isLiquidGlassSystem()) return false

    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val holder = remember { SliderHolder { reported -> latestOnValueChange(reported) } }

    val colors = DesignSystemTheme.colors
    val isDark = LocalWeftTheme.current.isDark

    UIKitView(
        factory = { holder.control },
        modifier = modifier
            .height(MontageSliderHeight)
            .fillMaxWidth(),
        update = { view ->
            view.overrideUserInterfaceStyle = isDark.toUiUserInterfaceStyle()
            holder.update(
                value = value,
                valueRange = valueRange,
                enabled = enabled,
                minimumTrackColor = colors.primaryNormal.toUiColor(),
                maximumTrackColor = colors.interactionInactive.toUiColor(),
                thumbColor = colors.staticWhite.toUiColor(),
            )
        },
        properties = UIKitInteropProperties(placedAsOverlay = true),
    )
    return true
}

/** Whether the running system is iOS 26 or newer, which is where a system slider draws glass. */
@OptIn(ExperimentalForeignApi::class)
private fun isLiquidGlassSystem(): Boolean = cValue<NSOperatingSystemVersion> {
    majorVersion = 26
    minorVersion = 0
    patchVersion = 0
}.let { version ->
    NSProcessInfo.processInfo.isOperatingSystemAtLeastVersion(version)
}

/**
 * The `UISlider` a composition keeps, its change action, and the values it last drew.
 *
 * The holder exists for the same reason the segmented control's does: a control rebuilt on every
 * recomposition would drop the touch while the finger is on it, and an action added per frame would
 * report one move several times. The action fires continuously while the finger moves
 * (`isContinuous` defaults to true), which is what [onValueChange] promises.
 */
private class SliderHolder(
    private val onValueChange: (Float) -> Unit,
) {
    val control: UISlider = UISlider()

    /** The range the control currently carries, so a changed range is written only when it moves. */
    private var renderedRange: ClosedFloatingPointRange<Float>? = null

    /** The value this holder last wrote, so a reported move is not written back over itself. */
    private var renderedValue: Float = Float.NaN

    init {
        control.addAction(
            UIAction.actionWithHandler { _ ->
                val reported = control.value
                if (reported.isFinite()) {
                    renderedValue = reported
                    onValueChange(reported)
                }
            },
            UIControlEventValueChanged,
        )
    }

    fun update(
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        enabled: Boolean,
        minimumTrackColor: UIColor,
        maximumTrackColor: UIColor,
        thumbColor: UIColor,
    ) {
        if (renderedRange != valueRange) {
            control.minimumValue = valueRange.start
            control.maximumValue = valueRange.endInclusive
            renderedRange = valueRange
        }
        // A value the caller passed that this control did not report means the caller moved it (a
        // reset, or state restored elsewhere); the value it did report is already drawn by UIKit
        // under the finger, and writing it back would fight a caller that rounds or snaps.
        if (!value.isNaN() && value != renderedValue) {
            control.value = value.coerceIn(valueRange.start, valueRange.endInclusive)
            renderedValue = control.value
        }
        control.enabled = enabled
        // The tint properties are what a pre-26 slider honoured too; on 26 the system keeps its
        // glass and uses these for the filled and unfilled parts of the track.
        control.minimumTrackTintColor = minimumTrackColor
        control.maximumTrackTintColor = maximumTrackColor
        control.thumbTintColor = thumbColor
    }
}
