package run.thespot.weft.analytics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.navigation3.runtime.NavKey
import kotlin.time.TimeSource
import kotlinx.coroutines.flow.distinctUntilChanged
import run.thespot.weft.navigation.WeftNavController

/** The event a tracked screen writes when its composition leaves. */
public const val SCREEN_END_EVENT_NAME: String = "weft_screen_end"

/**
 * Records [screen] on entry and a dwell event on exit.
 *
 * ```kotlin
 * @Composable
 * fun RecordDetail(id: String) {
 *     WeftTrackScreen(analytics, WeftAnalyticsScreen("record_detail", "RecordDetailScreen")) {
 *         RecordDetailContent(id)
 *     }
 * }
 * ```
 *
 * Entry is keyed by the screen's name, so a recomposition with fresh parameters does not record the
 * screen twice. The exit event carries the dwell time in milliseconds under `dwell_ms`.
 */
@Composable
public fun WeftTrackScreen(
    analytics: AnalyticsPlugin,
    screen: WeftAnalyticsScreen,
    content: @Composable () -> Unit,
) {
    val latestAnalytics = rememberUpdatedState(analytics)
    LaunchedEffect(screen.name) {
        latestAnalytics.value.screen(screen)
    }
    DisposableEffect(screen.name) {
        val enteredAt = TimeSource.Monotonic.markNow()
        onDispose {
            latestAnalytics.value.track(
                WeftAnalyticsEvent(
                    name = SCREEN_END_EVENT_NAME,
                    parameters = mapOf(
                        "screen" to WeftAnalyticsValue.Text(screen.name),
                        "dwell_ms" to WeftAnalyticsValue.Integer(enteredAt.elapsedNow().inWholeMilliseconds),
                    ),
                ),
            )
        }
    }
    content()
}

/**
 * Records a screen each time the navigation host shows a different route.
 *
 * The tracker reads [WeftNavController.currentRoute], which is Compose state, so it follows the host
 * without `:weft-navigation` knowing analytics exists. Returning `null` from [screenOf] keeps a
 * route out of collection (an onboarding step, a paywall the app does not want counted).
 */
@Composable
public fun WeftNavScreenTracker(
    controller: WeftNavController,
    analytics: AnalyticsPlugin,
    screenOf: (NavKey) -> WeftAnalyticsScreen?,
) {
    val latestAnalytics = rememberUpdatedState(analytics)
    val latestScreenOf = rememberUpdatedState(screenOf)
    LaunchedEffect(controller) {
        snapshotFlow { controller.currentRoute }
            .distinctUntilChanged()
            .collect { route ->
                if (route == null) return@collect
                val screen = latestScreenOf.value(route) ?: return@collect
                latestAnalytics.value.screen(screen)
            }
    }
}
