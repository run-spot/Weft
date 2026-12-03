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

## Entry points

- `SensorsDemoEntry` - `@Single(binds = [WeftDemoEntry::class])`, `order = 50`.
- `SensorsDemoScreen` - capability status, GPS stream, BLE scan, permission notes.
- `SensorsDemoKoinModule` - `@Module @ComponentScan @Configuration`.

## Dependencies

Depends on `:demo-core`, `run.thespot.weft:weft-gps`, and `run.thespot.weft:weft-bluetooth`. The app
installs `Gps` and `Bluetooth` in its runtime, and the Android entry point calls
`initializeWeftGps(context)` / `initializeWeftBluetooth(context)` before `setContent`.

## Rules

- Never catch `CancellationException`: a stopped stream cancels its coroutine, and swallowing that
  would report a failure that did not happen.
- Keep collecting off the composition: one `LaunchedEffect` per stream, keyed on its start flag.
- Report typed `GpsException` / `BluetoothException` reasons verbatim; do not invent platform text.
- Keep the `@Preview`; a preview has no plugins, so it renders the not-installed state.

## Verification

```sh
./gradlew -p demo :feature-sensors:compileDebugKotlinAndroid
./gradlew -p demo :composeApp:check
```
