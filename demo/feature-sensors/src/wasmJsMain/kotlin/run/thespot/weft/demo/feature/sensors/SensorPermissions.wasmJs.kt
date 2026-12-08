package run.thespot.weft.demo.feature.sensors

import androidx.compose.runtime.Composable

/**
 * Web permission requester.
 *
 * A browser has no synchronous permission query and prompts on its own the first time a page touches
 * location or Bluetooth from a user gesture, so the handle mirrors the iOS one instead of claiming a
 * state it cannot read: [SensorPermissionHandle.canCheckStatus] stays `false`, the request reports
 * what the browser will ask for, and a denied capability still surfaces as `PERMISSION_REQUIRED` from
 * the sensor leaf itself.
 */
@Composable
public actual fun rememberSensorPermissionHandle(
    onResult: (SensorPermissionResult) -> Unit,
): SensorPermissionHandle = SensorPermissionHandle(
    status = SensorPermissionStatus(),
    canCheckStatus = false,
    request = { scope ->
        onResult(
            SensorPermissionResult(
                scope = scope,
                granted = false,
                message = "The browser asks for ${scope.label.lowercase()} access the first time the page uses it; answer the prompt that appears.",
            ),
        )
    },
    openSettings = {},
    platformNote = "Web",
)
