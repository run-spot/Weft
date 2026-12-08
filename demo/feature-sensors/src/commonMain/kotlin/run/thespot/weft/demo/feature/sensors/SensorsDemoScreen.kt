package run.thespot.weft.demo.feature.sensors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import run.thespot.weft.bluetooth.BluetoothAdapterState
import run.thespot.weft.bluetooth.BluetoothDevice
import run.thespot.weft.bluetooth.BluetoothException
import run.thespot.weft.bluetooth.BluetoothPlugin
import run.thespot.weft.core.LocalWeft
import run.thespot.weft.core.designsystem.WeftButton
import run.thespot.weft.core.designsystem.WeftButtonVariant
import run.thespot.weft.core.designsystem.WeftText
import run.thespot.weft.core.designsystem.WeftTextRole
import run.thespot.weft.demo.core.DemoCard
import run.thespot.weft.demo.core.DemoPage
import run.thespot.weft.demo.core.DemoPill
import run.thespot.weft.demo.core.DemoPreview
import run.thespot.weft.demo.core.DemoTone
import run.thespot.weft.demo.core.DemoValueRow
import run.thespot.weft.demo.core.formatClockUtc
import run.thespot.weft.sensor.gps.GpsException
import run.thespot.weft.sensor.gps.GpsLocation
import run.thespot.weft.sensor.gps.GpsPlugin

/**
 * The sensor tour: the two sensor capabilities Weft installs, their live state, and the typed
 * failure each one reports when the app has no permission.
 *
 * Both capabilities are installed by the app runtime, so this screen owns only the collection:
 * starting and stopping the GPS stream and the BLE scan changes what the demo observes, not which
 * plugins exist.
 *
 * The runtime permissions are this screen's job. The sensor leaves only check a grant, so the demo
 * asks for it: Start requests location, Scan requests Bluetooth, and the permissions card can ask
 * for either one up front or open the app's settings after a denial.
 */
