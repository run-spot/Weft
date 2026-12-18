package run.thespot.weft.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner

/**
 * Connects an embedded host's back events to the same dispatcher as [WeftNavHost].
 * Register with the dispatcher on the UI thread. Gate the host subscription on the
 * app's ability to go back so that the outer host retains control at the root.
 *
 * A button-only host calls [complete] directly. A gesture source sends [start],
 * [progress] and either [cancel] or [complete]. Do not also pop the controller.
 */
public class WeftHostBackInput : NavigationEventInput() {
    private var tracking = false

    /** Begins a preview. Ignore duplicate starts from the same gesture. */
    public fun start(event: NavigationEvent) {
        if (tracking) return
        tracking = true
        dispatchOnBackStarted(event)
    }

    /** Forwards a sample only while a gesture is active. */
    public fun progress(event: NavigationEvent) {
        if (tracking) dispatchOnBackProgressed(event)
    }

    /** Restores the current scene without committing a back action. */
    public fun cancel() {
        if (!tracking) return
        tracking = false
        dispatchOnBackCancelled()
    }

    /** Commits a gesture or dispatches a standalone hardware back press. */
    public fun complete() {
        tracking = false
        dispatchOnBackCompleted()
    }

    override fun onRemoved() {
        tracking = false
    }
}

/**
 * Binds a host event source while [enabled] and releases it when leaving composition.
 * [subscribe] registers on the UI thread and returns the matching unsubscribe action.
 * Keep the subscription lambda stable for the lifetime of a gesture.
 */
// WEFT_MISSING_COMPOSE_PREVIEW: A dispatcher subscription has no visual content.
@Suppress("WEFT_MISSING_COMPOSE_PREVIEW")
@Composable
public fun WeftHostBackEffect(
    enabled: Boolean,
    subscribe: (WeftHostBackInput) -> (() -> Unit),
) {
    if (!enabled) return
    val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current) {
        "WeftHostBackEffect requires a navigation event dispatcher owner"
    }.navigationEventDispatcher
    DisposableEffect(dispatcher, subscribe) {
        val input = WeftHostBackInput()
        dispatcher.addInput(input)
        val unsubscribe = try {
            subscribe(input)
        } catch (failure: Throwable) {
            dispatcher.removeInput(input)
            throw failure
        }
        onDispose {
            try {
                unsubscribe()
            } finally {
                input.cancel()
                dispatcher.removeInput(input)
            }
        }
    }
}
