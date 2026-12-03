package run.thespot.weft.demo.feature.sensors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
 */
@Composable
internal fun SensorsDemoScreen(onBack: () -> Unit) {
    val weft = LocalWeft.current
    val gps: GpsPlugin? = weft.getOrNull<GpsPlugin>()
    val bluetooth: BluetoothPlugin? = weft.getOrNull<BluetoothPlugin>()

    var collecting by remember { mutableStateOf(false) }
    var location by remember { mutableStateOf<GpsLocation?>(null) }
    var gpsFailure by remember { mutableStateOf<String?>(null) }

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
    var scanning by remember { mutableStateOf(false) }
    var bluetoothFailure by remember { mutableStateOf<String?>(null) }
    val devices = remember { mutableStateListOf<BluetoothDevice>() }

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
            title = "GPS",
            caption = "Collection starts the platform location updates; stopping it releases them.",
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeftButton(
                    text = if (collecting) "Stop" else "Start",
                    enabled = gps != null,
                    onClick = {
                        gpsFailure = null
                        collecting = !collecting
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
                DemoValueRow("timestamp", current.timestampMillis.toString())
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
                        bluetoothFailure = null
                        scanning = !scanning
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

        DemoCard(title = "Permissions") {
            WeftText(
                text = "Android: the app manifest declares location and BLE permissions, and the platform " +
                    "still asks the user at runtime. iOS: the Info.plist usage descriptions are required, " +
                    "and the system prompts on first access. A denied permission surfaces here as " +
                    "PERMISSION_REQUIRED rather than as an empty result.",
                role = WeftTextRole.Body,
            )
        }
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