@Composable
internal fun SensorsDemoScreen(onBack: () -> Unit) {
    val weft = LocalWeft.current
    val gps: GpsPlugin? = weft.getOrNull<GpsPlugin>()
    val bluetooth: BluetoothPlugin? = weft.getOrNull<BluetoothPlugin>()

    var collecting by remember { mutableStateOf(false) }
    var location by remember { mutableStateOf<GpsLocation?>(null) }
    var gpsFailure by remember { mutableStateOf<String?>(null) }

    var scanning by remember { mutableStateOf(false) }
    var bluetoothFailure by remember { mutableStateOf<String?>(null) }
    val devices = remember { mutableStateListOf<BluetoothDevice>() }

    // Which collection the user asked for while a permission dialog was open: a granted answer
    // starts it, so Start is one tap even on a fresh install.
    var pendingStart by remember { mutableStateOf<SensorPermissionScope?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val permissions = rememberSensorPermissionHandle { result ->
        permissionMessage = result.message
        if (result.granted) {
            when (result.scope) {
                SensorPermissionScope.Location -> if (pendingStart == SensorPermissionScope.Location) {
                    pendingStart = null
                    gpsFailure = null
                    collecting = true
                }

                SensorPermissionScope.Bluetooth -> if (pendingStart == SensorPermissionScope.Bluetooth) {
                    pendingStart = null
                    bluetoothFailure = null
                    scanning = true
                }
            }
        } else {
            pendingStart = null
        }
    }
    val permissionStatus = permissions.status

    fun startCollection(scope: SensorPermissionScope, start: () -> Unit) {
        if (permissions.canCheckStatus && !permissionStatus.isGranted(scope)) {
            pendingStart = scope
            permissionMessage = null
            permissions.request(scope)
        } else {
            start()
        }
    }

    LaunchedEffect(collecting, gps) {
        if (!collecting) return@LaunchedEffect
        val plugin = gps ?: return@LaunchedEffect
        try {
            plugin.locationUpdates.collect { update -> location = update }
        } catch (error: CancellationException) {
            throw error
        } catch (error: GpsException) {
            gpsFailure = "${error.reason} · ${error.message}"
            collecting = false
        } catch (error: Throwable) {
            gpsFailure = error.message ?: error::class.simpleName ?: "GPS failure"
            collecting = false
        }
    }

    val adapterState: BluetoothAdapterState? = bluetooth?.state?.collectAsState()?.value

    LaunchedEffect(scanning, bluetooth) {
        if (!scanning) return@LaunchedEffect
        val plugin = bluetooth ?: return@LaunchedEffect
        devices.clear()
        try {
            plugin.scan().collect { device ->
                if (devices.none { it.id == device.id }) devices.add(device)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: BluetoothException) {
            bluetoothFailure = "${error.reason} · ${error.message}"
            scanning = false
        } catch (error: Throwable) {
            bluetoothFailure = error.message ?: error::class.simpleName ?: "Bluetooth failure"
            scanning = false
        }
    }

    DemoPage(
        title = "Sensors",
        subtitle = "weft-gps and weft-bluetooth installed in the app runtime, observed here.",
        onBack = onBack,
    ) {
        DemoCard(title = "Capabilities") {
            DemoValueRow("weft-gps", if (gps == null) "not installed" else "installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("weft-bluetooth", if (bluetooth == null) "not installed" else "installed")
            Spacer(Modifier.height(6.dp))
            DemoValueRow("adapter", adapterState?.name ?: "-")
        }

        DemoCard(
            title = "Permissions",
            caption = "The demo asks the platform itself: location for GPS, Bluetooth (and location on " +
                "Android 11 and older) for the scan.",
            details = "A denied permission surfaces below as PERMISSION_REQUIRED, not as a missing fix.",
        ) {
            SensorPermissionScope.entries.forEach { scope ->
                PermissionRow(
                    scope = scope,
                    handle = permissions,
                    granted = permissionStatus.isGranted(scope),
                )
                Spacer(Modifier.height(10.dp))
            }
            if (permissions.canCheckStatus) {
                WeftButton(
                    text = "Open app settings",
                    onClick = permissions.openSettings,
                    modifier = Modifier.fillMaxWidth(),
                    variant = WeftButtonVariant.Secondary,
                )
            } else {
                WeftText(
                    text = "iOS keeps its own permission state: the system prompts on first use, and a denial " +
                        "is changed in Settings > Weft Demo.",
                    role = WeftTextRole.Caption,
                )
            }
            permissionMessage?.let { message ->
                Spacer(Modifier.height(10.dp))
                DemoPill(message, DemoTone.Notice)
            }
            Spacer(Modifier.height(8.dp))
            DemoValueRow("platform", permissions.platformNote)
        }

        DemoCard(
            title = "GPS",
            caption = "Collection starts the platform location updates; stopping it releases them.",
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = if (collecting) "Stop" else "Start",
                    enabled = gps != null,
                    onClick = {
                        if (collecting) {
                            collecting = false
                        } else {
                            gpsFailure = null
                            startCollection(SensorPermissionScope.Location) { collecting = true }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                WeftButton(
                    text = "Clear",
                    onClick = {
                        location = null
                        gpsFailure = null
                    },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            val current = location
            if (current == null) {
                WeftText(
                    text = if (gps == null) "Install Gps in the app runtime to stream locations." else "No location yet.",
                    role = WeftTextRole.Caption,
                )
            } else {
                DemoValueRow("latitude", current.latitude.toFixed(6))
                Spacer(Modifier.height(6.dp))
                DemoValueRow("longitude", current.longitude.toFixed(6))
                Spacer(Modifier.height(6.dp))
                DemoValueRow("accuracy", current.horizontalAccuracyMeters?.let { "${it.toFixed(1)} m" } ?: "-")
                Spacer(Modifier.height(6.dp))
                DemoValueRow("speed", current.speedMetersPerSecond?.let { "${it.toFixed(2)} m/s" } ?: "-")
                Spacer(Modifier.height(6.dp))
                DemoValueRow("bearing", current.bearingDegrees?.let { "${it.toFixed(1)}°" } ?: "-")
                Spacer(Modifier.height(6.dp))
                DemoValueRow("timestamp", formatClockUtc(current.timestampMillis))
            }
            gpsFailure?.let { message ->
                Spacer(Modifier.height(10.dp))
                DemoPill(message, DemoTone.Error)
            }
        }

        DemoCard(
            title = "Bluetooth LE",
            caption = "A scan is a cold flow: collecting it starts the radio scan, cancelling stops it.",
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = if (scanning) "Stop scan" else "Scan",
                    enabled = bluetooth != null,
                    onClick = {
                        if (scanning) {
                            scanning = false
                        } else {
                            bluetoothFailure = null
                            startCollection(SensorPermissionScope.Bluetooth) { scanning = true }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                WeftButton(
                    text = "Clear",
                    onClick = { devices.clear() },
                    modifier = Modifier.weight(1f),
                    variant = WeftButtonVariant.Secondary,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (devices.isEmpty()) {
                WeftText(
                    text = if (bluetooth == null) {
                        "Install Bluetooth in the app runtime to scan."
                    } else {
                        "No peripheral reported yet."
                    },
                    role = WeftTextRole.Caption,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    devices.forEach { device ->
                        DemoValueRow(
                            label = device.name ?: "(unnamed)",
                            value = "${device.id} · ${device.rssi?.let { "$it dBm" } ?: "-"}",
                        )
                    }
                }
            }
            bluetoothFailure?.let { message ->
                Spacer(Modifier.height(10.dp))
                DemoPill(message, DemoTone.Error)
            }
        }
    }
}

/**
 * One permission scope: what it is for, the platform's answer, and - when the platform can be asked -
 * a button that opens its dialog.
 */
@Composable
private fun PermissionRow(
    scope: SensorPermissionScope,
    handle: SensorPermissionHandle,
    granted: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            WeftText(scope.label, role = WeftTextRole.Label)
            Spacer(Modifier.height(3.dp))
            WeftText(scope.requirement, role = WeftTextRole.Caption)
        }
        Spacer(Modifier.width(8.dp))
        DemoPill(
            label = when {
                !handle.canCheckStatus -> "system prompt"
                granted -> "granted"
                else -> "needed"
            },
            tone = when {
                !handle.canCheckStatus -> DemoTone.Neutral
                granted -> DemoTone.Success
                else -> DemoTone.Error
            },
        )
    }
    if (handle.canCheckStatus && !granted) {
        Spacer(Modifier.height(8.dp))
        WeftButton(
            text = "Allow ${scope.label.lowercase()}",
            onClick = { handle.request(scope) },
            modifier = Modifier.fillMaxWidth(),
            variant = WeftButtonVariant.Secondary,
        )
    }
}

/** Rounds [this] to [digits] decimals without the JVM-only `String.format`. */
private fun Double.toFixed(digits: Int): String {
    var factor = 1.0
    repeat(digits) { factor *= 10.0 }
    return (kotlin.math.round(this * factor) / factor).toString()
}

@Preview
@Composable
private fun SensorsDemoScreenPreview() {
    DemoPreview {
        SensorsDemoScreen(onBack = {})
    }
}
