package run.thespot.weft.bluetooth

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice as AndroidBluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattConnectionSettings
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Looper
import android.os.ParcelUuid
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val BLUETOOTH_CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

private object AndroidBluetoothRuntime {
    @Volatile
    var applicationContext: Context? = null
        private set

    private val mutableState = MutableStateFlow(BluetoothAdapterState.UNKNOWN)
    val state: StateFlow<BluetoothAdapterState> = mutableState.asStateFlow()

    @Synchronized
    fun initialize(context: Context) {
        val appContext = context.applicationContext ?: context
        if (applicationContext === appContext) return
        applicationContext?.let { oldContext ->
            runCatching { oldContext.unregisterReceiver(stateReceiver) }
        }
        applicationContext = appContext
        updateState()
        runCatching {
            val filter = IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                appContext.registerReceiver(stateReceiver, filter)
            }
        }
    }

    fun context(): Context? = applicationContext

    fun adapter(context: Context? = applicationContext): BluetoothAdapter? {
        val activeContext = context ?: return null
        val manager = activeContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    fun updateState(adapter: BluetoothAdapter? = adapter()) {
        mutableState.value = when {
            applicationContext == null -> BluetoothAdapterState.UNKNOWN
            adapter == null -> BluetoothAdapterState.UNSUPPORTED
            else -> try {
                when (adapter.state) {
                    BluetoothAdapter.STATE_ON -> BluetoothAdapterState.POWERED_ON
                    BluetoothAdapter.STATE_TURNING_ON,
                    BluetoothAdapter.STATE_TURNING_OFF -> BluetoothAdapterState.RESETTING
                    else -> BluetoothAdapterState.POWERED_OFF
                }
            } catch (_: SecurityException) {
                BluetoothAdapterState.UNAUTHORIZED
            }
        }
    }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateState()
        }
    }
}

/** Supplies the Android application context used by Bluetooth scans and connections. */
public fun initializeWeftBluetooth(context: Context): Unit {
    AndroidBluetoothRuntime.initialize(context)
}

internal actual fun createBluetoothPlugin(connectionTimeoutMillis: Long): BluetoothPlugin =
    AndroidBluetoothPlugin(connectionTimeoutMillis)

