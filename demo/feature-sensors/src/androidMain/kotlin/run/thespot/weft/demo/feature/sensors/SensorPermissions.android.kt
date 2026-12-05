package run.thespot.weft.demo.feature.sensors

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Android runtime permission requester.
 *
 * API 31 and newer grant Bluetooth scanning and connecting through `BLUETOOTH_SCAN` and
 * `BLUETOOTH_CONNECT`; Android 11 and older have no such permissions, so a BLE scan there needs the
 * legacy `BLUETOOTH` pair plus location access. Both sets are requested together per scope so one
 * dialog covers everything that scope needs.
 */
@Composable
public actual fun rememberSensorPermissionHandle(
    onResult: (SensorPermissionResult) -> Unit,
): SensorPermissionHandle {
    val context = LocalContext.current
    val resultCallback by rememberUpdatedState(onResult)
    var revision by remember { mutableIntStateOf(0) }
    var requestedScope by remember { mutableStateOf<SensorPermissionScope?>(null) }

    // A preview has no activity result registry, so it renders the card in its "cannot ask here"
    // state instead of failing composition.
    val registryOwner = LocalActivityResultRegistryOwner.current
    if (registryOwner == null) {
        return SensorPermissionHandle(
            status = SensorPermissionStatus(),
            canCheckStatus = false,
            request = {},
            openSettings = {},
            platformNote = "preview",
        )
    }

    // Grants can also change outside the app (the settings screen), so the reported status is
    // re-read whenever the app comes back to the foreground.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val scope = requestedScope
        requestedScope = null
        // Re-read the platform's grants instead of trusting the map: a scope is granted when its
        // own permission set is satisfied, and the set differs by API level.
        revision += 1
        if (scope != null) {
            val granted = context.hasGranted(scope)
            resultCallback(
                SensorPermissionResult(
                    scope = scope,
                    granted = granted,
                    message = if (granted) {
                        "${scope.label} permission granted."
                    } else if (grants.values.any { it }) {
                        "${scope.label} needs every permission it asked for; allow them in the app's settings."
                    } else {
                        "${scope.label} permission was denied. Allow it in the app's settings and try again."
                    },
                ),
            )
        }
    }

    val status = remember(revision) {
        SensorPermissionStatus(
            SensorPermissionScope.entries.filter { context.hasGranted(it) }.toSet(),
        )
    }

    return SensorPermissionHandle(
        status = status,
        canCheckStatus = true,
        request = { scope ->
            requestedScope = scope
            launcher.launch(permissionsFor(scope))
        },
        openSettings = {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        },
        platformNote = "Android ${Build.VERSION.SDK_INT}",
    )
}

/** The permissions one scope needs on this device, in the order the dialog shows them. */
private fun permissionsFor(scope: SensorPermissionScope): Array<String> = when (scope) {
    SensorPermissionScope.Location -> arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    SensorPermissionScope.Bluetooth ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
            )
        } else {
            // Android 11 and older: the legacy Bluetooth pair, plus location because the platform
            // treats a BLE scan as a location-revealing operation there.
            @Suppress("DEPRECATION")
            arrayOf(
                Manifest.permission.BLUETOOTH,
                Manifest.permission.BLUETOOTH_ADMIN,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        }
}

/** Whether the platform has already granted everything [scope] needs. */
private fun Context.hasGranted(scope: SensorPermissionScope): Boolean = when (scope) {
    SensorPermissionScope.Location ->
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    SensorPermissionScope.Bluetooth ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            @Suppress("DEPRECATION")
            checkSelfPermission(Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
}
