package run.thespot.weft.demo.feature.push

import androidx.compose.runtime.Composable

/**
 * How this platform asks the user to allow notifications.
 *
 * The push leaves only read the platform's authorization and present what they are given; asking
 * is the app's job because every platform puts the prompt somewhere different: Android needs an
 * Activity result launcher for `POST_NOTIFICATIONS`, iOS shows its own one-time system alert, and
 * older Android versions have no runtime prompt at all. [canRequest] says whether pressing the
 * button can change the answer here, and [fromSystemPrompt] says whether the platform owns the
 * dialog, so the page can explain where the answer comes from.
 */
public class PushPermissionHandle(
    public val canRequest: Boolean,
    public val fromSystemPrompt: Boolean,
    public val request: () -> Unit,
    public val openSettings: () -> Unit,
    public val platformNote: String,
)

/**
 * Remembers the platform's notification-permission requester and calls [onRequested] once the
 * platform has answered, so the screen can re-read `PushPlugin.permissionStatus()`.
 */
@Composable
public expect fun rememberPushPermissionHandle(onRequested: () -> Unit): PushPermissionHandle
