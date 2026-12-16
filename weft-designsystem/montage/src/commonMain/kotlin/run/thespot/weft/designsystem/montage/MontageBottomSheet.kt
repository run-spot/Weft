package run.thespot.weft.designsystem.montage

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wanted.android.wanted.design.theme.DesignSystemTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Widest the Compose Montage sheet grows.
 *
 * A phone is narrower than this, so the sheet still meets both edges there. On Web and Desktop
 * the window can be far wider than any sheet content reads well at, so the sheet stops here and
 * centres itself over the scrim instead of stretching edge to edge.
 */
internal val MontageBottomSheetMaxWidth: Dp = 640.dp

/** Downward pull that dismisses the sheet on release, however tall the sheet is. */
internal val MontageBottomSheetDismissDistance: Dp = 120.dp

/** Downward fling speed that dismisses the sheet even on a shorter pull. */
internal const val MontageBottomSheetDismissVelocityDpPerSecond: Float = 900f

/** Shortest pull a fling still needs, so a fast upward-then-down jitter cannot dismiss. */
internal val MontageBottomSheetFlingDistance: Dp = 24.dp

/**
 * Width the sheet takes inside a container [containerWidth] wide: the container's own width on a
 * phone, [MontageBottomSheetMaxWidth] once the window outgrows it.
 */
internal fun montageBottomSheetWidth(containerWidth: Dp): Dp =
    containerWidth.coerceAtMost(MontageBottomSheetMaxWidth)

/**
 * Decides whether a released handle drag dismisses the sheet.
 *
 * [drag] is the downward pull with downward positive. The sheet dismisses once the pull reaches
 * [MontageBottomSheetDismissDistance], or a third of a shorter sheet's height, or when the release
 * is a downward fling past [MontageBottomSheetFlingDistance]. Anything else springs back.
 */
internal fun montageBottomSheetShouldDismiss(
    drag: Dp,
    sheetHeight: Dp,
    velocityDpPerSecond: Float,
): Boolean {
    if (drag <= 0.dp) return false
    val threshold = if (sheetHeight > 0.dp) {
        minOf(MontageBottomSheetDismissDistance, sheetHeight / 3)
    } else {
        MontageBottomSheetDismissDistance
    }
    if (drag >= threshold) return true
    return drag >= MontageBottomSheetFlingDistance &&
        velocityDpPerSecond >= MontageBottomSheetDismissVelocityDpPerSecond
}

/**
 * The Compose Montage bottom sheet: a scrim, a centred sheet capped at
 * [MontageBottomSheetMaxWidth], and a handle the user drags down to dismiss.
 *
 * The drag lives on the handle row rather than the whole sheet, so a scrolling list or a text
 * field inside the content keeps its own vertical gestures; the handle is the affordance Montage
 * draws for exactly this. Releasing past the threshold in [montageBottomSheetShouldDismiss]
 * slides the sheet off the bottom edge and then calls [onDismissRequest]; releasing short of it
 * springs the sheet back. A tap on the scrim dismisses at once, as before.
 *
 * This is the fallback every platform without the iOS glass sheet draws, Web included: the width
 * cap is what keeps a wide browser window from stretching the sheet across the whole page.
 */
@Composable
internal fun MontageBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = DesignSystemTheme.colors
    // montage-kmp 0.0.13 defines `materialDimmer` as an opaque dark token rather than a
    // translucent scrim; clamp high-alpha values so the underlying screen stays visible.
    val scrimColor = if (colors.materialDimmer.alpha >= 0.85f) {
        colors.materialDimmer.copy(alpha = 0.52f)
    } else {
        colors.materialDimmer
    }
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val latestOnDismiss by rememberUpdatedState(onDismissRequest)
    val offsetPx = remember { Animatable(0f) }
    var sheetHeightPx by remember { mutableIntStateOf(0) }

    val dragState = rememberDraggableState { delta ->
        scope.launch {
            offsetPx.snapTo((offsetPx.value + delta).coerceAtLeast(0f))
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // The scrim fades with the drag, so pulling the sheet down already shows the screen
        // coming back before the release decides.
        val scrimAlpha = if (sheetHeightPx > 0) {
            (1f - offsetPx.value / sheetHeightPx).coerceIn(0f, 1f)
        } else {
            1f
        }
        // The scrim is a sibling below the sheet, so a tap on the sheet never reaches it.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(scrimAlpha)
                .background(scrimColor)
                .clickable(onClick = onDismissRequest),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .width(montageBottomSheetWidth(maxWidth))
                .offset { IntOffset(0, offsetPx.value.roundToInt()) }
                .onSizeChanged { sheetHeightPx = it.height }
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(colors.backgroundElevatedNormal)
                .navigationBarsPadding(),
        ) {
            // The handle row is the drag target: a full-width, 32 dp tall strip around the pill,
            // so the pull does not need pixel aim, and content below keeps its own gestures.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            val drag = with(density) { offsetPx.value.toDp() }
                            val sheetHeight = with(density) { sheetHeightPx.toDp() }
                            val velocityDpPerSecond = velocity / density.density
                            scope.launch {
                                if (montageBottomSheetShouldDismiss(drag, sheetHeight, velocityDpPerSecond)) {
                                    offsetPx.animateTo(
                                        targetValue = sheetHeightPx.toFloat(),
                                        animationSpec = tween(durationMillis = 220),
                                    )
                                    latestOnDismiss()
                                } else {
                                    offsetPx.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(),
                                    )
                                }
                            }
                        },
                    )
                    .semantics {
                        contentDescription = "Drag down to dismiss"
                        customActions = listOf(
                            CustomAccessibilityAction("Dismiss") {
                                latestOnDismiss()
                                true
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(percent = 50))
                        .background(colors.lineNormalNeutral)
                        .size(width = 36.dp, height = 4.dp),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
                content = content,
            )
        }
    }
}
