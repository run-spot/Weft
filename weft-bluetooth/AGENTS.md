# `:weft-bluetooth` Library

## Role

`weft-bluetooth` provides a Kotlin Multiplatform Bluetooth Low Energy (BLE) central client. It
scans for nearby BLE peripherals, connects to an advertised peripheral, discovers its GATT
services, and reads, writes, or subscribes to characteristics. Android uses the Bluetooth LE
platform APIs and Apple uses Core Bluetooth. Bluetooth Classic and local peripheral advertising
are outside this module's initial scope.

## Entry points

- `Bluetooth.kt` exposes scanning and GATT operations, and `BluetoothPlatform` is the native boundary.
- `BluetoothPlatform.android.kt` and `BluetoothPlatform.ios.kt` implement the BLE central behavior against the platform APIs.
- `koin/` registers the contribution that installs `Bluetooth`.

## Dependencies

- Depends on: `:weft-core` and Kotlin coroutines; the platform BLE APIs live in their own source sets.
- Depended on by: apps that talk to a BLE peripheral.

## Milestones

- **M0 — Build and publication skeleton:** added to KMP conventions and Maven coordinates; local
  Android/iOS compilation and POM validation pass.
- **M1 — Public contract:** scan/device models, GATT connection contract, typed failures, and Weft
  plugin registration are present.
- **M2 — Platform adapters:** Android and iOS BLE central adapters are present; CI compilation,
  permission, device, and consumer validation pending.
- **M3 — Release candidate:** pending Android/iOS consumer builds, hardware testing, background
  behavior review, and published-consumer validation.

## Rules

- Keep `Context`, `BluetoothDevice`, `BluetoothGatt`, `CBCentralManager`, `CBPeripheral`, and other
  platform types out of `commonMain`.
- Android apps initialize the adapter with `initializeWeftBluetooth(applicationContext)` before
  scanning or connecting.
- The consuming app declares and requests the Bluetooth permissions and provides the iOS usage
  description; the library never prompts through an app-owned permission flow.
- Collection starts native scanning and cancellation stops it. Connections stay open until
  `disconnect()` or platform teardown.
- Treat device IDs as opaque, platform-local identifiers. Do not persist them as account or device
  identity.
- GATT operations use canonical UUID strings and platform payload limits. The module does not
  negotiate MTU or guarantee background connections.
- Expose `Bluetooth` through a Koin `WeftContribution`; keep direct
  `Weft { install(Bluetooth) }` available.
- Do not stage a Maven Central release before M3 and consumer validation.

## Verification

- `./gradlew :weft-bluetooth:check`
- `./gradlew :weft-bluetooth:checkPomFileForKotlinMultiplatformPublication`

See [`docs/architecture/bluetooth.md`](../docs/architecture/bluetooth.md) for platform setup and
permission requirements.
