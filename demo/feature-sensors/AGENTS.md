# feature-sensors - the sensor tour

Read the build map in [../AGENTS.md](../AGENTS.md) first; this file is the landmark for the
`:feature-sensors` module only.

## Role

This module proves the two sensor capabilities side by side. The GPS card collects
`GpsPlugin.locationUpdates` while it is started and prints latitude, longitude, accuracy, speed,
bearing, and the platform timestamp; a denied permission surfaces as `GpsException.PERMISSION_REQUIRED`
instead of an empty screen. The Bluetooth card observes `BluetoothPlugin.state` and collects
`scan()` into a de-duplicated device list with name, identifier, and RSSI; a denied scan permission
surfaces as `BluetoothException.PERMISSION_REQUIRED`. Both collections live in `LaunchedEffect` keyed
on a start flag, so stopping a stream cancels the platform work instead of leaking it.

The sensor leaves only check a grant, so this module also owns the runtime request:
`SensorPermissions.kt` declares `rememberSensorPermissionHandle`, Android asks with
`RequestMultiplePermissions` (API 31+: `BLUETOOTH_SCAN`/`BLUETOOTH_CONNECT`; Android 11 and older:
the legacy `BLUETOOTH` pair plus location), and iOS reports that the system prompts on first use
because it exposes no permission query here. Start requests location, Scan requests Bluetooth, and
the permissions card can ask for either up front or open the app's settings after a denial.

## Entry points

- `SensorsDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 50`.
- `SensorsDemoScreen` - capability status, the permissions card, GPS stream, BLE scan.
- `SensorPermissions` / `rememberSensorPermissionHandle` - the `expect`/`actual` runtime requester.
- `SensorsDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core`, `run.thespot.weft:weft-gps`, and `run.thespot.weft:weft-bluetooth`; on
Android it also uses `activity-compose` for the permission launcher and
`lifecycle-runtime-compose` to re-read the grants when the app returns from the settings screen. The
app installs `Gps` and `Bluetooth` in its runtime, and the Android entry point calls
`initializeWeftGps(context)` / `initializeWeftBluetooth(context)` before `setContent`.

## Rules

- Never catch `CancellationException`: a stopped stream cancels its coroutine, and swallowing that
  would report a failure that did not happen.
- Keep collecting off the composition: one `LaunchedEffect` per stream, keyed on its start flag.
- Report typed `GpsException` / `BluetoothException` reasons verbatim; do not invent platform text.
- The manifest must keep both permission generations: `BLUETOOTH`, `BLUETOOTH_ADMIN`
  (`maxSdkVersion="30"`), `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, and location. Android 11 and older
  cannot grant a scan without the install-time pair.
- Ask through `rememberSensorPermissionHandle`; never call a permission API from the screen body, and
  keep the request honest about API levels - one dialog per scope, with every permission that scope
  needs.
- Keep the `@Preview`; a preview has no plugin and no activity result registry, so it renders the
  not-installed state and the permissions card's "cannot ask here" state.

## Verification

```sh
./gradlew -p demo :feature-sensors:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
