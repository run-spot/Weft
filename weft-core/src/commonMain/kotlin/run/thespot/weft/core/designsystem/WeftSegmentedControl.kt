package run.thespot.weft.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Draws two to five mutually exclusive options as one control, with the caller owning the selection.
 *
 * A segmented control is the shape a screen uses when the choice is small, exclusive, and reads as
 * one unit: a period (today / week / month), a sort order, or a pair of views over the same data.
 * Chips answer the same question when the options are filters that can be set and cleared; a
 * segment is always exactly one of them, so the control draws a single pill rather than a row of
 * independent marks.
 *
 * ```kotlin
 * var period by rememberSaveable { mutableStateOf(0) }
 * WeftSegmentedControl(
 *     options = listOf("Today", "Week", "Month"),
 *     selectedIndex = period,
 *     onSelect = { period = it },
 * )
 * ```
 *
 * The options are text, not a composable slot: UIKit's `UISegmentedControl` takes a title or an
 * image for a segment and never both, so a control that accepted both would silently drop one on
 * iOS. An option that needs a glyph is a different component, the way an action sheet's row that
 * needs an icon belongs in a sheet of list rows.
 *
 * The caller owns the state: [selectedIndex] is the drawn selection and a tap reports the tapped
 * index through [onSelect] without changing anything by itself.
 *
 * @param options the segment titles, left to right, two to five of them.
 * @param selectedIndex the index of the drawn selection.
 * @param onSelect called with the index of the tapped segment; the caller moves the selection.
 * @param enabled `false` draws the control in the disabled colour and ignores taps.
 * @throws IllegalArgumentException when [options] does not hold two to five entries, holds a blank
 *   title, or [selectedIndex] is outside [options].
 */
@Composable
public fun WeftSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    require(options.size in 2..5) {
        "A Weft segmented control shows two to five options, not ${options.size}."
    }
    require(options.none { title -> title.isBlank() }) {
        "A Weft segmented control draws every option's title; one of them is blank."
    }
    require(selectedIndex in options.indices) {
        "selectedIndex $selectedIndex is outside 0 until ${options.size}."
    }
    designSystem().segmentedControl(
        options = options,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        enabled = enabled,
    )
}
