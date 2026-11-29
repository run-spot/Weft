@file:OptIn(
    kotlinx.cinterop.BetaInteropApi::class,
    kotlinx.cinterop.ExperimentalForeignApi::class,
    kotlinx.coroutines.ExperimentalCoroutinesApi::class,
)

package run.thespot.weft.bluetooth

import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import platform.CoreBluetooth.CBAdvertisementDataLocalNameKey
import platform.CoreBluetooth.CBAdvertisementDataServiceUUIDsKey
import platform.CoreBluetooth.CBCentralManager
import platform.CoreBluetooth.CBCentralManagerDelegateProtocol
import platform.CoreBluetooth.CBCharacteristic
import platform.CoreBluetooth.CBCharacteristicPropertyIndicate
import platform.CoreBluetooth.CBCharacteristicPropertyNotify
import platform.CoreBluetooth.CBCharacteristicPropertyRead
import platform.CoreBluetooth.CBCharacteristicPropertyWrite
import platform.CoreBluetooth.CBCharacteristicPropertyWriteWithoutResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithoutResponse
import platform.CoreBluetooth.CBCharacteristicWriteWithResponse
import platform.CoreBluetooth.CBManagerStatePoweredOff
import platform.CoreBluetooth.CBManagerStatePoweredOn
import platform.CoreBluetooth.CBManagerStateResetting
import platform.CoreBluetooth.CBManagerStateUnauthorized
import platform.CoreBluetooth.CBManagerStateUnsupported
import platform.CoreBluetooth.CBManagerStateUnknown
import platform.CoreBluetooth.CBPeripheral
import platform.CoreBluetooth.CBPeripheralDelegateProtocol
import platform.CoreBluetooth.CBPeripheralStateConnected
import platform.CoreBluetooth.CBService
import platform.CoreBluetooth.CBUUID
import platform.Foundation.NSError
import platform.Foundation.NSData
import platform.Foundation.NSNumber
import platform.Foundation.create
import platform.darwin.NSObject

internal actual fun createBluetoothPlugin(connectionTimeoutMillis: Long): BluetoothPlugin =
    IosBluetoothPlugin(connectionTimeoutMillis)