private class AndroidBluetoothPlugin(
    private val connectionTimeoutMillis: Long,
) : BluetoothPlugin {
    override val state: StateFlow<BluetoothAdapterState> = AndroidBluetoothRuntime.state

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun scan(filter: BluetoothScanFilter): Flow<BluetoothDevice> = callbackFlow {
        val context = AndroidBluetoothRuntime.context()
        if (context == null) {
            close(
                BluetoothException(
                    BluetoothFailureReason.PLATFORM_NOT_INITIALIZED,
                    "Call initializeWeftBluetooth(context) before scanning for BLE peripherals.",
                ),
            )
            return@callbackFlow
        }
        if (!context.hasBluetoothScanPermission()) {
            close(
                BluetoothException(
                    BluetoothFailureReason.PERMISSION_REQUIRED,
                    "Grant the app Bluetooth scan permission before scanning.",
                ),
            )
            return@callbackFlow
        }

        val adapter = AndroidBluetoothRuntime.adapter(context)
        if (adapter == null) {
            AndroidBluetoothRuntime.updateState(null)
            close(
                BluetoothException(
                    BluetoothFailureReason.BLUETOOTH_UNAVAILABLE,
                    "This Android device does not provide a Bluetooth adapter.",
                ),
            )
            return@callbackFlow
        }
        val bluetoothEnabled = if (context.hasBluetoothConnectPermission()) {
            runCatching { adapter.isEnabled }.getOrNull()
        } else {
            null
        }
        if (bluetoothEnabled == false) {
            AndroidBluetoothRuntime.updateState(adapter)
            close(
                BluetoothException(
                    BluetoothFailureReason.BLUETOOTH_DISABLED,
                    "Enable Bluetooth in the app's platform flow before scanning.",
                ),
            )
            return@callbackFlow
        }

        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            close(
                BluetoothException(
                    BluetoothFailureReason.BLUETOOTH_UNAVAILABLE,
                    "Android Bluetooth LE scanning is unavailable while the adapter is on.",
                ),
            )
            return@callbackFlow
        }

        val serviceFilters = filter.serviceUuids.map { uuid ->
            ScanFilter.Builder().setServiceUuid(ParcelUuid.fromString(uuid)).build()
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                result.toWeftDevice(filter.namePrefix)?.let(::trySend)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { result -> result.toWeftDevice(filter.namePrefix)?.let(::trySend) }
            }

            override fun onScanFailed(errorCode: Int) {
                close(
                    BluetoothException(
                        BluetoothFailureReason.OPERATION_FAILED,
                        "Android Bluetooth LE scan failed with status $errorCode.",
                    ),
                )
            }
        }

        try {
            scanner.startScan(serviceFilters, settings, callback)
        } catch (error: SecurityException) {
            close(
                BluetoothException(
                    BluetoothFailureReason.PERMISSION_REQUIRED,
                    "Android rejected the Bluetooth scan because permission is unavailable.",
                    error,
                ),
            )
            return@callbackFlow
        } catch (error: Exception) {
            close(
                BluetoothException(
                    BluetoothFailureReason.OPERATION_FAILED,
                    "Android failed to start Bluetooth LE scanning.",
                    error,
                ),
            )
            return@callbackFlow
        }

        if (context.hasBluetoothConnectPermission()) AndroidBluetoothRuntime.updateState(adapter)
        awaitClose { runCatching { scanner.stopScan(callback) } }
    }.flowOn(Dispatchers.Main)

    override suspend fun connect(deviceId: String): BluetoothConnection {
        val context = AndroidBluetoothRuntime.context()
            ?: throw BluetoothException(
                BluetoothFailureReason.PLATFORM_NOT_INITIALIZED,
                "Call initializeWeftBluetooth(context) before connecting to a BLE peripheral.",
            )
        if (!context.hasBluetoothConnectPermission()) {
            throw BluetoothException(
                BluetoothFailureReason.PERMISSION_REQUIRED,
                "Grant the app Bluetooth connection permission before connecting.",
            )
        }
        val adapter = AndroidBluetoothRuntime.adapter(context)
            ?: throw BluetoothException(
                BluetoothFailureReason.BLUETOOTH_UNAVAILABLE,
                "This Android device does not provide a Bluetooth adapter.",
            )
        if (!runCatching { adapter.isEnabled }.getOrDefault(false)) {
            AndroidBluetoothRuntime.updateState(adapter)
            throw BluetoothException(
                BluetoothFailureReason.BLUETOOTH_DISABLED,
                "Enable Bluetooth in the app's platform flow before connecting.",
            )
        }

        val device = try {
            adapter.getRemoteDevice(deviceId)
        } catch (error: IllegalArgumentException) {
            throw BluetoothException(
                BluetoothFailureReason.DEVICE_NOT_FOUND,
                "The Android Bluetooth device identifier is invalid or no longer available.",
                error,
            )
        }
        val connection = AndroidBluetoothConnection(
            context = context,
            remoteDevice = device,
            deviceInfo = BluetoothDevice(deviceId, runCatching { device.name }.getOrNull(), null),
            timeoutMillis = connectionTimeoutMillis,
        )
        return try {
            connection.open()
        } catch (error: CancellationException) {
            connection.closeNow()
            throw error
        } catch (error: SecurityException) {
            connection.closeNow()
            throw BluetoothException(
                BluetoothFailureReason.PERMISSION_REQUIRED,
                "Android rejected the Bluetooth connection because permission is unavailable.",
                error,
            )
        } catch (error: BluetoothException) {
            connection.closeNow()
            throw error
        } catch (error: Exception) {
            connection.closeNow()
            throw BluetoothException(
                BluetoothFailureReason.CONNECTION_FAILED,
                "Android failed to connect to the BLE peripheral.",
                error,
            )
        }
    }
}

