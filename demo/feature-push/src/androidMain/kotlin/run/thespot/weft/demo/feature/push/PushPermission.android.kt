package run.thespot.weft.demo.feature.push

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Android notification-permission requester.
 *
 * Android 13 (API 33) and newer grant notification delivery through the runtime
 * `POST_NOTIFICATIONS` permission, so the page can ask for it with an Activity result launcher;
 * Android 12 and older grant notifications at install time, and the user changes them with the
 * app's own notification switch, which the page links to instead of offering a dialog that cannot
 * appear.
 */
@Composable
public actual fun rememberPushPermissionHandle(onRequested: () -> Unit): PushPermissionHandle {
    val context = LocalContext.current
    val resultCallback by rememberUpdatedState(onRequested)
    val canAskRuntimePermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val openSettings = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    // A preview has no activity result registry, so it renders the card in its "cannot ask here"
    // state instead of failing composition.
    if (LocalActivityResultRegistryOwner.current == null) {
        return PushPermissionHandle(
            canRequest = false,
            fromSystemPrompt = false,
            request = {},
            openSettings = {},
            platformNote = "preview",
        )
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // The grant is re-read from the platform (notificationStatus()) rather than trusted from
        // the callback, because the user can allow the dialog and still have delivery switched off.
        resultCallback()
    }

    return PushPermissionHandle(
        canRequest = canAskRuntimePermission,
        fromSystemPrompt = false,
        request = {
            if (canAskRuntimePermission) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        openSettings = openSettings,
        platformNote = if (canAskRuntimePermission) {
            "Android ${Build.VERSION.SDK_INT}: POST_NOTIFICATIONS is a runtime grant; the settings " +
                "switch can still turn delivery off afterwards."
        } else {
            "Android ${Build.VERSION.SDK_INT}: notifications are granted at install time, so the " +
                "answer only changes in the app's notification settings."
        },
    )
}
