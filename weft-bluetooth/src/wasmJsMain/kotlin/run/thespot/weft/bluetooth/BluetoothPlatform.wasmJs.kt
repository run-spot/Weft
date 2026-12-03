package run.thespot.weft.bluetooth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

@Suppress("UNUSED_PARAMETER")
internal actual fun createBluetoothPlugin(connectionTimeoutMillis: Long): BluetoothPlugin =
    WebBluetoothPlugin()

/**
 * Browser/Wasm [BluetoothPlugin] runtime for builds that include `weft-bluetooth` in a shared
 * composition root.
 *
 * Web Bluetooth requires a Chromium secure context and a `navigator.bluetooth.requestDevice()` call
 * triggered by a user gesture, so `weft-bluetooth` does not start scans or GATT connections from a
 * background flow. This runtime keeps shared composition roots compiling while reporting
 * [BluetoothAdapterState.UNSUPPORTED] and failing [scan] and [connect] with
 * [BluetoothFailureReason.OPERATION_NOT_SUPPORTED].
 */
private class WebBluetoothPlugin : BluetoothPlugin {
    override val state: StateFlow<BluetoothAdapterState> =
        MutableStateFlow(BluetoothAdapterState.UNSUPPORTED)

    @Suppress("UNUSED_PARAMETER")
    override fun scan(filter: BluetoothScanFilter): Flow<BluetoothDevice> = flow {
        throw BluetoothException(
            reason = BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
            message = UNSUPPORTED_MESSAGE,
        )
    }

    @Suppress("UNUSED_PARAMETER")
    override suspend fun connect(deviceId: String): BluetoothConnection {
        throw BluetoothException(
            reason = BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
            message = UNSUPPORTED_MESSAGE,
        )
    }

    private companion object {
        const val UNSUPPORTED_MESSAGE: String =
            "Web Bluetooth requires a Chromium secure context and a navigator.bluetooth.requestDevice() call from a user gesture, so weft-bluetooth does not start scans or GATT connections from a background flow."
    }
}
