@file:OptIn(ExperimentalWasmJsInterop::class)

package run.thespot.weft.demo.feature.push

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.js
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Browser notification permission.
 *
 * The browser shows its own prompt for `Notification.requestPermission()` and answers it
 * asynchronously, so the two bridges below stay one-expression reads: Kotlin starts the prompt and
 * polls the permission it will settle on rather than handing a Kotlin lambda to JavaScript.
 */

private const val SUPPORTED = "unsupported"
private const val UNANSWERED = "default"

@OptIn(ExperimentalWasmJsInterop::class)
private fun notificationPermission(): String = js(
    """(function () {
        var notification = globalThis.Notification;
        return notification && typeof notification.permission === 'string'
            ? notification.permission
            : 'unsupported';
    })()""",
)

@OptIn(ExperimentalWasmJsInterop::class)
private fun requestNotificationPermission(): Unit = js(
    """{
        var notification = globalThis.Notification;
        if (notification && typeof notification.requestPermission === 'function') {
            try { notification.requestPermission(); } catch (error) {}
        }
    }""",
)

/**
 * Web permission requester.
 *
 * The page re-reads `PushPlugin.permissionStatus()` when [onRequested] fires, so the handle waits for
 * the permission to leave `default` before it calls back; the wait ends after ten seconds as well, so
 * a dismissed prompt still refreshes the page instead of leaving it stuck.
 */
@Composable
public actual fun rememberPushPermissionHandle(onRequested: () -> Unit): PushPermissionHandle {
    val scope = rememberCoroutineScope()
    val permission = notificationPermission()
    val supported = permission != SUPPORTED

    return PushPermissionHandle(
        canRequest = supported && permission == UNANSWERED,
        fromSystemPrompt = false,
        request = {
            requestNotificationPermission()
            scope.launch {
                repeat(POLL_ATTEMPTS) {
                    delay(POLL_INTERVAL_MS)
                    if (notificationPermission() != UNANSWERED) {
                        onRequested()
                        return@launch
                    }
                }
                onRequested()
            }
        },
        openSettings = {},
        platformNote = if (supported) {
            "Web: the browser owns the notification prompt, and this site's entry in the browser's site settings can turn delivery off afterwards."
        } else {
            "Web: this browser exposes no Notification API, so the page cannot ask for notifications."
        },
    )
}

private const val POLL_ATTEMPTS = 100
private const val POLL_INTERVAL_MS = 100L