private class IosBluetoothPlugin(
    private val connectionTimeoutMillis: Long,
) : BluetoothPlugin {
    private val mutableState = MutableStateFlow(BluetoothAdapterState.UNKNOWN)
    override val state: StateFlow<BluetoothAdapterState> = mutableState.asStateFlow()

    private val scanMutex = Mutex()
    private val discoveredPeripherals = mutableMapOf<String, CBPeripheral>()
    private val connections = mutableMapOf<String, IosBluetoothConnection>()
    private var central: CBCentralManager? = null
    private var activeScanChannel: SendChannel<BluetoothDevice>? = null
    private val centralDelegate = CentralDelegate()

    override fun scan(filter: BluetoothScanFilter): Flow<BluetoothDevice> = flow {
        ensurePoweredOn()
        scanMutex.withLock {
            callbackFlow {
                val manager = central ?: run {
                    close(
                        BluetoothException(
                            BluetoothFailureReason.BLUETOOTH_UNAVAILABLE,
                            "iOS Bluetooth central manager is unavailable.",
                        ),
                    )
                    return@callbackFlow
                }
                activeScanChannel = channel
                activeFilterNamePrefix = filter.namePrefix
                val services = filter.serviceUuids.takeIf { it.isNotEmpty() }
                    ?.map { CBUUID.UUIDWithString(it) }
                manager.scanForPeripheralsWithServices(services, options = null)
                awaitClose {
                    manager.stopScan()
                    if (activeScanChannel === channel) activeScanChannel = null
                    activeFilterNamePrefix = null
                }
            }.flowOn(Dispatchers.Main).collect { emit(it) }
        }
    }

    override suspend fun connect(deviceId: String): BluetoothConnection {
        ensurePoweredOn()
        val peripheral = withContext(Dispatchers.Main) {
            discoveredPeripherals[deviceId]
        } ?: throw BluetoothException(
            BluetoothFailureReason.DEVICE_NOT_FOUND,
            "The requested iOS peripheral was not discovered by this Bluetooth runtime.",
        )
        val manager = central ?: throw BluetoothException(
            BluetoothFailureReason.BLUETOOTH_UNAVAILABLE,
            "iOS Bluetooth central manager is unavailable.",
        )
        val info = BluetoothDevice(
            id = deviceId,
            name = peripheral.name,
            rssi = null,
        )
        val connection = IosBluetoothConnection(
            manager = manager,
            peripheral = peripheral,
            device = info,
            timeoutMillis = connectionTimeoutMillis,
            onClosed = { connections.remove(deviceId) },
        )
        withContext(Dispatchers.Main) {
            connections[deviceId] = connection
            manager.connectPeripheral(peripheral, options = null)
        }
        try {
            withTimeout(connectionTimeoutMillis) { connection.awaitReady() }
            return connection
        } catch (error: TimeoutCancellationException) {
            withContext(NonCancellable) { connection.disconnect() }
            throw BluetoothException(
                BluetoothFailureReason.CONNECTION_FAILED,
                "iOS Bluetooth connection or GATT service discovery timed out.",
                error,
            )
        } catch (error: CancellationException) {
            withContext(NonCancellable) { connection.disconnect() }
            throw error
        } catch (error: BluetoothException) {
            withContext(NonCancellable) { connection.disconnect() }
            throw error
        } catch (error: Exception) {
            withContext(NonCancellable) { connection.disconnect() }
            throw BluetoothException(
                BluetoothFailureReason.CONNECTION_FAILED,
                "iOS failed to connect to the BLE peripheral.",
                error,
            )
        }
    }

    private suspend fun ensurePoweredOn() {
        withContext(Dispatchers.Main) {
            if (central == null) central = CBCentralManager(delegate = centralDelegate, queue = null)
        }
        val adapterState = withTimeout(10_000L) {
            state.first { it != BluetoothAdapterState.UNKNOWN }
        }
        when (adapterState) {
            BluetoothAdapterState.POWERED_ON -> Unit
            BluetoothAdapterState.UNSUPPORTED -> throw BluetoothException(
                BluetoothFailureReason.BLUETOOTH_UNAVAILABLE,
                "This iOS device does not support Bluetooth Low Energy.",
            )
            BluetoothAdapterState.UNAUTHORIZED -> throw BluetoothException(
                BluetoothFailureReason.PERMISSION_REQUIRED,
                "Grant Bluetooth access in the iOS app permission flow.",
            )
            else -> throw BluetoothException(
                BluetoothFailureReason.BLUETOOTH_DISABLED,
                "Turn on Bluetooth in the iOS app's platform flow before continuing.",
            )
        }
    }

    private inner class CentralDelegate : NSObject(), CBCentralManagerDelegateProtocol {
        override fun centralManagerDidUpdateState(central: CBCentralManager) {
            mutableState.value = when (central.state) {
                CBManagerStateUnknown -> BluetoothAdapterState.UNKNOWN
                CBManagerStateResetting -> BluetoothAdapterState.RESETTING
                CBManagerStateUnsupported -> BluetoothAdapterState.UNSUPPORTED
                CBManagerStateUnauthorized -> BluetoothAdapterState.UNAUTHORIZED
                CBManagerStatePoweredOff -> BluetoothAdapterState.POWERED_OFF
                CBManagerStatePoweredOn -> BluetoothAdapterState.POWERED_ON
                else -> BluetoothAdapterState.UNKNOWN
            }
        }

        @ObjCSignatureOverride
        override fun centralManager(
            central: CBCentralManager,
            didDiscoverPeripheral: CBPeripheral,
            advertisementData: Map<Any?, *>,
            RSSI: NSNumber,
        ) {
            val id = didDiscoverPeripheral.identifier.UUIDString
            discoveredPeripherals[id] = didDiscoverPeripheral
            val localName = advertisementData[CBAdvertisementDataLocalNameKey] as? String
            val name = localName ?: didDiscoverPeripheral.name
            val serviceUuids = (advertisementData[CBAdvertisementDataServiceUUIDsKey] as? List<*>)
                .orEmpty()
                .filterIsInstance<CBUUID>()
                .mapTo(linkedSetOf()) { it.canonicalString() }
            activeScanChannel?.trySend(
                BluetoothDevice(
                    id = id,
                    name = name,
                    rssi = RSSI.intValue,
                    advertisedServiceUuids = serviceUuids,
                ).takeIf { activeFilterNamePrefix == null || it.name?.startsWith(activeFilterNamePrefix!!) == true }
                    ?: return,
            )
        }

        override fun centralManager(central: CBCentralManager, didConnectPeripheral: CBPeripheral) {
            connections[didConnectPeripheral.identifier.UUIDString]?.didConnect()
        }

        @ObjCSignatureOverride
        override fun centralManager(
            central: CBCentralManager,
            didFailToConnectPeripheral: CBPeripheral,
            error: NSError?,
        ) {
            connections[didFailToConnectPeripheral.identifier.UUIDString]?.didFailToConnect(error?.localizedDescription)
        }

        @ObjCSignatureOverride
        override fun centralManager(
            central: CBCentralManager,
            didDisconnectPeripheral: CBPeripheral,
            error: NSError?,
        ) {
            connections[didDisconnectPeripheral.identifier.UUIDString]?.didDisconnect(error?.localizedDescription)
        }
    }

    private var activeFilterNamePrefix: String? = null
}

