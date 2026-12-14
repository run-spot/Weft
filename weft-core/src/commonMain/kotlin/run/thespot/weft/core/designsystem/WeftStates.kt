package run.thespot.weft.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Draws a placeholder that animates while the real content loads.
 *
 * The skeleton is one primitive on purpose: a grey rounded rectangle with a shimmer. A screen sets
 * its size, count, and layout with [modifier] and a `Column` or `Row`, so a card's skeleton and a
 * row's skeleton stay the same primitive and differ only in geometry. The placeholder announces
 * nothing to accessibility services; a screen that owes the reader a loading message shows a
 * [WeftStateView] or a text of its own.
 *
 * A skeleton animates only when motion is allowed: an app that sets
 * [WeftDesignSystemConfig.reduceMotion] gets the same shape at a fixed alpha, because a pulsing
 * placeholder is exactly the kind of motion a reader who asked for less of it should not get.
 *
 * ```kotlin
 * Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
 *     repeat(3) { WeftSkeleton(Modifier.fillMaxWidth().height(56.dp)) }
 * }
 * ```
 */
@Composable
public fun WeftSkeleton(modifier: Modifier = Modifier) {
    designSystem().skeleton(modifier)
}

/**
 * Draws an empty, error, or offline state: a title, optional body, and one or two actions.
 *
 * The state is what a screen shows where its content would be. `WeftStateView` keeps the shape of
 * that screen the same in every app: the title, the explanation, and the way out, in one order. At
 * most two actions are drawn, the first is the primary one, and a state with nothing to do passes
 * `null` for both labels.
 *
 * ```kotlin
 * WeftStateView(
 *     title = "Nothing here yet",
 *     body = "Saved places appear here after you save one.",
 *     actionLabel = "Find a place",
 *     onAction = { navigateToSearch() },
 * )
 * ```
 *
 * @param body one or two sentences of explanation; implementations truncate it after two lines.
 * @param actionLabel the primary action's label, or `null` when the state offers no action.
 * @param secondaryActionLabel the alternative action's label, drawn with less emphasis.
 */
@Composable
public fun WeftStateView(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    secondaryActionLabel: String? = null,
    onSecondaryAction: () -> Unit = {},
) {
    designSystem().stateView(
        title = title,
        body = body,
        actionLabel = actionLabel,
        onAction = onAction,
        secondaryActionLabel = secondaryActionLabel,
        onSecondaryAction = onSecondaryAction,
        modifier = modifier,
    )
}

/**
 * Draws an empty, error, or offline state with a mark above its title.
 *
 * The icon is what turns a bare "Nothing here yet" into a state a reader recognises before reading:
 * a calendar for no trips, a warning for an offline wait. Pass a [WeftIcons] value — the set ships
 * with Weft, so an app needs no icon dependency for the states every screen has.
 *
 * @param icon the mark drawn above [title], or `null` for a text-only state.
 * @param body one or two sentences of explanation; implementations truncate it after two lines.
 * @param actionLabel the primary action's label, or `null` when the state offers no action.
 * @param secondaryActionLabel the alternative action's label, drawn with less emphasis.
 */
@Composable
public fun WeftStateView(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    icon: ImageVector?,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    secondaryActionLabel: String? = null,
    onSecondaryAction: () -> Unit = {},
) {
    designSystem().stateView(
        title = title,
        body = body,
        icon = icon,
        actionLabel = actionLabel,
        onAction = onAction,
        secondaryActionLabel = secondaryActionLabel,
        onSecondaryAction = onSecondaryAction,
        modifier = modifier,
    )
}

/**
 * Covers [content] with a dimmed loading overlay while [visible] is true.
 *
 * This is the refresh shape, not the cold-entry shape: the reader keeps the screen they were on
 * and the wait is drawn on top of it. A screen with nothing drawn yet shows a skeleton instead, and
 * [WeftScreenStateHost] chooses between the two from one state model.
 *
 * The overlay dims with [WeftStateTiming.OverlayScrimAlpha] and draws a determinate indicator when
 * [progress] is a number and an indeterminate one when it is `null`. It never eats the taps of the
 * content beneath it: a refresh shows what is happening, and the reader who wants to leave still can.
 *
 * @param visible whether the overlay is drawn; `false` draws [content] alone.
 * @param progress completion in `0f..1f`, or `null` for an indeterminate indicator.
 * @param message what is happening, in the reader's words, or `null` for no label.
 */
@Composable
public fun WeftLoadingOverlay(
    visible: Boolean,
    progress: Float? = null,
    message: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        content()
        if (visible) {
            // matchParentSize keeps the overlay the size of the content it covers; a screen that
            // wants a full-screen overlay passes a Modifier.fillMaxSize() content of its own.
            Box(Modifier.matchParentSize()) {
                designSystem().loadingOverlay(progress, message, Modifier.fillMaxSize())
            }
        }
    }
}
