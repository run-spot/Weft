package run.thespot.weft.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Draws one continuous value on [valueRange], with the caller owning the value.
 *
 * A slider is the shape a screen uses for a value it cannot list: a search radius on a map, a price
 * ceiling in a filter, a caption size in a settings row. Chips and a segmented control choose
 * between named options; a slider chooses a point between two numbers, so it takes the numbers
 * themselves rather than labels.
 *
 * ```kotlin
 * var radiusMetres by rememberSaveable { mutableStateOf(1_000f) }
 * WeftSlider(
 *     value = radiusMetres,
 *     onValueChange = { radiusMetres = it },
 *     valueRange = 100f..5_000f,
 * )
 * ```
 *
 * The caller owns the value: every move under the finger reports the new value through
 * [onValueChange] and the control draws the value it was given, so a screen can round, snap, or
 * ignore a move before it stores one.
 *
 * A value outside [valueRange], or one that is not a number, is drawn at the nearest end of the
 * range rather than rejected: the platform controls pin their own value the same way (`UISlider`'s
 * `value` is documented as pinned to min/max), and a caller that stores each reported value cannot
 * produce one from this control. An empty or reversed range *is* a screen-design error and fails
 * here, before a leaf is reached.
 *
 * v1 is continuous and has no steps. A discrete slider is a second shape rather than a widened one:
 * iOS 26 expresses it with a tick configuration whose type exists only in that system, so it arrives
 * with its own contract change.
 *
 * @param value the current value, drawn at the nearest end when it falls outside [valueRange].
 * @param onValueChange called with the value under the finger as it moves.
 * @param valueRange the lowest and highest value the track covers; its start is below its end.
 * @param enabled `false` draws the control in the disabled colour and ignores input.
 * @throws IllegalArgumentException when [valueRange] is empty or reversed.
 */
@Composable
public fun WeftSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    require(valueRange.start < valueRange.endInclusive) {
        "A Weft slider needs a valueRange whose start is below its end, not $valueRange."
    }
    designSystem().slider(
        value = if (value.isFinite()) {
            value.coerceIn(valueRange.start, valueRange.endInclusive)
        } else {
            valueRange.start
        },
        onValueChange = onValueChange,
        valueRange = valueRange,
        modifier = modifier,
        enabled = enabled,
    )
}
