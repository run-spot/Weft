package run.thespot.weft.demo.feature.push

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import run.thespot.weft.push.LocalPush
import run.thespot.weft.push.requestNotificationPermission

/**
 * iOS notification-permission requester.
 *
 * iOS owns the prompt: `UNUserNotificationCenter` shows it once and a denial can only be changed in
 * Settings, so the page asks through `LocalPush.requestNotificationPermission()` and re-reads the
 * authorization afterwards instead of claiming a state it cannot set. The app's settings screen is
 * not reachable from inside an iOS app, which is why [PushPermissionHandle.openSettings] does
 * nothing here.
 */
@Composable
public actual fun rememberPushPermissionHandle(onRequested: () -> Unit): PushPermissionHandle {
    val scope = rememberCoroutineScope()
    val resultCallback by rememberUpdatedState(onRequested)
    return PushPermissionHandle(
        canRequest = true,
        fromSystemPrompt = true,
        request = {
            scope.launch {
                try {
                    LocalPush.requestNotificationPermission()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Throwable) {
                    // The status re-read below reports what the platform allows; a dismissed prompt
                    // keeps the previous answer, which is the honest result.
                } finally {
                    resultCallback()
                }
            }
        },
        openSettings = {},
        platformNote = "iOS shows its one-time notification prompt; a denial is changed in " +
            "Settings > Weft Demo.",
    )
}
