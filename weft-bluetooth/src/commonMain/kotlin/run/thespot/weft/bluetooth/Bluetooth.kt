package run.thespot.weft.bluetooth

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.reflect.KClass
import run.thespot.weft.core.Weft
import run.thespot.weft.core.WeftPlugin

/** Current availability of the platform's Bluetooth Low Energy central manager. */
public enum class BluetoothAdapterState {
    UNKNOWN,
    RESETTING,
    UNSUPPORTED,
    UNAUTHORIZED,
    POWERED_OFF,
    POWERED_ON,
}

/** State of a connection to a remote BLE peripheral. */
public enum class BluetoothConnectionState {
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    DISCONNECTED,
}

/** Why a Bluetooth operation could not be started or completed. */
public enum class BluetoothFailureReason {
    PLATFORM_NOT_INITIALIZED,
    BLUETOOTH_UNAVAILABLE,
    BLUETOOTH_DISABLED,
    PERMISSION_REQUIRED,
    DEVICE_NOT_FOUND,
    CONNECTION_FAILED,
    SERVICE_DISCOVERY_FAILED,
    SERVICE_NOT_FOUND,
    CHARACTERISTIC_NOT_FOUND,
    OPERATION_NOT_SUPPORTED,
    OPERATION_FAILED,
}

/** A typed failure from the Bluetooth Low Energy central client. */
public class BluetoothException(
    public val reason: BluetoothFailureReason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** Scan constraints. Service UUIDs must use canonical 128-bit form. */
public class BluetoothScanFilter(
    /** Advertised GATT services; a peripheral must include at least one. Empty means no filter. */
    public val serviceUuids: Set<String> = emptySet(),
    /** Optional case-sensitive prefix applied to the advertised local name. */
    public val namePrefix: String? = null,
) {
    init {
        require(serviceUuids.all(String::isCanonicalBluetoothUuid)) {
            "serviceUuids must contain canonical 128-bit UUID strings"
        }
        require(namePrefix == null || namePrefix.isNotBlank()) { "namePrefix must not be blank" }
    }
}

/** A BLE peripheral reported by a platform scan. The [id] is an opaque platform identifier. */
public data class BluetoothDevice(
    public val id: String,
    public val name: String?,
    /** Most recent received signal strength indication in dBm, when reported. */
    public val rssi: Int?,
    /** Service UUIDs present in the advertisement, when the platform reports them. */
    public val advertisedServiceUuids: Set<String> = emptySet(),
)

/** GATT characteristic operations advertised by a remote peripheral. */
public enum class BluetoothCharacteristicProperty {
    READ,
    WRITE,
    WRITE_WITHOUT_RESPONSE,
    NOTIFY,
    INDICATE,
}

/** A remote GATT characteristic. */
public data class BluetoothCharacteristic(
    public val uuid: String,
    public val properties: Set<BluetoothCharacteristicProperty>,
)

/** A remote GATT service and its discovered characteristics. */
public data class BluetoothService(
    public val uuid: String,
    public val characteristics: List<BluetoothCharacteristic>,
)

/** Configuration for a Bluetooth central runtime. */
public class BluetoothConfig {
    /** Maximum time allowed to connect and discover GATT services. */
    public var connectionTimeoutMillis: Long = 15_000L
}

/** Installed Weft capability for scanning and communicating with BLE peripherals. */
public interface BluetoothPlugin {
    /** The latest platform radio state. The app owns any permission prompt or enable flow. */
    public val state: StateFlow<BluetoothAdapterState>

    /**
     * A cold stream of nearby BLE peripherals. Collecting starts scanning; cancelling collection
     * stops it. Scan permission must be granted before collection starts.
     */
    public fun scan(filter: BluetoothScanFilter = BluetoothScanFilter()): Flow<BluetoothDevice>

    /**
     * Connects to a peripheral previously reported by [scan], then discovers its GATT services.
     * The app must have connection permission. Call [BluetoothConnection.disconnect] when finished.
     */
    public suspend fun connect(deviceId: String): BluetoothConnection
}

/** Active GATT connection to a BLE peripheral. */
public interface BluetoothConnection {
    public val device: BluetoothDevice
    public val state: StateFlow<BluetoothConnectionState>
    /** Services and characteristics discovered during [BluetoothPlugin.connect]. */
    public val services: StateFlow<List<BluetoothService>>

    /** Reads a characteristic value. The characteristic must advertise the `READ` property. */
    public suspend fun read(serviceUuid: String, characteristicUuid: String): ByteArray

    /**
     * Writes [value] to a characteristic. With response is the default; callers can request a
     * write without response only if the characteristic advertises that property.
     */
    public suspend fun write(
        serviceUuid: String,
        characteristicUuid: String,
        value: ByteArray,
        withResponse: Boolean = true,
    )

    /**
     * A cold stream of notifications or indications. Collection enables the GATT subscription;
     * cancelling collection disables it when no other collector is using the characteristic.
     */
    public fun observe(serviceUuid: String, characteristicUuid: String): Flow<ByteArray>

    /** Closes the native connection. Repeated calls are safe. */
    public suspend fun disconnect()
}

/** Native Android Bluetooth LE and Apple Core Bluetooth adapter. */
public object Bluetooth : WeftPlugin<BluetoothConfig, BluetoothPlugin> {
    override val type: KClass<BluetoothPlugin> = BluetoothPlugin::class

    override val pluginName: String = "Bluetooth"

    override fun prepare(block: BluetoothConfig.() -> Unit): BluetoothPlugin {
        val config = BluetoothConfig().apply(block)
        require(config.connectionTimeoutMillis > 0L) {
            "connectionTimeoutMillis must be positive"
        }
        return createBluetoothPlugin(config.connectionTimeoutMillis)
    }

    override fun install(plugin: BluetoothPlugin, scope: Weft): Unit = Unit
}

internal expect fun createBluetoothPlugin(connectionTimeoutMillis: Long): BluetoothPlugin

private fun String.isCanonicalBluetoothUuid(): Boolean =
    length == 36 &&
        this[8] == '-' && this[13] == '-' && this[18] == '-' && this[23] == '-' &&
        allIndexed { index, char ->
            index == 8 || index == 13 || index == 18 || index == 23 || char.isHexDigit()
        }

private inline fun String.allIndexed(predicate: (Int, Char) -> Boolean): Boolean {
    for (index in indices) if (!predicate(index, this[index])) return false
    return true
}

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
