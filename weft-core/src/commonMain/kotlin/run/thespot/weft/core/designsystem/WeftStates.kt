package run.thespot.weft.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Draws a placeholder that animates while the real content loads.
 *
 * The skeleton is one primitive on purpose: a grey rounded rectangle with a shimmer. A screen sets
 * its size, count, and layout with [modifier] and a `Column` or `Row`, so a card's skeleton and a
 * row's skeleton stay the same primitive and differ only in geometry. The placeholder announces
 * nothing to accessibility services; a screen that owes the reader a loading message shows a
 * [WeftStateView] or a text of its own.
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
