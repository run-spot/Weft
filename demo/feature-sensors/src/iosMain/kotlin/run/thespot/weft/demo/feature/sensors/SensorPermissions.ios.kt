package run.thespot.weft.demo.feature.sensors

import androidx.compose.runtime.Composable

/**
 * iOS permission requester.
 *
 * The sensor leaves do not expose a permission query, and iOS shows its own prompt the first time a
 * capability touches location or Bluetooth (the app declares the usage descriptions in
 * `Info.plist`). So the demo cannot read or pre-request that state: [SensorPermissionHandle.canCheckStatus]
 * stays `false`, the page points at the system settings, and a denied capability still surfaces as
 * `PERMISSION_REQUIRED` from the leaf itself.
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
                message = "iOS asks for ${scope.label.lowercase()} access on first use. Allow it in Settings > Weft Demo.",
            ),
        )
    },
    openSettings = {},
    platformNote = "iOS",
)
