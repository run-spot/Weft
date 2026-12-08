package run.thespot.weft.core.designsystem

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * Draws a sheet that stays on screen below its content instead of covering it.
 *
 * This is the sheet a map screen uses: the map keeps receiving taps and drags around the sheet, so
 * there is no scrim, no tap-outside dismissal, and no back interception — back still navigates the
 * screen. The sheet rests either collapsed, showing [peekHeight] from the bottom edge, or expanded,
 * showing all of its content, and it is dragged between the two. Which one it rests at is the
 * caller's state: the sheet reports a completed drag through [onExpandedChange] and never changes
 * the mode on its own.
 *
 * ```kotlin
 * var expanded by remember { mutableStateOf(false) }
 * Box(Modifier.fillMaxSize()) {
 *     MapSurface(Modifier.fillMaxSize())
 *     WeftPersistentSheet(
 *         expanded = expanded,
 *         onExpandedChange = { expanded = it },
 *         modifier = Modifier.align(Alignment.BottomCenter),
 *     ) {
 *         WeftText("Nearby", role = WeftTextRole.Title)
 *         WeftText("4 places within 500 m", role = WeftTextRole.Caption)
 *     }
 * }
 * ```
 *
 * The sheet draws the installed design system's surface with its large shape and its handle in the
 * outline color, so it looks native with every leaf. It measures its content and slides down by
 * `content height - peekHeight`, which keeps the visible band the same for short and long content.
 *
 * Place it over the map inside the same `Box`, aligned to the bottom: the sheet occupies only its
 * own bounds, so everything outside it still reaches the map. A modal surface is [WeftBottomSheet].
 *
 * A vertical drag anywhere on the sheet moves it, which a scrolling child inside the sheet competes
 * for: a list long enough to scroll needs its own drag handling (a known limit of v1).
 *
 * @param expanded whether the sheet shows all of its content instead of the [peekHeight] band.
 * @param onExpandedChange called with the mode a released drag settled on; the caller keeps the
 *   state and passes it back through [expanded].
 * @param peekHeight height of the band left visible above the bottom edge when collapsed, measured
 *   from the bottom of the screen; it includes the navigation-bar inset.
 * @param content sheet content, laid out in a column above the gesture bar.
 */
@Composable
public fun WeftPersistentSheet(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    peekHeight: Dp = 96.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    require(peekHeight >= 0.dp) {
        "A Weft persistent sheet needs a peek height of zero or more; was $peekHeight."
    }

    val theme = LocalWeftTheme.current
    val density = LocalDensity.current
    var contentHeight by remember { mutableStateOf(0.dp) }
    var drag by remember { mutableStateOf(0.dp) }
    var dragging by remember { mutableStateOf(false) }

    val travel = sheetTravel(peekHeight, contentHeight)
    val resting = sheetOffset(peekHeight, contentHeight, expanded)

    // The offset follows the finger with no animation while the drag is in progress, and animates
    // from wherever the finger left it to the resting offset of the caller's state afterwards.
    val target = (resting + drag).coerceIn(0.dp, travel)
    val currentOffset by animateDpAsState(
        targetValue = target,
        animationSpec = if (dragging) snap() else spring(),
        label = "WeftPersistentSheetOffset",
    )

    val dragState = rememberDraggableState { delta ->
        val deltaDp = with(density) { delta.toDp() }
        // Clamp to the two anchors so a drag cannot pull the sheet past either rest position.
        drag = (drag + deltaDp).coerceIn(-resting, travel - resting)
    }

    WeftSurface(
        modifier = modifier
            .fillMaxWidth()
            .offset { IntOffset(0, currentOffset.roundToPx()) }
            .onSizeChanged { size ->
                with(density) { contentHeight = size.height.toDp() }
            }
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                enabled = travel > 0.dp,
                onDragStarted = {
                    dragging = true
                    drag = 0.dp
                },
                onDragStopped = {
                    val settled = settleSheetOffset(
                        peekHeight = peekHeight,
                        total = contentHeight,
                        drag = drag,
                        expanded = expanded,
                    )
                    dragging = false
                    drag = 0.dp
                    if (settled != expanded) onExpandedChange(settled)
                },
            )
            .semantics {
                stateDescription = if (expanded) EXPANDED_STATE else COLLAPSED_STATE
                customActions = listOf(
                    if (expanded) {
                        CustomAccessibilityAction(COLLAPSE_ACTION) {
                            onExpandedChange(false)
                            true
                        }
                    } else {
                        CustomAccessibilityAction(EXPAND_ACTION) {
                            onExpandedChange(true)
                            true
                        }
                    },
                )
            },
        color = theme.colors.surface,
        shape = theme.shapes.large,
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = theme.spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(theme.shapes.pill)
                        .background(theme.colors.outline)
                        .size(width = HANDLE_WIDTH, height = HANDLE_HEIGHT),
                )
            }
            content()
        }
    }
}

/**
 * Distance between the collapsed and the expanded rest position of a persistent sheet.
 *
 * A sheet whose content is shorter than [peekHeight] has nowhere to travel, so the result is
 * `0.dp` rather than a negative distance.
 */
internal fun sheetTravel(peekHeight: Dp, contentHeight: Dp): Dp =
    (contentHeight - peekHeight).coerceAtLeast(0.dp)

/**
 * How far a persistent sheet rests below its expanded position for [expanded].
 *
 * `0.dp` is the expanded position and [sheetTravel] the collapsed one, so the caller's state alone
 * decides the target the sheet animates to.
 */
internal fun sheetOffset(peekHeight: Dp, contentHeight: Dp, expanded: Boolean): Dp =
    if (expanded) 0.dp else sheetTravel(peekHeight, contentHeight)

/**
 * Decides which mode a released drag settles on.
 *
 * [drag] is the accumulated drag distance with a downward pull positive, so pulling up is negative;
 * the sheet changes mode once the pull passes half of its travel, and keeps the caller's mode below
 * that. A sheet with no travel keeps [expanded] whatever the drag was.
 */
internal fun settleSheetOffset(
    peekHeight: Dp,
    total: Dp,
    drag: Dp,
    expanded: Boolean,
): Boolean {
    val travel = sheetTravel(peekHeight, total)
    if (travel == 0.dp) return expanded
    val threshold = travel / 2
    return if (expanded) drag < threshold else -drag >= threshold
}

private const val EXPANDED_STATE = "Expanded"
private const val COLLAPSED_STATE = "Collapsed"
private const val EXPAND_ACTION = "Expand"
private const val COLLAPSE_ACTION = "Collapse"
private val HANDLE_WIDTH: Dp = 32.dp
private val HANDLE_HEIGHT: Dp = 2.dp
