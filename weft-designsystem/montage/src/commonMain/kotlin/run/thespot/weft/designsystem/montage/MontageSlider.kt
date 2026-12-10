package run.thespot.weft.designsystem.montage

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanted.android.wanted.design.theme.DesignSystemTheme

/**
 * Height the Compose slider reserves, including the thumb's room above and below the track.
 *
 * The iOS 26 system slider lays itself out from its own thumb and track, so this path keeps the same
 * height the system control needs: a screen that switched systems would otherwise move the content
 * under the slider by a few points. The number is the smallest that keeps a 20 dp thumb inside a
 * 44 dp-ish target while leaving the track visually centred.
 */
internal val MontageSliderHeight: Dp = 32.dp

/** Diameter of the Compose slider's thumb, in dp. */
internal val MontageSliderThumbSize: Dp = 20.dp

/** Thickness of the Compose slider's track, in dp. */
internal val MontageSliderTrackHeight: Dp = 4.dp

/** Thickness of the ring drawn around the Compose slider's thumb, in dp. */
internal val MontageSliderThumbStroke: Dp = 2.dp

/**
 * The Compose slider: a 4 dp track with a 20 dp thumb, drawn with foundation primitives because
 * Montage 0.0.13 publishes no slider.
 *
 * The caller owns the value, so this composable draws [value]'s position on [valueRange] and reports
 * a new value on every move: a tap anywhere on the track jumps the thumb there and a drag reports
 * each position under the finger. Positions are read from the pointer's own x rather than summed
 * from drag deltas, so a caller that rounds or snaps the value it stores cannot make the thumb drift
 * away from the finger.
 *
 * The control is not a focus target of its own: accessibility services read a
 * [ProgressBarRangeInfo] with the current value and the range, which is what a slider is — a value
 * between two bounds — and the thumb carries no label because the screen names the value it is
 * setting in its own text.
 */
@Composable
internal fun MontageSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier,
    enabled: Boolean,
) {
    val colors = DesignSystemTheme.colors
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val span = valueRange.endInclusive - valueRange.start
    val fraction = if (span > 0f) ((value - valueRange.start) / span).coerceIn(0f, 1f) else 0f
    var widthPx by remember { mutableIntStateOf(0) }

    val activeColor = if (enabled) colors.primaryNormal else colors.interactionDisable
    val restColor = if (enabled) colors.interactionInactive else colors.interactionDisable
    val thumbFill = if (enabled) colors.staticWhite else colors.backgroundElevatedNormal

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(MontageSliderHeight)
            .onSizeChanged { size -> widthPx = size.width }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = valueRange.start + fraction * span,
                    range = valueRange,
                )
                if (!enabled) disabled()
            }
            // Two detectors in two modifiers: the tap detector covers a tap anywhere on the track
            // and the drag detector covers a thumb drag. Whichever recognises the gesture first
            // consumes it, so one touch never reports twice.
            .pointerInput(enabled, valueRange, widthPx) {
                if (!enabled || widthPx <= 0) return@pointerInput
                val thumbPx = MontageSliderThumbSize.toPx() / 2
                detectTapGestures { offset ->
                    latestOnValueChange(sliderValueAt(offset.x, widthPx, valueRange, thumbPx))
                }
            }
            .pointerInput(enabled, valueRange, widthPx) {
                if (!enabled || widthPx <= 0) return@pointerInput
                val thumbPx = MontageSliderThumbSize.toPx() / 2
                detectDragGestures(
                    onDragStart = { offset ->
                        latestOnValueChange(sliderValueAt(offset.x, widthPx, valueRange, thumbPx))
                    },
                    onDrag = { change, _ ->
                        latestOnValueChange(sliderValueAt(change.position.x, widthPx, valueRange, thumbPx))
                    },
                )
            },
    ) {
        val thumbRadiusPx = MontageSliderThumbSize.toPx() / 2
        val centerY = size.height / 2
        val startX = thumbRadiusPx
        val endX = size.width - thumbRadiusPx
        val thumbCenterX = startX + (endX - startX) * fraction
        val trackPx = MontageSliderTrackHeight.toPx()
        drawLine(
            color = restColor,
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = trackPx,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = activeColor,
            start = Offset(startX, centerY),
            end = Offset(thumbCenterX, centerY),
            strokeWidth = trackPx,
            cap = StrokeCap.Round,
        )
        val strokePx = MontageSliderThumbStroke.toPx()
        drawCircle(color = thumbFill, radius = thumbRadiusPx, center = Offset(thumbCenterX, centerY))
        drawCircle(
            color = activeColor,
            radius = thumbRadiusPx - strokePx / 2,
            center = Offset(thumbCenterX, centerY),
            style = Stroke(width = strokePx),
        )
    }
}

/**
 * The value at [x] on a track [widthPx] wide whose thumb never crosses either end.
 *
 * The thumb's own radius is cut from both ends of the track, so the centre of the thumb reaches the
 * first and last value exactly at the edges of the control instead of half a thumb beyond them — the
 * geometry a system slider uses, and the reason the resolved position is clamped rather than
 * extrapolated.
 */
private fun sliderValueAt(
    x: Float,
    widthPx: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    thumbRadiusPx: Float,
): Float {
    val trackPx = (widthPx - 2 * thumbRadiusPx).coerceAtLeast(1f)
    val offset = (x - thumbRadiusPx).coerceIn(0f, trackPx)
    return valueRange.start + (offset / trackPx) * (valueRange.endInclusive - valueRange.start)
}
