package run.thespot.weft.bluetooth

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import run.thespot.weft.core.Weft
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

class DesktopBluetoothTest {
    @Test
    fun reportsUnsupportedStateAndRejectsScanAndConnect() = runBlocking {
        val weft = Weft {
            install(Bluetooth)
        }
        val bluetooth = assertIs<BluetoothPlugin>(weft.get<BluetoothPlugin>())

        assertEquals(BluetoothAdapterState.UNSUPPORTED, bluetooth.state.value)

        val scanError = assertFailsWith<BluetoothException> {
            bluetooth.scan().first()
        }
        assertEquals(BluetoothFailureReason.OPERATION_NOT_SUPPORTED, scanError.reason)

        val connectError = assertFailsWith<BluetoothException> {
            bluetooth.connect("AA:BB")
        }
        assertEquals(BluetoothFailureReason.OPERATION_NOT_SUPPORTED, connectError.reason)
    }
}
