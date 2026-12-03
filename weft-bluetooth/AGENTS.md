# `:weft-bluetooth` Library

## Role

`weft-bluetooth` provides a Kotlin Multiplatform Bluetooth Low Energy (BLE) central client across
Android, iOS (`iosArm64`, `iosSimulatorArm64`), Desktop JVM (JVM 17), and Web (`wasmJs`). It scans
for nearby BLE peripherals, connects to an advertised peripheral, discovers its GATT services, and
reads, writes, or subscribes to characteristics. Android uses the Bluetooth LE platform APIs and
Apple uses Core Bluetooth, while Desktop and Web keep shared composition roots compiling by
reporting `BluetoothAdapterState.UNSUPPORTED`. Bluetooth Classic and local peripheral advertising
are outside this module's initial scope.

## Entry points

- `Bluetooth.kt` exposes scanning and GATT operations, and `BluetoothPlatform` is the platform boundary.
- `BluetoothPlatform.android.kt` and `BluetoothPlatform.ios.kt` implement the BLE central behavior against the mobile platform APIs.
- `jvmMain` (`BluetoothPlatform.jvm.kt`) and `wasmJsMain` (`BluetoothPlatform.wasmJs.kt`) report `BluetoothAdapterState.UNSUPPORTED` and fail `scan()` and `connect()` with `BluetoothFailureReason.OPERATION_NOT_SUPPORTED`.
- `koin/` registers the contribution that installs `Bluetooth`.

## Dependencies

- Depends on: `:weft-core` and Kotlin coroutines; the platform BLE APIs live in their own source sets. Desktop (`jvmMain`) and Web (`wasmJsMain`) add no external BLE SDK.
- Depended on by: apps that talk to a BLE peripheral.
- Hierarchy: this leaf sits under [the repository guide](../AGENTS.md).

## Milestones

- **M0 — Build and publication skeleton:** KMP Android, iOS, Desktop JVM 17, and `wasmJs` targets
  (`weft.kmp-library` plus `weft.kmp-desktop`) and Maven coordinates are configured; local
  compilation and POM validation pass.
- **M1 — Public contract:** scan/device models, GATT connection contract, typed failures, and Weft
  plugin registration are present.
- **M2 — Platform adapters:** Android and iOS BLE central adapters plus Desktop JVM and Web
  (`wasmJs`) `UNSUPPORTED` runtimes are present; CI compilation, runtime, permission, device, and
  consumer validation pending.
- **M3 — Release candidate:** pending Android/iOS consumer builds, hardware testing, background
  behavior review, and published-consumer validation.

## Rules

- Keep `Context`, `BluetoothDevice`, `BluetoothGatt`, `CBCentralManager`, `CBPeripheral`, and other
  platform types out of `commonMain`.
- Desktop and Web builds report `BluetoothAdapterState.UNSUPPORTED` and fail `scan()` and
  `connect()` with `OPERATION_NOT_SUPPORTED`; Web Bluetooth requires a Chromium secure context and
  a user gesture, so BLE scans are not started from a background flow.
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

- `./gradlew :weft-bluetooth:compileKotlinJvm :weft-bluetooth:compileKotlinWasmJs :weft-bluetooth:jvmTest`
- `./gradlew :weft-bluetooth:check`
- `./gradlew :weft-bluetooth:checkPomFileForKotlinMultiplatformPublication`

See [`docs/architecture/bluetooth.md`](../docs/architecture/bluetooth.md) for platform setup and
permission requirements.
