package run.thespot.weft.bluetooth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

@Suppress("UNUSED_PARAMETER")
internal actual fun createBluetoothPlugin(connectionTimeoutMillis: Long): BluetoothPlugin =
    DesktopBluetoothPlugin()

/**
 * Desktop JVM [BluetoothPlugin] runtime for builds that include `weft-bluetooth` in a shared
 * composition root.
 *
 * No Desktop (JVM) BLE central adapter ships in this module, so this runtime reports
 * [BluetoothAdapterState.UNSUPPORTED] and fails [scan] and [connect] with
 * [BluetoothFailureReason.OPERATION_NOT_SUPPORTED].
 */
private class DesktopBluetoothPlugin : BluetoothPlugin {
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
            "No Desktop (JVM) BLE adapter ships in weft-bluetooth; BLE central scanning and GATT operations are supported on Android and iOS."
    }
}
