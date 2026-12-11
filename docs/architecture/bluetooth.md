# Bluetooth capability

Weft provides Bluetooth Low Energy (BLE) central behavior through the separate
`run.thespot.weft:weft-bluetooth` artifact. It scans for advertised peripherals, connects to one,
discovers GATT services, and reads, writes, or observes characteristics. Android uses the platform
Bluetooth LE APIs and iOS uses Core Bluetooth. Bluetooth Classic, local peripheral advertising,
pairing UI, and background connection guarantees are outside the initial capability.

## Add and install the capability

Use the BOM to align the artifact, or install it directly in `Weft`:

~~~kotlin
dependencies {
    implementation(platform("run.thespot.weft:weft-bom:2026.12.11"))
    implementation("run.thespot.weft:weft-bluetooth")
}

val weft = Weft {
    install(Bluetooth) {
        connectionTimeoutMillis = 15_000L
    }
}

val bluetooth = weft.get<BluetoothPlugin>()
val device = bluetooth.scan(
    BluetoothScanFilter(serviceUuids = setOf("0000180d-0000-1000-8000-00805f9b34fb")),
).first()
val connection = bluetooth.connect(device.id)
val services = connection.services.value
// Read or write a discovered characteristic, or collect connection.observe(...).
connection.disconnect()
~~~

Import `kotlinx.coroutines.flow.first` for the example above.

The Bluetooth artifact is not published yet. Use the coordinated release version that first
includes `weft-bluetooth` when resolving this example from Maven Central.

The scan is a cold `Flow`: collection starts scanning and cancellation stops it. A peripheral can
be emitted more than once as advertisement information changes. The device identifier is opaque
and platform-local; treat it as a short-lived connection handle rather than durable identity. The
connection discovers services and characteristics before `connect` returns. GATT UUID arguments
use canonical 128-bit strings. `observe` enables a notification/indication subscription when its
first collector starts and disables it after its last collector cancels.

For Koin apps, the artifact exposes `BluetoothWeftContribution` and `BluetoothKoinModule`. It
registers the same `Bluetooth` plugin as direct installation.

## Platform setup and permissions

The app owns permission disclosure, manifest and property-list entries, runtime prompts, and any
Bluetooth enable or settings flow. Weft checks authorization and reports typed
`BluetoothException` failures; it never prompts implicitly.

On Android, initialize the adapter once with an application context before scanning or connecting:

~~~kotlin
initializeWeftBluetooth(applicationContext)
~~~

For apps targeting Android 12 or later, scanning requires `BLUETOOTH_SCAN`; connecting requires
`BLUETOOTH_CONNECT`. On Android 11 and earlier, scanning requires `BLUETOOTH` and runtime location
permission, while connecting requires `BLUETOOTH`. Declare and request only the permissions used by
the app. If scan results can reveal physical location,
keep the appropriate location permission in the manifest. Android's `neverForLocation` scan flag
filters some BLE beacons, so only set it when the product can assert that it never derives location
from Bluetooth results. The app also owns any UI that enables Bluetooth.

On iOS, add `NSBluetoothAlwaysUsageDescription` with a product-specific explanation to the app's
`Info.plist`. Core Bluetooth requests access when the app first uses the central manager; the app
must handle the denied or restricted state. Do not request permission from a library initializer.

The public state stream reports radio availability, but platform details differ. Android scan
results can repeat and use the platform device address as an opaque ID. iOS reports Core Bluetooth's
peripheral UUID, which does not expose a Bluetooth MAC address. Do not rely on these IDs matching
between platforms or remaining stable after a reinstall.

On Desktop (`jvm`) and Web (`wasmJs`), `weft-bluetooth` keeps shared composition roots compiling
without shipping a Desktop BLE adapter or a Web Bluetooth client. Both targets report
`BluetoothAdapterState.UNSUPPORTED` on `state` and fail `scan()` and `connect()` with
`BluetoothException(BluetoothFailureReason.OPERATION_NOT_SUPPORTED, ...)`. Web Bluetooth requires a
Chromium secure context and a `navigator.bluetooth.requestDevice()` call from a user gesture, so
`weft-bluetooth` does not start BLE scans or GATT connections from a background flow.

## GATT behavior and limits

`BluetoothConnection.services` lists the services and characteristic properties discovered on the
remote peripheral. `read` and `write` fail with a typed error when the characteristic is missing,
does not advertise that operation, or the native operation fails. `observe` requires the
characteristic to support notifications or indications. The library serializes GATT operations per
connection and uses the configured connection timeout for connection, service discovery, reads,
writes, and notification setup.

The module does not negotiate MTU, persist device data, or promise a scan cadence, RSSI accuracy,
or background operation. Android and Apple may filter or batch scan results and can disconnect a
peripheral according to radio conditions and OS lifecycle policy. Apps that need a foreground
service, background mode, restoration, or automatic reconnection own those platform decisions.

## References

Reviewed 2026-11-30.

- [Android Bluetooth permissions](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)
- [Android BLE GATT connection](https://developer.android.com/develop/connectivity/bluetooth/ble/connect-gatt-server)
- [Android Bluetooth setup](https://developer.android.com/develop/connectivity/bluetooth/setup)
- [Apple: Transferring data between Bluetooth Low Energy devices](https://developer.apple.com/documentation/corebluetooth/transferring-data-between-bluetooth-low-energy-devices)
- [Apple: `CBCentralManager`](https://developer.apple.com/documentation/corebluetooth/cbcentralmanager)
- [Apple: `NSBluetoothAlwaysUsageDescription`](https://developer.apple.com/documentation/bundleresources/information_property_list/nsbluetoothalwaysusagedescription)
