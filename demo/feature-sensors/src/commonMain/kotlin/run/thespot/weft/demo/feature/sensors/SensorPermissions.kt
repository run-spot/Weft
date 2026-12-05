package run.thespot.weft.demo.feature.sensors

import androidx.compose.runtime.Composable

/** A platform capability whose runtime permission the sensor demos need. */
public enum class SensorPermissionScope(
    /** Name shown in the permissions card. */
    public val label: String,
    /** What the capability needs and why. */
    public val requirement: String,
) {
    Location(
        label = "Location",
        requirement = "GPS collection reads location updates, so the platform must grant location access.",
    ),
    Bluetooth(
        label = "Bluetooth",
        requirement = "A BLE scan needs Bluetooth scanning and, on Android 11 and older, location access as well.",
    ),
}

/**
 * The outcome of asking the platform for one [SensorPermissionScope].
 *
 * [granted] is the platform's answer after the request; [message] is the sentence the page shows,
 * because a denial needs an instruction ("allow it in the app's settings") rather than a boolean.
 */
public data class SensorPermissionResult(
    public val scope: SensorPermissionScope,
    public val granted: Boolean,
    public val message: String,
)

/** The scopes the platform reports as granted right now. */
public data class SensorPermissionStatus(
    public val granted: Set<SensorPermissionScope> = emptySet(),
) {
    public fun isGranted(scope: SensorPermissionScope): Boolean = scope in granted
}

/**
 * Platform permission requests for the sensor demos.
 *
 * Android asks at runtime with `RequestMultiplePermissions`, so the demo - not the sensor leaf -
 * owns the dialog and can retry after a denial. iOS shows its own prompt the first time the leaf
 * touches location or Bluetooth and has no query API here, so [canCheckStatus] is `false` there and
 * the page points at the system settings instead of claiming a state it cannot read.
 */
public class SensorPermissionHandle(
    public val status: SensorPermissionStatus,
    public val canCheckStatus: Boolean,
    public val request: (SensorPermissionScope) -> Unit,
    public val openSettings: () -> Unit,
    public val platformNote: String,
)

/**
 * Remembers the platform's permission requester and reports every answer through [onResult].
 *
 * The returned handle is rebuilt whenever a request changes the platform's grants, so the caller can
 * render [SensorPermissionHandle.status] directly.
 */
@Composable
public expect fun rememberSensorPermissionHandle(
    onResult: (SensorPermissionResult) -> Unit,
): SensorPermissionHandle