private class IosBluetoothConnection(
    private val manager: CBCentralManager,
    private val peripheral: CBPeripheral,
    override val device: BluetoothDevice,
    private val timeoutMillis: Long,
    private val onClosed: () -> Unit,
) : BluetoothConnection {
    private val mutableState = MutableStateFlow(BluetoothConnectionState.CONNECTING)
    override val state: StateFlow<BluetoothConnectionState> = mutableState.asStateFlow()
    private val mutableServices = MutableStateFlow<List<BluetoothService>>(emptyList())
    override val services: StateFlow<List<BluetoothService>> = mutableServices.asStateFlow()
    private val ready = CompletableDeferred<Unit>()
    private val operationMutex = Mutex()
    private val notificationChannels = mutableMapOf<String, MutableSet<SendChannel<ByteArray>>>()
    private val notificationReadiness = mutableMapOf<String, CompletableDeferred<Unit>>()
    private var pendingCharacteristics: MutableSet<String> = mutableSetOf()
    private var pendingRead: PendingIosGattOperation<ByteArray>? = null
    private var pendingWrite: PendingIosGattOperation<Unit>? = null
    private var pendingNotify: PendingIosGattOperation<Unit>? = null
    private var pendingDisconnect: CompletableDeferred<Unit>? = null

    private val delegate = PeripheralDelegate()

    suspend fun awaitReady() = ready.await()

    fun didConnect() {
        peripheral.delegate = delegate
        peripheral.discoverServices(null)
    }

    fun didFailToConnect(message: String?) {
        ready.completeExceptionally(
            BluetoothException(
                BluetoothFailureReason.CONNECTION_FAILED,
                message ?: "iOS could not connect to the BLE peripheral.",
            ),
        )
        mutableState.value = BluetoothConnectionState.DISCONNECTED
        onClosed()
    }

    fun didDisconnect(message: String?) {
        mutableState.value = BluetoothConnectionState.DISCONNECTED
        failPendingOperations()
        ready.completeExceptionally(
            BluetoothException(
                BluetoothFailureReason.CONNECTION_FAILED,
                message ?: "The BLE peripheral disconnected before GATT discovery completed.",
            ),
        )
        pendingDisconnect?.complete(Unit)
        onClosed()
    }

    override suspend fun read(serviceUuid: String, characteristicUuid: String): ByteArray =
        operationMutex.withLock {
            val characteristic = withContext(Dispatchers.Main) { characteristic(serviceUuid, characteristicUuid) }
            if (characteristic.properties and CBCharacteristicPropertyRead == 0uL) {
                throw BluetoothException(
                    BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
                    "The GATT characteristic does not support reads.",
                )
            }
            withTimeout(timeoutMillis) {
                val operation = CompletableDeferred<ByteArray>()
                try {
                    withContext(Dispatchers.Main) {
                        pendingRead = PendingIosGattOperation(characteristic.UUID.canonicalString(), operation)
                        peripheral.readValueForCharacteristic(characteristic)
                    }
                    operation.await()
                } finally {
                    withContext(Dispatchers.Main) {
                        if (pendingRead?.deferred === operation) pendingRead = null
                    }
                }
            }
        }

    override suspend fun write(
        serviceUuid: String,
        characteristicUuid: String,
        value: ByteArray,
        withResponse: Boolean,
    ): Unit = operationMutex.withLock {
        val characteristic = withContext(Dispatchers.Main) { characteristic(serviceUuid, characteristicUuid) }
        val property = if (withResponse) CBCharacteristicPropertyWrite else CBCharacteristicPropertyWriteWithoutResponse
        if (characteristic.properties and property == 0uL) {
            throw BluetoothException(
                BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
                "The GATT characteristic does not support the requested write mode.",
            )
        }
        if (!withResponse) {
            withContext(Dispatchers.Main) {
                peripheral.writeValue(value.toNSData(), forCharacteristic = characteristic, type = CBCharacteristicWriteWithoutResponse)
            }
            return@withLock
        }
        withTimeout(timeoutMillis) {
            val operation = CompletableDeferred<Unit>()
            try {
                withContext(Dispatchers.Main) {
                    pendingWrite = PendingIosGattOperation(characteristic.UUID.canonicalString(), operation)
                    peripheral.writeValue(value.toNSData(), forCharacteristic = characteristic, type = CBCharacteristicWriteWithResponse)
                }
                operation.await()
            } finally {
                withContext(Dispatchers.Main) {
                    if (pendingWrite?.deferred === operation) pendingWrite = null
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(serviceUuid: String, characteristicUuid: String): Flow<ByteArray> = callbackFlow {
        val characteristic = runCatching { characteristic(serviceUuid, characteristicUuid) }
            .getOrElse { close(it); return@callbackFlow }
        val supportsUpdates = characteristic.properties and (
            CBCharacteristicPropertyNotify or CBCharacteristicPropertyIndicate
        ) != 0uL
        if (!supportsUpdates) {
            close(
                BluetoothException(
                    BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
                    "The GATT characteristic does not support notifications or indications.",
                ),
            )
            return@callbackFlow
        }
        val key = notificationKey(serviceUuid, characteristicUuid)
        val channels = notificationChannels.getOrPut(key) { mutableSetOf() }
        val firstCollector = channels.isEmpty()
        channels += channel
        val subscriptionReady = notificationReadiness.getOrPut(key) { CompletableDeferred() }
        if (firstCollector) {
            try {
                operationMutex.withLock {
                    withTimeout(timeoutMillis) {
                        val operation = CompletableDeferred<Unit>()
                        pendingNotify = PendingIosGattOperation(characteristic.UUID.canonicalString(), operation)
                        try {
                            peripheral.setNotifyValue(true, forCharacteristic = characteristic)
                            operation.await()
                        } finally {
                            pendingNotify = null
                        }
                    }
                }
                subscriptionReady.complete(Unit)
            } catch (error: Exception) {
                notificationChannels.remove(key)
                notificationReadiness.remove(key)
                subscriptionReady.completeExceptionally(error)
                close(error)
                return@callbackFlow
            }
        } else {
            try {
                withTimeout(timeoutMillis) { subscriptionReady.await() }
            } catch (error: Exception) {
                notificationChannels[key]?.remove(channel)
                close(error)
                return@callbackFlow
            }
        }
        awaitClose {
            val channels = notificationChannels[key]
            channels?.remove(channel)
            val lastCollector = channels.isNullOrEmpty()
            if (lastCollector) {
                notificationChannels.remove(key)
                notificationReadiness.remove(key)
            }
            if (lastCollector && mutableState.value == BluetoothConnectionState.CONNECTED) {
                peripheral.setNotifyValue(false, forCharacteristic = characteristic)
            }
        }
    }.flowOn(Dispatchers.Main)

    override suspend fun disconnect(): Unit = withContext(NonCancellable + Dispatchers.Main) {
        if (mutableState.value == BluetoothConnectionState.DISCONNECTED) return@withContext
        mutableState.value = BluetoothConnectionState.DISCONNECTING
        val disconnected = CompletableDeferred<Unit>()
        pendingDisconnect = disconnected
        manager.cancelPeripheralConnection(peripheral)
        try {
            withTimeout(5_000L) { disconnected.await() }
        } catch (_: TimeoutCancellationException) {
            mutableState.value = BluetoothConnectionState.DISCONNECTED
        } finally {
            pendingDisconnect = null
            failPendingOperations()
            peripheral.delegate = null
            onClosed()
        }
    }

    private fun characteristic(serviceUuid: String, characteristicUuid: String): CBCharacteristic {
        ensureConnected()
        if (!serviceUuid.isCanonicalBluetoothUuid() || !characteristicUuid.isCanonicalBluetoothUuid()) {
            throw BluetoothException(
                BluetoothFailureReason.CHARACTERISTIC_NOT_FOUND,
                "GATT service and characteristic identifiers must use canonical 128-bit UUID strings.",
            )
        }
        val service = peripheral.services.orEmpty().filterIsInstance<CBService>()
            .firstOrNull { it.UUID.canonicalString().equals(serviceUuid, ignoreCase = true) }
            ?: throw BluetoothException(
                BluetoothFailureReason.SERVICE_NOT_FOUND,
                "The requested GATT service was not discovered on this peripheral.",
            )
        return service.characteristics.orEmpty().filterIsInstance<CBCharacteristic>()
            .firstOrNull { it.UUID.canonicalString().equals(characteristicUuid, ignoreCase = true) }
            ?: throw BluetoothException(
                BluetoothFailureReason.CHARACTERISTIC_NOT_FOUND,
                "The requested GATT characteristic was not discovered on this peripheral.",
            )
    }

    private fun ensureConnected() {
        if (mutableState.value != BluetoothConnectionState.CONNECTED || peripheral.state != CBPeripheralStateConnected) {
            throw BluetoothException(
                BluetoothFailureReason.CONNECTION_FAILED,
                "The Bluetooth GATT connection is no longer active.",
            )
        }
    }

    private fun failPendingOperations() {
        val failure = BluetoothException(
            BluetoothFailureReason.CONNECTION_FAILED,
            "The Bluetooth GATT connection is no longer active.",
        )
        pendingRead?.deferred?.completeExceptionally(failure)
        pendingWrite?.deferred?.completeExceptionally(failure)
        pendingNotify?.deferred?.completeExceptionally(failure)
        pendingRead = null
        pendingWrite = null
        pendingNotify = null
        notificationChannels.values.flatten().forEach { it.close(failure) }
        notificationChannels.clear()
        notificationReadiness.values.forEach { it.completeExceptionally(failure) }
        notificationReadiness.clear()
    }

    private inner class PeripheralDelegate : NSObject(), CBPeripheralDelegateProtocol {
        override fun peripheral(peripheral: CBPeripheral, didDiscoverServices: NSError?) {
            if (didDiscoverServices != null) {
                ready.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.SERVICE_DISCOVERY_FAILED,
                        didDiscoverServices.localizedDescription,
                    ),
                )
                return
            }
            val services = peripheral.services.orEmpty().filterIsInstance<CBService>()
            if (services.isEmpty()) {
                publishDiscoveredServices()
                return
            }
            pendingCharacteristics = services.mapTo(mutableSetOf()) { it.UUID.canonicalString() }
            services.forEach { peripheral.discoverCharacteristics(null, forService = it) }
        }

        @ObjCSignatureOverride
        override fun peripheral(
            peripheral: CBPeripheral,
            didDiscoverCharacteristicsForService: CBService,
            error: NSError?,
        ) {
            if (error != null) {
                ready.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.SERVICE_DISCOVERY_FAILED,
                        error.localizedDescription,
                    ),
                )
                return
            }
            pendingCharacteristics.remove(didDiscoverCharacteristicsForService.UUID.canonicalString())
            if (pendingCharacteristics.isEmpty()) publishDiscoveredServices()
        }

        @ObjCSignatureOverride
        override fun peripheral(
            peripheral: CBPeripheral,
            didUpdateValueForCharacteristic: CBCharacteristic,
            error: NSError?,
        ) {
            val key = didUpdateValueForCharacteristic.UUID.canonicalString()
            val pending = pendingRead?.takeIf { it.key.equals(key, ignoreCase = true) }
            if (pending != null) {
                pendingRead = null
                if (error == null) {
                    pending.deferred.complete(didUpdateValueForCharacteristic.value.toByteArray())
                } else {
                    pending.deferred.completeExceptionally(
                        BluetoothException(BluetoothFailureReason.OPERATION_FAILED, error.localizedDescription),
                    )
                }
            }
            if (pending == null && error == null && didUpdateValueForCharacteristic.isNotifying) {
                val serviceUuid = didUpdateValueForCharacteristic.service?.UUID?.canonicalString()
                val notificationKey = serviceUuid?.let { "${it.lowercase()}/${key.lowercase()}" }
                val channels = notificationChannels[notificationKey]?.toList().orEmpty()
                val value = didUpdateValueForCharacteristic.value.toByteArray()
                channels.forEach { it.trySend(value.copyOf()) }
            }
        }

        @ObjCSignatureOverride
        override fun peripheral(
            peripheral: CBPeripheral,
            didWriteValueForCharacteristic: CBCharacteristic,
            error: NSError?,
        ) {
            val pending = pendingWrite
                ?.takeIf { it.key.equals(didWriteValueForCharacteristic.UUID.canonicalString(), ignoreCase = true) }
                ?: return
            pendingWrite = null
            if (error == null) {
                pending.deferred.complete(Unit)
            } else {
                pending.deferred.completeExceptionally(
                    BluetoothException(BluetoothFailureReason.OPERATION_FAILED, error.localizedDescription),
                )
            }
        }

        @ObjCSignatureOverride
        override fun peripheral(
            peripheral: CBPeripheral,
            didUpdateNotificationStateForCharacteristic: CBCharacteristic,
            error: NSError?,
        ) {
            val pending = pendingNotify
                ?.takeIf { it.key.equals(didUpdateNotificationStateForCharacteristic.UUID.canonicalString(), ignoreCase = true) }
                ?: return
            pendingNotify = null
            if (error == null) {
                pending.deferred.complete(Unit)
            } else {
                pending.deferred.completeExceptionally(
                    BluetoothException(BluetoothFailureReason.OPERATION_FAILED, error.localizedDescription),
                )
            }
        }
    }

    private fun publishDiscoveredServices() {
        val discovered = peripheral.services.orEmpty().filterIsInstance<CBService>().map { service ->
            BluetoothService(
                uuid = service.UUID.canonicalString(),
                characteristics = service.characteristics.orEmpty().filterIsInstance<CBCharacteristic>().map { characteristic ->
                    BluetoothCharacteristic(characteristic.UUID.canonicalString(), characteristic.weftProperties())
                },
            )
        }
        mutableServices.value = discovered
        mutableState.value = BluetoothConnectionState.CONNECTED
        ready.complete(Unit)
    }

    private fun CBCharacteristic.weftProperties(): Set<BluetoothCharacteristicProperty> = buildSet {
        if (properties and CBCharacteristicPropertyRead != 0uL) add(BluetoothCharacteristicProperty.READ)
        if (properties and CBCharacteristicPropertyWrite != 0uL) add(BluetoothCharacteristicProperty.WRITE)
        if (properties and CBCharacteristicPropertyWriteWithoutResponse != 0uL) {
            add(BluetoothCharacteristicProperty.WRITE_WITHOUT_RESPONSE)
        }
        if (properties and CBCharacteristicPropertyNotify != 0uL) add(BluetoothCharacteristicProperty.NOTIFY)
        if (properties and CBCharacteristicPropertyIndicate != 0uL) add(BluetoothCharacteristicProperty.INDICATE)
    }

    private fun notificationKey(serviceUuid: String, characteristicUuid: String) =
        "${serviceUuid.lowercase()}/${characteristicUuid.lowercase()}"
}

private data class PendingIosGattOperation<T>(
    val key: String,
    val deferred: CompletableDeferred<T>,
)

private fun CBUUID.canonicalString(): String {
    val raw = UUIDString.lowercase()
    return when (raw.length) {
        4 -> "0000$raw-0000-1000-8000-00805f9b34fb"
        8 -> "$raw-0000-1000-8000-00805f9b34fb"
        else -> raw
    }
}

private fun NSData?.toByteArray(): ByteArray {
    val data = this ?: return byteArrayOf()
    val length = data.length.toInt()
    if (length == 0) return byteArrayOf()
    val source = data.bytes ?: return byteArrayOf()
    val result = ByteArray(length)
    result.usePinned { pinned ->
        platform.posix.memcpy(pinned.addressOf(0), source, length.toULong())
    }
    return result
}

private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData.create(bytes = null, length = 0uL)
    return usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }
}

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