private class AndroidBluetoothConnection(
    private val context: Context,
    private val remoteDevice: AndroidBluetoothDevice,
    deviceInfo: BluetoothDevice,
    private val timeoutMillis: Long,
) : BluetoothConnection {
    override val device: BluetoothDevice = deviceInfo
    private val mutableState = MutableStateFlow(BluetoothConnectionState.CONNECTING)
    override val state: StateFlow<BluetoothConnectionState> = mutableState.asStateFlow()
    private val mutableServices = MutableStateFlow<List<BluetoothService>>(emptyList())
    override val services: StateFlow<List<BluetoothService>> = mutableServices.asStateFlow()

    private val connectionReady = CompletableDeferred<Unit>()
    private val operationMutex = Mutex()
    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val notificationLock = Any()
    private val notificationChannels = mutableMapOf<String, MutableSet<SendChannel<ByteArray>>>()
    private val notificationReadiness = mutableMapOf<String, CompletableDeferred<Unit>>()
    @Volatile private var gatt: BluetoothGatt? = null
    @Volatile private var pendingRead: PendingGattOperation<ByteArray>? = null
    @Volatile private var pendingWrite: PendingGattOperation<Unit>? = null
    @Volatile private var pendingDescriptorWrite: PendingGattOperation<Unit>? = null
    @Volatile private var pendingDisconnect: CompletableDeferred<Unit>? = null

    suspend fun open(): BluetoothConnection {
        try {
            withContext(Dispatchers.Main) {
                gatt = if (Build.VERSION.SDK_INT >= 37) {
                    val settings = BluetoothGattConnectionSettings.Builder()
                        .setTransport(AndroidBluetoothDevice.TRANSPORT_LE)
                        .setAutoConnectEnabled(false)
                        .setAutomaticMtuEnabled(false)
                        .build()
                    remoteDevice.connectGatt(settings, context.mainExecutor, callback)
                } else {
                    @Suppress("DEPRECATION")
                    remoteDevice.connectGatt(context, false, callback)
                }
                    ?: throw BluetoothException(
                        BluetoothFailureReason.CONNECTION_FAILED,
                        "Android could not create a Bluetooth GATT connection.",
                    )
            }
            withTimeout(timeoutMillis) { connectionReady.await() }
            return this
        } catch (error: BluetoothException) {
            throw error
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.TimeoutCancellationException) {
                throw BluetoothException(
                    BluetoothFailureReason.CONNECTION_FAILED,
                    "Android Bluetooth connection or GATT service discovery timed out.",
                    error,
                )
            }
            throw error
        }
    }

    override suspend fun read(serviceUuid: String, characteristicUuid: String): ByteArray =
        operationMutex.withLock {
            val characteristic = characteristic(serviceUuid, characteristicUuid)
            if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_READ == 0) {
                throw BluetoothException(
                    BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
                    "The GATT characteristic does not support reads.",
                )
            }
            withTimeout(timeoutMillis) {
                val operation = CompletableDeferred<ByteArray>()
                pendingRead = PendingGattOperation(characteristic.uuid.toString(), operation)
                try {
                    if (gatt?.readCharacteristic(characteristic) != true) {
                        throw BluetoothException(
                            BluetoothFailureReason.OPERATION_FAILED,
                            "Android could not start the GATT characteristic read.",
                        )
                    }
                    operation.await()
                } finally {
                    pendingRead = null
                }
            }
        }

    override suspend fun write(
        serviceUuid: String,
        characteristicUuid: String,
        value: ByteArray,
        withResponse: Boolean,
    ): Unit = operationMutex.withLock {
        val characteristic = characteristic(serviceUuid, characteristicUuid)
        val requiredProperty = if (withResponse) {
            BluetoothGattCharacteristic.PROPERTY_WRITE
        } else {
            BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE
        }
        if (characteristic.properties and requiredProperty == 0) {
            throw BluetoothException(
                BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
                "The GATT characteristic does not support the requested write mode.",
            )
        }
        withTimeout(timeoutMillis) {
            val operation = CompletableDeferred<Unit>()
            if (withResponse) pendingWrite = PendingGattOperation(characteristic.uuid.toString(), operation)
            try {
                val activeGatt = gatt ?: throw disconnectedException()
                val writeType = if (withResponse) {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                }
                val accepted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    activeGatt.writeCharacteristic(characteristic, value, writeType) == BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    run {
                        characteristic.writeType = writeType
                        characteristic.value = value
                        activeGatt.writeCharacteristic(characteristic)
                    }
                }
                if (!accepted) {
                    throw BluetoothException(
                        BluetoothFailureReason.OPERATION_FAILED,
                        "Android could not start the GATT characteristic write.",
                    )
                }
                if (withResponse) operation.await()
            } finally {
                if (withResponse) pendingWrite = null
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observe(serviceUuid: String, characteristicUuid: String): Flow<ByteArray> = callbackFlow {
        val characteristic = runCatching { characteristic(serviceUuid, characteristicUuid) }
            .getOrElse { close(it); return@callbackFlow }
        val hasUpdates = characteristic.properties and (
            BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE
        ) != 0
        if (!hasUpdates) {
            close(
                BluetoothException(
                    BluetoothFailureReason.OPERATION_NOT_SUPPORTED,
                    "The GATT characteristic does not support notifications or indications.",
                ),
            )
            return@callbackFlow
        }

        val activeGatt = gatt
        if (activeGatt == null || mutableState.value != BluetoothConnectionState.CONNECTED) {
            close(disconnectedException())
            return@callbackFlow
        }

        val key = notificationKey(serviceUuid, characteristicUuid)
        val (firstCollector, subscriptionReady) = synchronized(notificationLock) {
            val channels = notificationChannels.getOrPut(key) { mutableSetOf() }
            val isFirst = channels.isEmpty()
            channels += channel
            isFirst to notificationReadiness.getOrPut(key) { CompletableDeferred() }
        }
        if (firstCollector) {
            try {
                operationMutex.withLock {
                    if (!activeGatt.setCharacteristicNotification(characteristic, true)) {
                        throw BluetoothException(
                            BluetoothFailureReason.OPERATION_FAILED,
                            "Android could not enable the GATT characteristic subscription.",
                        )
                    }
                    val descriptor = characteristic.getDescriptor(UUID.fromString(BLUETOOTH_CCCD_UUID))
                        ?: throw BluetoothException(
                            BluetoothFailureReason.OPERATION_FAILED,
                            "The notifying GATT characteristic is missing its client configuration descriptor.",
                        )
                    val descriptorValue = if (
                        characteristic.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0
                    ) {
                        BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    } else {
                        BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                    }
                    withTimeout(timeoutMillis) {
                        val operation = CompletableDeferred<Unit>()
                        pendingDescriptorWrite = PendingGattOperation(descriptor.uuid.toString(), operation)
                        try {
                            val accepted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                activeGatt.writeDescriptor(descriptor, descriptorValue) == BluetoothStatusCodes.SUCCESS
                            } else {
                                @Suppress("DEPRECATION")
                                run { descriptor.value = descriptorValue; activeGatt.writeDescriptor(descriptor) }
                            }
                            if (!accepted) {
                                throw BluetoothException(
                                    BluetoothFailureReason.OPERATION_FAILED,
                                    "Android could not start the GATT subscription request.",
                                )
                            }
                            operation.await()
                        } finally {
                            pendingDescriptorWrite = null
                        }
                    }
                }
                subscriptionReady.complete(Unit)
            } catch (error: Exception) {
                subscriptionReady.completeExceptionally(error)
                synchronized(notificationLock) {
                    notificationChannels.remove(key)
                    notificationReadiness.remove(key)
                }
                close(error)
                return@callbackFlow
            }
        } else {
            try {
                withTimeout(timeoutMillis) { subscriptionReady.await() }
            } catch (error: Exception) {
                synchronized(notificationLock) { notificationChannels[key]?.remove(channel) }
                close(error)
                return@callbackFlow
            }
        }

        awaitClose {
            val lastCollector = synchronized(notificationLock) {
                val channels = notificationChannels[key]
                channels?.remove(channel)
                if (channels.isNullOrEmpty()) {
                    notificationChannels.remove(key)
                    notificationReadiness.remove(key)
                    true
                } else {
                    false
                }
            }
            if (lastCollector) {
                runCatching { activeGatt.setCharacteristicNotification(characteristic, false) }
                coroutineScope.launch {
                    runCatching {
                        val descriptor = characteristic.getDescriptor(UUID.fromString(BLUETOOTH_CCCD_UUID))
                            ?: return@runCatching
                        val accepted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            activeGatt.writeDescriptor(descriptor, BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE) ==
                                BluetoothStatusCodes.SUCCESS
                        } else {
                            @Suppress("DEPRECATION")
                            run {
                                descriptor.value = BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                                activeGatt.writeDescriptor(descriptor)
                            }
                        }
                        accepted
                    }
                }
            }
        }
    }.flowOn(Dispatchers.Main)

    override suspend fun disconnect(): Unit = withContext(NonCancellable + Dispatchers.Main) {
        val activeGatt = gatt ?: run {
            mutableState.value = BluetoothConnectionState.DISCONNECTED
            return@withContext
        }
        if (mutableState.value == BluetoothConnectionState.DISCONNECTED) {
            activeGatt.close()
            gatt = null
            return@withContext
        }
        mutableState.value = BluetoothConnectionState.DISCONNECTING
        val disconnected = CompletableDeferred<Unit>()
        pendingDisconnect = disconnected
        try {
            activeGatt.disconnect()
            withTimeout(5_000L) { disconnected.await() }
        } catch (_: TimeoutCancellationException) {
            // Closing the GATT client below is the final cancellation path on timeout or radio loss.
        } finally {
            pendingDisconnect = null
            failPendingOperations()
            activeGatt.close()
            gatt = null
            mutableState.value = BluetoothConnectionState.DISCONNECTED
            coroutineScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
        }
    }

    fun closeNow() {
        failPendingOperations()
        pendingDisconnect?.complete(Unit)
        runCatching { gatt?.disconnect() }
        runCatching { gatt?.close() }
        gatt = null
        mutableState.value = BluetoothConnectionState.DISCONNECTED
        connectionReady.cancel()
        coroutineScope.coroutineContext[kotlinx.coroutines.Job]?.cancel()
    }

    private fun failPendingOperations() {
        val failure = disconnectedException()
        pendingRead?.deferred?.completeExceptionally(failure)
        pendingWrite?.deferred?.completeExceptionally(failure)
        pendingDescriptorWrite?.deferred?.completeExceptionally(failure)
        pendingRead = null
        pendingWrite = null
        pendingDescriptorWrite = null
        synchronized(notificationLock) {
            notificationChannels.values.flatten().forEach { it.close(failure) }
            notificationChannels.clear()
            notificationReadiness.values.forEach { it.completeExceptionally(failure) }
            notificationReadiness.clear()
        }
    }

    private fun characteristic(serviceUuid: String, characteristicUuid: String): BluetoothGattCharacteristic {
        ensureConnected()
        if (!serviceUuid.isCanonicalBluetoothUuid() || !characteristicUuid.isCanonicalBluetoothUuid()) {
            throw BluetoothException(
                BluetoothFailureReason.CHARACTERISTIC_NOT_FOUND,
                "GATT service and characteristic identifiers must use canonical 128-bit UUID strings.",
            )
        }
        val service = gatt?.getService(UUID.fromString(serviceUuid))
            ?: throw BluetoothException(
                BluetoothFailureReason.SERVICE_NOT_FOUND,
                "The requested GATT service was not discovered on this peripheral.",
            )
        return service.getCharacteristic(UUID.fromString(characteristicUuid))
            ?: throw BluetoothException(
                BluetoothFailureReason.CHARACTERISTIC_NOT_FOUND,
                "The requested GATT characteristic was not discovered on this peripheral.",
            )
    }

    private fun ensureConnected() {
        if (mutableState.value != BluetoothConnectionState.CONNECTED || gatt == null) {
            throw disconnectedException()
        }
    }

    private fun disconnectedException() = BluetoothException(
        BluetoothFailureReason.CONNECTION_FAILED,
        "The Bluetooth GATT connection is no longer active.",
    )

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                mutableState.value = BluetoothConnectionState.DISCONNECTED
                failPendingOperations()
                connectionReady.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.CONNECTION_FAILED,
                        "Android Bluetooth connection changed with status $status.",
                    ),
                )
                pendingDisconnect?.complete(Unit)
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    try {
                        if (gatt.discoverServices()) {
                            mutableState.value = BluetoothConnectionState.CONNECTING
                        } else {
                            connectionReady.completeExceptionally(
                                BluetoothException(
                                    BluetoothFailureReason.SERVICE_DISCOVERY_FAILED,
                                    "Android could not start GATT service discovery.",
                                ),
                            )
                        }
                    } catch (error: Exception) {
                        connectionReady.completeExceptionally(
                            BluetoothException(
                                BluetoothFailureReason.SERVICE_DISCOVERY_FAILED,
                                "Android failed to start GATT service discovery.",
                                error,
                            ),
                        )
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    mutableState.value = BluetoothConnectionState.DISCONNECTED
                    failPendingOperations()
                    connectionReady.completeExceptionally(
                        BluetoothException(
                            BluetoothFailureReason.CONNECTION_FAILED,
                            "The BLE peripheral disconnected before GATT service discovery completed.",
                        ),
                    )
                    pendingDisconnect?.complete(Unit)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                connectionReady.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.SERVICE_DISCOVERY_FAILED,
                        "Android GATT service discovery failed with status $status.",
                    ),
                )
                return
            }
            mutableServices.value = gatt.services.map { service ->
                BluetoothService(
                    uuid = service.uuid.toString(),
                    characteristics = service.characteristics.map { characteristic ->
                        BluetoothCharacteristic(characteristic.uuid.toString(), characteristic.weftProperties())
                    },
                )
            }
            mutableState.value = BluetoothConnectionState.CONNECTED
            connectionReady.complete(Unit)
        }

        @Deprecated("Kept for Android versions that invoke the legacy callback.")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            val pending = pendingRead?.takeIf { it.key.equals(characteristic.uuid.toString(), ignoreCase = true) }
                ?: return
            pendingRead = null
            if (status == BluetoothGatt.GATT_SUCCESS) {
                @Suppress("DEPRECATION")
                val value = characteristic.value ?: byteArrayOf()
                pending.deferred.complete(value.copyOf())
            } else {
                pending.deferred.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.OPERATION_FAILED,
                        "Android GATT characteristic read failed with status $status.",
                    ),
                )
            }
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int,
        ) {
            val pending = pendingRead?.takeIf { it.key.equals(characteristic.uuid.toString(), ignoreCase = true) }
                ?: return
            pendingRead = null
            if (status == BluetoothGatt.GATT_SUCCESS) {
                pending.deferred.complete(value.copyOf())
            } else {
                pending.deferred.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.OPERATION_FAILED,
                        "Android GATT characteristic read failed with status $status.",
                    ),
                )
            }
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            val pending = pendingWrite?.takeIf { it.key.equals(characteristic.uuid.toString(), ignoreCase = true) }
                ?: return
            pendingWrite = null
            if (status == BluetoothGatt.GATT_SUCCESS) {
                pending.deferred.complete(Unit)
            } else {
                pending.deferred.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.OPERATION_FAILED,
                        "Android GATT characteristic write failed with status $status.",
                    ),
                )
            }
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            val pending = pendingDescriptorWrite
                ?.takeIf { it.key.equals(descriptor.uuid.toString(), ignoreCase = true) }
                ?: return
            pendingDescriptorWrite = null
            if (status == BluetoothGatt.GATT_SUCCESS) {
                pending.deferred.complete(Unit)
            } else {
                pending.deferred.completeExceptionally(
                    BluetoothException(
                        BluetoothFailureReason.OPERATION_FAILED,
                        "Android GATT notification configuration failed with status $status.",
                    ),
                )
            }
        }

        @Deprecated("Kept for Android versions that invoke the legacy callback.")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            @Suppress("DEPRECATION")
            val value = characteristic.value ?: return
            emitNotification(characteristic, value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            emitNotification(characteristic, value)
        }
    }

    private fun emitNotification(characteristic: BluetoothGattCharacteristic, value: ByteArray) {
        val serviceUuid = characteristic.service?.uuid?.toString() ?: return
        val channels = synchronized(notificationLock) {
            notificationChannels[notificationKey(serviceUuid, characteristic.uuid.toString())]?.toList().orEmpty()
        }
        channels.forEach { it.trySend(value.copyOf()) }
    }

    private fun notificationKey(serviceUuid: String, characteristicUuid: String) =
        "${serviceUuid.lowercase()}/${characteristicUuid.lowercase()}"

    private fun BluetoothGattCharacteristic.weftProperties(): Set<BluetoothCharacteristicProperty> = buildSet {
        if (properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) add(BluetoothCharacteristicProperty.READ)
        if (properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) add(BluetoothCharacteristicProperty.WRITE)
        if (properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) {
            add(BluetoothCharacteristicProperty.WRITE_WITHOUT_RESPONSE)
        }
        if (properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) add(BluetoothCharacteristicProperty.NOTIFY)
        if (properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) add(BluetoothCharacteristicProperty.INDICATE)
    }
}

private data class PendingGattOperation<T>(
    val key: String,
    val deferred: CompletableDeferred<T>,
)

private fun Context.hasBluetoothScanPermission(): Boolean = if (
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
) {
    checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
} else {
    checkSelfPermission(Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED &&
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
}

private fun Context.hasBluetoothConnectPermission(): Boolean = if (
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
) {
    checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
} else {
    checkSelfPermission(Manifest.permission.BLUETOOTH) == PackageManager.PERMISSION_GRANTED
}

private fun ScanResult.toWeftDevice(namePrefix: String?): BluetoothDevice? {
    val advertisedName = scanRecord?.deviceName ?: runCatching { device.name }.getOrNull()
    if (namePrefix != null && advertisedName?.startsWith(namePrefix) != true) return null
    val services = scanRecord?.serviceUuids.orEmpty()
        .mapTo(linkedSetOf()) { it.uuid.toString() }
    return BluetoothDevice(
        id = device.address,
        name = advertisedName,
        rssi = rssi,
        advertisedServiceUuids = services,
    )
}

private fun String.isCanonicalBluetoothUuid(): Boolean =
    length == 36 && runCatching { UUID.fromString(this) }.isSuccess
