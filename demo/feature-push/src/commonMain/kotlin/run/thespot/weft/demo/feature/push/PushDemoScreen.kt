package run.thespot.weft.demo.feature.push

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftSwitch
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.core.designsystem.WeftTextField
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoStatusRow
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.push.PushNotificationRequest
import run.thespot.weft.push.PushPermissionStatus
import run.thespot.weft.push.PushPlugin

/** Identifier of the notification this demo posts, so it can cancel the one it owns. */
private const val LocalNotificationId = "weft-demo-local"

/**
 * The push tour: what `weft-push` can do in this build, the platform's notification authorization,
 * and a local notification the user posts from the page.
 *
 * The demo installs `LocalPush`, so every action here works without a Firebase project. Remote
 * delivery is a different installation: `FirebasePush` registers the installation with Firebase
 * Cloud Messaging (or APNs through it), which needs a Google services configuration the demo does
 * not ship. The page reports that state instead of hiding it, because "not registered" is the
 * expected answer for a local-only runtime and not a failure.
 *
 * Asking for the permission is this module's job: the push leaves only read the platform state and
 * present what they are given.
 */
@Composable
internal fun PushDemoScreen(onBack: () -> Unit) {
    val weft = LocalWeft.current
    val push: PushPlugin? = weft.getOrNull<PushPlugin>()
    val registration = push?.registrationId?.collectAsState()?.value

    var status by remember { mutableStateOf<PushPermissionStatus?>(null) }
    // Bumped whenever the platform's answer can have changed, so the permission read re-runs.
    var revision by remember { mutableIntStateOf(0) }
    var body by remember { mutableStateOf("Hello from weft-push. This notification came from the app itself.") }
    var soundEnabled by remember { mutableStateOf(true) }
    var outcome by remember { mutableStateOf<String?>(null) }
    var outcomeTone by remember { mutableStateOf(DemoTone.Neutral) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val permissions = rememberPushPermissionHandle { revision += 1 }

    LaunchedEffect(push, revision) {
        status = push?.permissionStatus()
    }

    val plugin = push
    fun present() {
        if (plugin == null) return
        scope.launch {
            busy = true
            outcome = null
            try {
                plugin.showNotification(
                    PushNotificationRequest(
                        id = LocalNotificationId,
                        title = "Weft Demo",
                        body = body.trim().ifBlank { "A local notification from weft-push." },
                        type = "demo",
                        soundEnabled = soundEnabled,
                    ),
                )
                outcome = "showNotification() returned. Pull down the notification shade to see it."
                outcomeTone = DemoTone.Success
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                outcome = error.message ?: error::class.simpleName ?: "Notification failed"
                outcomeTone = DemoTone.Error
            } finally {
                busy = false
                revision += 1
            }
        }
    }

    fun cancel() {
        if (plugin == null) return
        scope.launch {
            busy = true
            try {
                plugin.cancelNotification(LocalNotificationId)
                outcome = "cancelNotification() returned."
                outcomeTone = DemoTone.Neutral
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                outcome = error.message ?: error::class.simpleName ?: "Cancel failed"
                outcomeTone = DemoTone.Error
            } finally {
                busy = false
            }
        }
    }

    DemoPage(
        title = "Push",
        subtitle = "weft-push installed as a local-notification runtime: permission state and a notification the app posts itself.",
        onBack = onBack,
    ) {
        DemoCard(
            title = "Capabilities",
            caption = "The demo installs LocalPush, which presents local notifications with no provider registration.",
        ) {
            DemoValueRow("weft-push", if (push == null) "not installed" else "installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("runtime", if (push == null) "-" else "local notifications")
            Spacer(Modifier.height(6.dp))
            DemoValueRow(
                "registration",
                registration?.value ?: "none - local only",
            )
            Spacer(Modifier.height(6.dp))
            DemoValueRow("remote provider", if (push == null) "-" else "not configured")
        }

        DemoCard(
            title = "Permission",
            caption = "The push leaves only read the platform's authorization; this page asks for it.",
        ) {
            PermissionStatus(
                status = status,
                installed = push != null,
            )
            Spacer(Modifier.height(10.dp))
            if (permissions.canRequest) {
                WeftButton(
                    text = "Request notification permission",
                    onClick = {
                        outcome = null
                        permissions.request()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = push != null,
                )
                Spacer(Modifier.height(8.dp))
            }
            WeftButton(
                text = "Open app notification settings",
                onClick = permissions.openSettings,
                modifier = Modifier.fillMaxWidth(),
                variant = WeftButtonVariant.Secondary,
                enabled = !permissions.fromSystemPrompt,
            )
            Spacer(Modifier.height(8.dp))
            WeftText(permissions.platformNote, role = WeftTextRole.Caption)
        }

        DemoCard(
            title = "Local notification",
            caption = "showNotification() presents through the platform's own notification service and needs no provider.",
        ) {
            WeftTextField(
                value = body,
                onValueChange = { body = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "Notification body",
                enabled = push != null && !busy,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WeftText("Sound", role = WeftTextRole.Label, modifier = Modifier.weight(1f))
                WeftSwitch(
                    checked = soundEnabled,
                    onCheckedChange = { soundEnabled = it },
                    enabled = push != null && !busy,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = if (busy) "Sending..." else "Send test notification",
                    onClick = ::present,
                    modifier = Modifier.weight(1f),
                    enabled = push != null && !busy,
                )
                WeftButton(
                    text = "Cancel",
                    onClick = ::cancel,
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                    enabled = push != null && !busy,
                )
            }
            val message = outcome
            if (message != null) {
                Spacer(Modifier.height(10.dp))
                DemoPill(message, outcomeTone)
            }
        }

        DemoCard(title = "Remote delivery") {
            WeftText(
                text = "Receiving push from a server is FirebasePush's job: it needs a Google services " +
                    "configuration (google-services.json on Android, GoogleService-Info.plist on iOS) " +
                    "and a provider registration. Install FirebasePush instead of LocalPush in an app " +
                    "that ships that configuration; everything on this page keeps working either way.",
                role = WeftTextRole.Body,
            )
        }
    }
}

/** The platform's answer as a pill, including the honest "no plugin" and "not asked" states. */
@Composable
private fun PermissionStatus(
    status: PushPermissionStatus?,
    installed: Boolean,
) {
    val (label, tone) = when {
        !installed -> "no weft-push" to DemoTone.Neutral
        status == null -> "reading..." to DemoTone.Neutral
        status == PushPermissionStatus.GRANTED -> "granted" to DemoTone.Success
        status == PushPermissionStatus.PROVISIONAL -> "provisional" to DemoTone.Success
        status == PushPermissionStatus.EPHEMERAL -> "ephemeral" to DemoTone.Notice
        status == PushPermissionStatus.NOT_DETERMINED -> "not asked yet" to DemoTone.Notice
        status == PushPermissionStatus.DENIED -> "denied" to DemoTone.Error
        else -> "unavailable" to DemoTone.Neutral
    }
    DemoStatusRow(label = "notifications", status = label, tone = tone)
}

@Preview
@Composable
private fun PushDemoScreenPreview() {
    DemoPreview {
        PushDemoScreen(onBack = {})
    }
}
