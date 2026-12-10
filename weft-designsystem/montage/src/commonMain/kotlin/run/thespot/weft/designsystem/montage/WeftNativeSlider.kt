package run.thespot.weft.designsystem.montage

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Draws the slider with the platform's own control, and reports whether it did.
 *
 * Only iOS 26 and newer answer `true`, and only because that is where the system's slider is drawn in
 * the same Liquid Glass language as the rest of the platform's controls: its knob turns to glass under
 * the finger, which is the one thing a Compose slider cannot fake, and the track adopts the system's
 * metrics. On iOS 16 to 25 the system's shape is the pre-glass one, so Montage's own track is the right
 * answer there.
 *
 * Unlike the glass hooks this does not ask for a material. `UISlider`'s two iOS 26 additions
 * (`sliderStyle` and `trackConfiguration`) are both optional: a continuous slider needs neither, and
 * its header carries no other iOS 26 symbol, so the glass arrives with the recompile and the Kotlin
 * side may create the control itself. The gate is the system version rather than a façade, and the
 * only time this hook needs the Swift façade is a `steps` value, whose tick configuration is a type
 * that exists only in iOS 26.
 *
 * Every other platform answers `false` and keeps the Compose slider.
 */
@Composable
internal expect fun WeftNativeSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier,
    enabled: Boolean,
): Boolean
