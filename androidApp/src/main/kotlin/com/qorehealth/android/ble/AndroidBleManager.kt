package com.qorehealth.android.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import com.qorehealth.core.protocol.BigDataFrameAssembler
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.BleDeviceTransport
import com.qorehealth.core.protocol.BleError
import com.qorehealth.core.protocol.BleScanResult
import com.qorehealth.core.protocol.BluetoothSigLabels
import com.qorehealth.core.protocol.GattCharacteristicInfo
import com.qorehealth.core.protocol.GattDescriptorInfo
import com.qorehealth.core.protocol.GattServiceInfo
import com.qorehealth.core.protocol.LiveSensorStatus
import com.qorehealth.core.protocol.PacketDirection
import com.qorehealth.core.protocol.ProtocolVerificationStatus
import com.qorehealth.core.protocol.QoreActivitySlot
import com.qorehealth.core.protocol.QoreCommandFrames
import com.qorehealth.core.protocol.QoreHalfHourSeriesAssembler
import com.qorehealth.core.protocol.QoreHeartRateLogAssembler
import com.qorehealth.core.protocol.QoreSyncedVitals
import com.qorehealth.core.protocol.RawBlePacket
import com.qorehealth.core.protocol.RawGattCapture
import com.qorehealth.core.protocol.RealTimeReadingType
import com.qorehealth.core.protocol.SleepSyncStatus
import java.util.TimeZone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Android Bluetooth Low Energy transport & serialized GATT inspector.
 *
 * Reliability & honesty principles:
 * - Includes already-bonded & GATT-connected devices (bands stop advertising once paired).
 * - Delays `discoverServices()` briefly after `STATE_CONNECTED` and defers `close()` after `disconnect()`.
 * - Serializes all GATT reads, CCCD writes, and command writes through one FIFO queue with timeout guard.
 * - Strictly read-only: only reads standard SIG info services and sends read-only queries (`0x03`, `0x43`)
 *   when the verified `6e40fff0-...` command channel is actually discovered.
 * - Never fabricates sensor values or writes OTA/settings/reset commands.
 */
class AndroidBleManager(
    private val context: Context
) : BleDeviceTransport {

    private sealed interface GattOp {
        data class ReadChar(val characteristic: BluetoothGattCharacteristic) : GattOp
        data class EnableNotify(val characteristic: BluetoothGattCharacteristic) : GattOp
        data class WriteChar(val characteristic: BluetoothGattCharacteristic, val payload: ByteArray) : GattOp
    }

    private val bluetoothManager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    private val mainHandler = Handler(Looper.getMainLooper())
    private val json = Json { prettyPrint = true }

    @Volatile
    private var activeGatt: BluetoothGatt? = null
    @Volatile
    private var negotiatedMtu: Int? = null
    @Volatile
    private var opInFlight = false
    @Volatile
    private var userInitiatedDisconnect = false
    @Volatile
    private var lastTargetDevice: BleScanResult? = null
    @Volatile
    private var reconnectAttempt = 0
    @Volatile
    private var pendingConnectRunnable: Runnable? = null
    private val opQueue = ArrayDeque<GattOp>()
    private val readValues = ConcurrentHashMap<String, ByteArray>()
    private val readErrors = ConcurrentHashMap<String, String>()

    private val _connectionState = MutableStateFlow(BleConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    private val _scanResults = MutableStateFlow<List<BleScanResult>>(emptyList())
    override val scanResults: StateFlow<List<BleScanResult>> = _scanResults.asStateFlow()

    private val _connectedDevice = MutableStateFlow<BleScanResult?>(null)
    override val connectedDevice: StateFlow<BleScanResult?> = _connectedDevice.asStateFlow()

    private val _latestGattCapture = MutableStateFlow<RawGattCapture?>(null)
    override val latestGattCapture: StateFlow<RawGattCapture?> = _latestGattCapture.asStateFlow()

    private val _packetLog = MutableStateFlow<List<RawBlePacket>>(emptyList())
    override val packetLog: StateFlow<List<RawBlePacket>> = _packetLog.asStateFlow()

    private val _lastError = MutableStateFlow<BleError?>(null)
    override val lastError: StateFlow<BleError?> = _lastError.asStateFlow()

    private val _isBluetoothEnabled = MutableStateFlow(adapter?.isEnabled == true)
    override val isBluetoothEnabled: StateFlow<Boolean> = _isBluetoothEnabled.asStateFlow()

    private val _liveSensorStatus = MutableStateFlow(LiveSensorStatus())
    override val liveSensorStatus: StateFlow<LiveSensorStatus> = _liveSensorStatus.asStateFlow()

    private val _syncedActivitySlots = MutableStateFlow<List<QoreActivitySlot>>(emptyList())
    override val syncedActivitySlots: StateFlow<List<QoreActivitySlot>> = _syncedActivitySlots.asStateFlow()

    private val _syncedVitals = MutableStateFlow(QoreSyncedVitals())
    override val syncedVitals: StateFlow<QoreSyncedVitals> = _syncedVitals.asStateFlow()

    private val _sleepSyncStatus = MutableStateFlow(SleepSyncStatus())
    override val sleepSyncStatus: StateFlow<SleepSyncStatus> = _sleepSyncStatus.asStateFlow()

    private val activitySlotsByKey = ConcurrentHashMap<String, QoreActivitySlot>()
    private val bigDataAssembler = BigDataFrameAssembler()
    private val hrLogAssembler = QoreHeartRateLogAssembler()
    private val stressAssembler = QoreHalfHourSeriesAssembler(QoreCommandFrames.CMD_STRESS_LOG)
    private val hrvAssembler = QoreHalfHourSeriesAssembler(QoreCommandFrames.CMD_HRV_LOG)

    override val protocolStatus: ProtocolVerificationStatus = ProtocolVerificationStatus.PARTIALLY_VERIFIED

    private val reconnectRunnable = Runnable {
        val target = lastTargetDevice ?: return@Runnable
        if (userInitiatedDisconnect || adapter?.isEnabled != true || !hasConnectPermission()) return@Runnable
        val passive = reconnectAttempt >= MAX_DIRECT_RETRIES
        Log.i(TAG, "Auto-reconnect attempt=$reconnectAttempt passive=$passive addr=${target.address}")
        openGatt(target, autoConnect = passive, isReconnect = true)
    }
    private val scanTimeoutRunnable = Runnable { stopScan() }
    private val liveTimeoutRunnable = Runnable {
        val active = _liveSensorStatus.value.activeType ?: return@Runnable
        Log.w(TAG, "Live check timed out for $active")
        stopLiveCheckInternal("No ${active.label.lowercase()} reading received. Check fit and retry.")
    }
    private val opTimeoutRunnable = Runnable {
        Log.w(TAG, "GATT op timed out; advancing queue")
        opInFlight = false
        activeGatt?.let { advanceQueue(it) }
    }

    private val btStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val enabled = (state == BluetoothAdapter.STATE_ON)
                    _isBluetoothEnabled.value = enabled
                    if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                        mainHandler.removeCallbacks(reconnectRunnable)
                        closeGatt()
                        _connectedDevice.value = null
                        _connectionState.value = BleConnectionState.DISCONNECTED
                    } else if (enabled) {
                        seedBondedAndConnectedDevices()
                        if (!userInitiatedDisconnect && lastTargetDevice != null && activeGatt == null) {
                            reconnectAttempt = 0
                            scheduleReconnect(RECONNECT_BASE_DELAY_MS)
                        }
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    seedBondedAndConnectedDevices()
                }
            }
        }
    }

    init {
        runCatching {
            val filter = IntentFilter().apply {
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(btStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(btStateReceiver, filter)
            }
        }
        seedBondedAndConnectedDevices()
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val record = result.scanRecord
            val mfg = mutableMapOf<String, String>()
            record?.manufacturerSpecificData?.let { sparse ->
                for (i in 0 until sparse.size()) {
                    val companyId = sparse.keyAt(i)
                    val bytes = sparse.valueAt(i) ?: continue
                    mfg["0x%04x".format(companyId)] = BluetoothSigLabels.formatBytesHex(bytes)
                }
            }
            val safeName = if (hasConnectPermission()) {
                runCatching { device.name }.getOrNull() ?: record?.deviceName
            } else {
                record?.deviceName
            }
            val item = BleScanResult(
                address = device.address,
                name = safeName,
                rssi = result.rssi,
                serviceUuids = record?.serviceUuids?.map { it.uuid.toString() }.orEmpty(),
                manufacturerDataHex = mfg,
                lastSeenEpochMs = System.currentTimeMillis(),
                isConnectable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    result.isConnectable
                } else {
                    true
                }
            )
            _scanResults.update { existing ->
                val map = existing.associateBy { it.address }.toMutableMap()
                map[item.address] = item
                map.values.sortedByDescending { it.rssi }
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "onScanFailed errorCode=$errorCode")
            _connectionState.value = BleConnectionState.ERROR
            _lastError.value = BleError(
                code = "SCAN_FAILED_$errorCode",
                message = "Couldn't scan right now. Turn Bluetooth on and allow permissions."
            )
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (gatt != activeGatt) return
            Log.i(TAG, "onConnectionStateChange addr=${gatt.device.address} status=$status newState=$newState userDisconnect=$userInitiatedDisconnect")
            val isAuthError = status == BluetoothGatt.GATT_INSUFFICIENT_AUTHENTICATION ||
                status == BluetoothGatt.GATT_INSUFFICIENT_ENCRYPTION
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeGatt()
                if (isAuthError) {
                    mainHandler.removeCallbacks(reconnectRunnable)
                    _connectedDevice.value = null
                    _connectionState.value = BleConnectionState.ERROR
                    _lastError.value = BleError(
                        code = "GATT_AUTH_$status",
                        message = "Pairing encryption failed (status $status). Close any other companion app, toggle Bluetooth off/on, or re-pair in phone Settings."
                    )
                    return
                }
                val canRetry = !userInitiatedDisconnect && lastTargetDevice != null && adapter?.isEnabled == true
                if (canRetry) {
                    reconnectAttempt++
                    val delayMs = (RECONNECT_BASE_DELAY_MS * reconnectAttempt).coerceAtMost(RECONNECT_MAX_DELAY_MS)
                    _connectionState.value = BleConnectionState.RECONNECTING
                    if (reconnectAttempt >= MAX_DIRECT_RETRIES) {
                        _lastError.value = BleError(
                            code = "GATT_STATUS_$status",
                            message = "Waiting for device to come back in range (status $status)."
                        )
                    }
                    scheduleReconnect(delayMs)
                    return
                }
                _connectedDevice.value = null
                _connectionState.value = BleConnectionState.ERROR
                _lastError.value = BleError(
                    code = "GATT_STATUS_$status",
                    message = "Couldn't connect (status $status). Keep it close, close its other app, and try again."
                )
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    mainHandler.removeCallbacks(reconnectRunnable)
                    reconnectAttempt = 0
                    _lastError.value = null
                    _connectionState.value = BleConnectionState.DISCOVERING_SERVICES
                    opQueue.clear()
                    opInFlight = false
                    readValues.clear()
                    readErrors.clear()
                    negotiatedMtu = null
                    mainHandler.postDelayed({
                        if (gatt != activeGatt || !hasConnectPermission()) return@postDelayed
                        runCatching { gatt.discoverServices() }.onFailure { err ->
                            Log.e(TAG, "discoverServices failed", err)
                            _lastError.value = BleError("DISCOVER_FAILED", err.message ?: "Service discovery failed.")
                            _connectionState.value = BleConnectionState.ERROR
                        }
                    }, DISCOVER_DELAY_MS)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGatt()
                    val shouldReconnect = !userInitiatedDisconnect && lastTargetDevice != null && adapter?.isEnabled == true
                    if (shouldReconnect) {
                        reconnectAttempt = 0
                        _connectionState.value = BleConnectionState.RECONNECTING
                        scheduleReconnect(RECONNECT_BASE_DELAY_MS)
                    } else {
                        _connectedDevice.value = null
                        _connectionState.value = BleConnectionState.DISCONNECTED
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (gatt != activeGatt) return
            Log.i(TAG, "onServicesDiscovered status=$status count=${gatt.services.size}")
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = BleConnectionState.ERROR
                _lastError.value = BleError(
                    code = "SERVICES_STATUS_$status",
                    message = "Couldn't read this device's details."
                )
                return
            }
            _connectionState.value = BleConnectionState.CONNECTED
            logFullGattTable(gatt)
            snapshotGatt(gatt)
            enqueueAutoReadsAndProbes(gatt)
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (gatt != activeGatt) return
            Log.i(TAG, "onMtuChanged mtu=$mtu status=$status")
            if (status == BluetoothGatt.GATT_SUCCESS) {
                negotiatedMtu = mtu
                snapshotGatt(gatt)
            }
        }

        @Deprecated("Deprecated in API 33, kept for minSdk 26 compatibility")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            @Suppress("DEPRECATION")
            handleCharacteristicRead(gatt, characteristic, characteristic.value ?: ByteArray(0), status)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleCharacteristicRead(gatt, characteristic, value, status)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (gatt != activeGatt) return
            mainHandler.removeCallbacks(opTimeoutRunnable)
            opInFlight = false
            Log.i(TAG, "onDescriptorWrite char=${descriptor.characteristic.uuid} desc=${descriptor.uuid} status=$status")
            advanceQueue(gatt)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (gatt != activeGatt) return
            mainHandler.removeCallbacks(opTimeoutRunnable)
            opInFlight = false
            Log.i(TAG, "onCharacteristicWrite char=${characteristic.uuid} status=$status")
            advanceQueue(gatt)
        }

        @Deprecated("Deprecated in API 33, kept for minSdk 26 compatibility")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            @Suppress("DEPRECATION")
            recordNotification(characteristic.uuid.toString(), characteristic.value ?: ByteArray(0))
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            recordNotification(characteristic.uuid.toString(), value)
        }
    }

    private fun logFullGattTable(gatt: BluetoothGatt) {
        gatt.services.forEach { svc ->
            Log.i(TAG, "SVC ${svc.uuid} (primary=${svc.type == android.bluetooth.BluetoothGattService.SERVICE_TYPE_PRIMARY})")
            svc.characteristics.forEach { ch ->
                Log.i(TAG, "  CHR ${ch.uuid} props=${decodeProperties(ch.properties).joinToString(",")}")
                ch.descriptors.forEach { d ->
                    Log.i(TAG, "    DSC ${d.uuid}")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enqueueAutoReadsAndProbes(gatt: BluetoothGatt) {
        opQueue.clear()
        val sigReadableServices = setOf(
            "00001800-0000-1000-8000-00805f9b34fb",
            "0000180a-0000-1000-8000-00805f9b34fb",
            "0000180f-0000-1000-8000-00805f9b34fb"
        )
        // 1. Auto-read standard Bluetooth SIG info & Battery (read-only)
        gatt.services.filter { it.uuid.toString().lowercase() in sigReadableServices }.forEach { svc ->
            svc.characteristics.forEach { ch ->
                if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
                    opQueue.addLast(GattOp.ReadChar(ch))
                }
            }
        }
        // 2. Subscribe to Standard SIG Battery / HR notifications if present
        gatt.services.firstOrNull { it.uuid.toString().equals("0000180f-0000-1000-8000-00805f9b34fb", ignoreCase = true) }
            ?.characteristics?.firstOrNull { it.uuid.toString().equals("00002a19-0000-1000-8000-00805f9b34fb", ignoreCase = true) }
            ?.takeIf { (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 }
            ?.let { opQueue.addLast(GattOp.EnableNotify(it)) }

        gatt.services.firstOrNull { it.uuid.toString().equals("0000180d-0000-1000-8000-00805f9b34fb", ignoreCase = true) }
            ?.characteristics?.firstOrNull { it.uuid.toString().equals("00002a37-0000-1000-8000-00805f9b34fb", ignoreCase = true) }
            ?.takeIf { (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0 }
            ?.let { opQueue.addLast(GattOp.EnableNotify(it)) }

        // 3. If the Oudmon/QRing-family command service (6e40fff0-...) is present, subscribe & send strictly read-only queries
        val cmdSvc = gatt.services.firstOrNull {
            it.uuid.toString().equals(QoreCommandFrames.COMMAND_SERVICE_UUID, ignoreCase = true)
        }
        if (cmdSvc != null) {
            val notifyChar = cmdSvc.characteristics.firstOrNull {
                (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            }
            val writeChar = cmdSvc.characteristics.firstOrNull {
                (it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
            }
            if (notifyChar != null) {
                opQueue.addLast(GattOp.EnableNotify(notifyChar))
            }
            if (writeChar != null) {
                opQueue.addLast(
                    GattOp.WriteChar(
                        writeChar,
                        QoreCommandFrames.buildFrame16(QoreCommandFrames.CMD_BATTERY_OR_STATE)
                    )
                )
                opQueue.addLast(
                    GattOp.WriteChar(
                        writeChar,
                        QoreCommandFrames.buildFrame16(QoreCommandFrames.CMD_TODAY_TOTAL)
                    )
                )
                for (dayOffset in 0..6) {
                    opQueue.addLast(
                        GattOp.WriteChar(
                            writeChar,
                            QoreCommandFrames.buildActivityDayRequest(dayOffset)
                        )
                    )
                }
                opQueue.addLast(
                    GattOp.WriteChar(
                        writeChar,
                        QoreCommandFrames.buildStressLogRequest(0)
                    )
                )
                opQueue.addLast(
                    GattOp.WriteChar(
                        writeChar,
                        QoreCommandFrames.buildHrvLogRequest(0)
                    )
                )
                val nowMs = System.currentTimeMillis()
                val localEpochSec = (nowMs + TimeZone.getDefault().getOffset(nowMs)) / 1000L
                opQueue.addLast(
                    GattOp.WriteChar(
                        writeChar,
                        QoreCommandFrames.buildHeartRateLogRequest(localEpochSec)
                    )
                )
            }
        }

        // 4. Subscribe on bulk data channel and send verified read-only sleep (0x27) & SpO2 (0x2A) requests
        val bigSvc = gatt.services.firstOrNull {
            it.uuid.toString().equals(QoreCommandFrames.BIG_DATA_SERVICE_UUID, ignoreCase = true)
        }
        if (bigSvc != null) {
            val bigNotify = bigSvc.characteristics.firstOrNull {
                (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            }
            val bigWrite = bigSvc.characteristics.firstOrNull {
                (it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
            }
            if (bigNotify != null) {
                opQueue.addLast(GattOp.EnableNotify(bigNotify))
            }
            if (bigWrite != null) {
                opQueue.addLast(
                    GattOp.WriteChar(
                        bigWrite,
                        QoreCommandFrames.buildSleepRequest(0xFF)
                    )
                )
                opQueue.addLast(
                    GattOp.WriteChar(
                        bigWrite,
                        QoreCommandFrames.buildSpo2HistoryRequest()
                    )
                )
            }
        }

        if (!opInFlight) {
            advanceQueue(gatt)
        }
    }

    @SuppressLint("MissingPermission")
    private fun advanceQueue(gatt: BluetoothGatt) {
        if (gatt != activeGatt || !hasConnectPermission()) return
        if (opInFlight) return
        while (opQueue.isNotEmpty()) {
            when (val op = opQueue.removeFirst()) {
                is GattOp.ReadChar -> {
                    opInFlight = true
                    mainHandler.postDelayed(opTimeoutRunnable, OP_TIMEOUT_MS)
                    val ok = runCatching { gatt.readCharacteristic(op.characteristic) }.getOrDefault(false)
                    if (ok) return
                    mainHandler.removeCallbacks(opTimeoutRunnable)
                    opInFlight = false
                    readErrors["${op.characteristic.uuid}@${op.characteristic.instanceId}"] = "Read rejected"
                }
                is GattOp.EnableNotify -> {
                    val ch = op.characteristic
                    val localOk = runCatching { gatt.setCharacteristicNotification(ch, true) }.getOrDefault(false)
                    val cccd = ch.getDescriptor(UUID.fromString(QoreCommandFrames.CCCD_UUID))
                    if (!localOk || cccd == null) {
                        Log.w(TAG, "EnableNotify skipped char=${ch.uuid} localOk=$localOk hasCccd=${cccd != null}")
                        continue
                    }
                    opInFlight = true
                    mainHandler.postDelayed(opTimeoutRunnable, OP_TIMEOUT_MS)
                    val ok = runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == android.bluetooth.BluetoothStatusCodes.SUCCESS
                        } else {
                            @Suppress("DEPRECATION")
                            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            @Suppress("DEPRECATION")
                            gatt.writeDescriptor(cccd)
                        }
                    }.getOrDefault(false)
                    if (ok) return
                    mainHandler.removeCallbacks(opTimeoutRunnable)
                    opInFlight = false
                    Log.w(TAG, "writeDescriptor rejected char=${ch.uuid}")
                }
                is GattOp.WriteChar -> {
                    val ch = op.characteristic
                    val hex = BluetoothSigLabels.formatBytesHex(op.payload)
                    Log.i(TAG, "TX char=${ch.uuid} hex=$hex")
                    appendPacket(
                        RawBlePacket(
                            timestampEpochMs = System.currentTimeMillis(),
                            characteristicUuid = ch.uuid.toString().lowercase(),
                            direction = PacketDirection.WRITE,
                            payloadHex = hex
                        )
                    )
                    opInFlight = true
                    mainHandler.postDelayed(opTimeoutRunnable, OP_TIMEOUT_MS)
                    val writeType = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
                        BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                    } else {
                        BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                    }
                    val ok = runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            gatt.writeCharacteristic(ch, op.payload, writeType) == android.bluetooth.BluetoothStatusCodes.SUCCESS
                        } else {
                            ch.writeType = writeType
                            @Suppress("DEPRECATION")
                            ch.value = op.payload
                            @Suppress("DEPRECATION")
                            gatt.writeCharacteristic(ch)
                        }
                    }.getOrDefault(false)
                    if (ok) return
                    mainHandler.removeCallbacks(opTimeoutRunnable)
                    opInFlight = false
                    Log.w(TAG, "writeCharacteristic rejected char=${ch.uuid}")
                }
            }
        }
        snapshotGatt(gatt)
    }

    private fun handleCharacteristicRead(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        status: Int
    ) {
        if (gatt != activeGatt) return
        mainHandler.removeCallbacks(opTimeoutRunnable)
        opInFlight = false
        val key = "${characteristic.uuid}@${characteristic.instanceId}"
        val hex = BluetoothSigLabels.formatBytesHex(value)
        if (status == BluetoothGatt.GATT_SUCCESS) {
            readValues[key] = value
            val utf = BluetoothSigLabels.decodePrintableUtf8OrNull(value)
            Log.i(TAG, "READ char=${characteristic.uuid} hex=$hex utf8=${utf ?: "-"}")
            appendPacket(
                RawBlePacket(
                    timestampEpochMs = System.currentTimeMillis(),
                    characteristicUuid = characteristic.uuid.toString().lowercase(),
                    direction = PacketDirection.READ_RESPONSE,
                    payloadHex = hex
                )
            )
        } else {
            readErrors[key] = "GATT read error status=$status"
            Log.w(TAG, "READ FAILED char=${characteristic.uuid} status=$status")
        }
        snapshotGatt(gatt)
        advanceQueue(gatt)
    }

    private fun recordNotification(uuid: String, value: ByteArray) {
        val lowerUuid = uuid.lowercase()
        val hex = BluetoothSigLabels.formatBytesHex(value)
        Log.i(TAG, "RX NOTIFY char=$lowerUuid len=${value.size} hex=$hex")
        appendPacket(
            RawBlePacket(
                timestampEpochMs = System.currentTimeMillis(),
                characteristicUuid = lowerUuid,
                direction = PacketDirection.NOTIFICATION,
                payloadHex = hex
            )
        )
        if (lowerUuid == QoreCommandFrames.COMMAND_NOTIFY_CHAR_UUID) {
            QoreCommandFrames.parseTodayTotal(value)?.let { tot ->
                Log.i(TAG, "TOTAL steps=${tot.steps} dist=${tot.distanceMeters}m cal=${tot.caloriesCal}")
            }
            val activitySlot = QoreCommandFrames.parseActivitySlot(value, calorieScaleMultiplier = 10)
            if (activitySlot != null) {
                activitySlotsByKey[activitySlot.dedupKey] = activitySlot
                _syncedActivitySlots.value = activitySlotsByKey.values.sortedWith(
                    compareBy({ it.year }, { it.month }, { it.day }, { it.slotIndex })
                )
                Log.i(
                    TAG,
                    "ACT ${activitySlot.dedupKey} steps=${activitySlot.steps} dist=${activitySlot.distanceMeters}m cal=${activitySlot.caloriesCal}"
                )
            }
            hrLogAssembler.accept(value)?.let { hrMap ->
                Log.i(TAG, "HR_LOG count=${hrMap.size}")
                _syncedVitals.update {
                    it.copy(updatedAtEpochMs = System.currentTimeMillis(), hrSamplesByMinuteSlot = hrMap)
                }
            }
            stressAssembler.accept(value)?.let { stressMap ->
                Log.i(TAG, "STRESS_LOG count=${stressMap.size}")
                _syncedVitals.update {
                    it.copy(updatedAtEpochMs = System.currentTimeMillis(), stressByHalfHourSlot = stressMap)
                }
            }
            hrvAssembler.accept(value)?.let { hrvMap ->
                Log.i(TAG, "HRV_LOG count=${hrvMap.size}")
                _syncedVitals.update {
                    it.copy(updatedAtEpochMs = System.currentTimeMillis(), hrvByHalfHourSlot = hrvMap)
                }
            }
            val rt = QoreCommandFrames.parseRealTimeResponse(value)
            if (rt != null) {
                Log.i(TAG, "LIVE ${rt.type} err=${rt.errorCode} val=${rt.value} valid=${rt.isValidValue}")
                val now = System.currentTimeMillis()
                when {
                    rt.errorCode != 0 -> {
                        _liveSensorStatus.update {
                            it.copy(
                                lastErrorCode = rt.errorCode,
                                statusMessage = "Keep band snug on wrist (code ${rt.errorCode})."
                            )
                        }
                    }
                    rt.isValidValue -> {
                        val isActiveMatch = _liveSensorStatus.value.activeType == rt.type
                        if (!isActiveMatch) return
                        _liveSensorStatus.update {
                            when (rt.type) {
                                RealTimeReadingType.HEART_RATE -> it.copy(
                                    lastHrBpm = rt.value,
                                    lastHrEpochMs = now,
                                    lastErrorCode = null,
                                    statusMessage = "Heart rate: ${rt.value} bpm"
                                )
                                RealTimeReadingType.SPO2 -> it.copy(
                                    lastSpo2Percent = rt.value,
                                    lastSpo2EpochMs = now,
                                    lastErrorCode = null,
                                    statusMessage = "SpO₂: ${rt.value}%"
                                )
                            }
                        }
                        stopLiveCheckInternal(
                            if (rt.type == RealTimeReadingType.HEART_RATE) "Heart rate: ${rt.value} bpm"
                            else "SpO₂: ${rt.value}%"
                        )
                    }
                }
            }
        } else if (lowerUuid == QoreCommandFrames.BIG_DATA_NOTIFY_CHAR_UUID) {
            val completedFrames = bigDataAssembler.append(value)
            val now = System.currentTimeMillis()
            for (frame in completedFrames) {
                val payloadHex = BluetoothSigLabels.formatBytesHex(frame.payload)
                Log.i(
                    TAG,
                    "RX BIGDATA id=0x%02x len=%d crcValid=%s payload=%s".format(
                        frame.dataId,
                        frame.dataLen,
                        frame.crcValid,
                        payloadHex
                    )
                )
                if (frame.dataId == QoreCommandFrames.BIG_DATA_ID_SLEEP && frame.crcValid) {
                    val nights = frame.payload.firstOrNull()?.let { it.toInt() and 0xFF }
                    val msg = when {
                        frame.dataLen == 1 && nights == 0 -> "Band reports 0 sleep nights stored."
                        nights != null && nights > 0 -> "Received $nights sleep ${if (nights == 1) "night" else "nights"} (raw ${frame.dataLen}B logged for verification)."
                        else -> "Sleep response received (${frame.dataLen}B)."
                    }
                    _sleepSyncStatus.value = SleepSyncStatus(
                        lastCheckedEpochMs = now,
                        nightsReported = nights,
                        rawPayloadHex = payloadHex,
                        statusMessage = msg
                    )
                } else if (frame.dataId == QoreCommandFrames.BIG_DATA_ID_SPO2 && frame.crcValid) {
                    val spo2List = QoreCommandFrames.parseSpo2BigDataPayload(frame.payload)
                    Log.i(TAG, "SPO2_LOG count=${spo2List.size} min=${spo2List.minOrNull()} max=${spo2List.maxOrNull()}")
                    if (spo2List.isNotEmpty()) {
                        _syncedVitals.update {
                            it.copy(updatedAtEpochMs = now, spo2ValuesPercent = spo2List)
                        }
                    }
                }
            }
        }
    }

    private fun appendPacket(packet: RawBlePacket) {
        _packetLog.update { current -> (listOf(packet) + current).take(200) }
    }

    @SuppressLint("MissingPermission")
    private fun seedBondedAndConnectedDevices() {
        val btAdapter = adapter ?: return
        if (!hasConnectPermission()) return
        val known = mutableMapOf<String, BleScanResult>()
        _scanResults.value.forEach { known[it.address] = it }

        runCatching {
            btAdapter.bondedDevices.orEmpty().forEach { dev ->
                if (dev.type != BluetoothDevice.DEVICE_TYPE_CLASSIC) {
                    known.putIfAbsent(
                        dev.address,
                        BleScanResult(
                            address = dev.address,
                            name = runCatching { dev.name }.getOrNull(),
                            rssi = 0,
                            lastSeenEpochMs = System.currentTimeMillis(),
                            isConnectable = true
                        )
                    )
                }
            }
        }
        runCatching {
            bluetoothManager?.getConnectedDevices(BluetoothProfile.GATT).orEmpty().forEach { dev ->
                known.putIfAbsent(
                    dev.address,
                    BleScanResult(
                        address = dev.address,
                        name = runCatching { dev.name }.getOrNull(),
                        rssi = 0,
                        lastSeenEpochMs = System.currentTimeMillis(),
                        isConnectable = true
                    )
                )
            }
        }
        _scanResults.value = known.values.toList()
    }

    @SuppressLint("MissingPermission")
    override fun refreshBluetoothState() {
        _isBluetoothEnabled.value = adapter?.isEnabled == true
        seedBondedAndConnectedDevices()
    }

    @SuppressLint("MissingPermission")
    override fun startScan() {
        refreshBluetoothState()
        val btAdapter = adapter
        if (btAdapter == null) {
            _lastError.value = BleError("NO_BLUETOOTH", "This device does not expose a Bluetooth adapter.", recoverable = false)
            return
        }
        if (!btAdapter.isEnabled) {
            _lastError.value = BleError("BT_DISABLED", "Bluetooth is turned off. Turn it on to find nearby devices.")
            return
        }
        if (!hasScanPermission()) {
            _lastError.value = BleError("NO_SCAN_PERMISSION", "Bluetooth scan permission is required to discover nearby devices.")
            return
        }

        val scanner = btAdapter.bluetoothLeScanner
        if (scanner == null) {
            _lastError.value = BleError("NO_SCANNER", "BLE scanner unavailable on this device.")
            return
        }

        _lastError.value = null
        _scanResults.value = emptyList()
        seedBondedAndConnectedDevices()
        _connectionState.value = BleConnectionState.SCANNING
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        runCatching {
            scanner.startScan(null, settings, scanCallback)
            mainHandler.removeCallbacks(scanTimeoutRunnable)
            mainHandler.postDelayed(scanTimeoutRunnable, SCAN_DURATION_MS)
        }.onFailure { err ->
            _connectionState.value = BleConnectionState.ERROR
            _lastError.value = BleError("SCAN_EXCEPTION", err.message ?: "Unable to start BLE scan.")
        }
    }

    @SuppressLint("MissingPermission")
    override fun stopScan() {
        mainHandler.removeCallbacks(scanTimeoutRunnable)
        if (!hasScanPermission()) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        if (_connectionState.value == BleConnectionState.SCANNING) {
            _connectionState.value = if (_connectedDevice.value != null) {
                BleConnectionState.CONNECTED
            } else {
                BleConnectionState.DISCONNECTED
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun connect(device: BleScanResult) {
        stopScan()
        if (!hasConnectPermission()) {
            _lastError.value = BleError("NO_CONNECT_PERMISSION", "Bluetooth connect permission is required.")
            return
        }
        mainHandler.removeCallbacks(reconnectRunnable)
        pendingConnectRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingConnectRunnable = null
        userInitiatedDisconnect = false
        reconnectAttempt = 0
        lastTargetDevice = device
        _lastError.value = null

        val hadActiveGatt = activeGatt != null
        closeGatt()
        _connectedDevice.value = device
        _connectionState.value = BleConnectionState.CONNECTING

        if (hadActiveGatt) {
            // Wait until the previous BluetoothGatt handle has finished closing to avoid status 133 races.
            val r = Runnable {
                pendingConnectRunnable = null
                if (!userInitiatedDisconnect) {
                    openGatt(device, autoConnect = false, isReconnect = false)
                }
            }
            pendingConnectRunnable = r
            mainHandler.postDelayed(r, REOPEN_DELAY_MS)
        } else {
            openGatt(device, autoConnect = false, isReconnect = false)
        }
    }

    private fun scheduleReconnect(delayMs: Long) {
        mainHandler.removeCallbacks(reconnectRunnable)
        mainHandler.postDelayed(reconnectRunnable, delayMs)
    }

    @SuppressLint("MissingPermission")
    private fun openGatt(device: BleScanResult, autoConnect: Boolean, isReconnect: Boolean) {
        val btAdapter = adapter ?: return
        if (!hasConnectPermission()) return
        val remote = runCatching { btAdapter.getRemoteDevice(device.address) }.getOrNull() ?: run {
            _connectionState.value = BleConnectionState.ERROR
            _lastError.value = BleError("INVALID_ADDRESS", "Could not resolve Bluetooth address ${device.address}.")
            return
        }
        closeGatt()
        _connectedDevice.value = device
        _connectionState.value = if (isReconnect) BleConnectionState.RECONNECTING else BleConnectionState.CONNECTING
        Log.i(TAG, "openGatt addr=${device.address} autoConnect=$autoConnect isReconnect=$isReconnect")
        activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            remote.connectGatt(context, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            remote.connectGatt(context, autoConnect, gattCallback)
        }
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        stopScan()
        userInitiatedDisconnect = true
        mainHandler.removeCallbacks(reconnectRunnable)
        pendingConnectRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingConnectRunnable = null
        closeGatt()
        _connectedDevice.value = null
        _connectionState.value = BleConnectionState.DISCONNECTED
    }

    @SuppressLint("MissingPermission")
    override fun readStandardInfoIfPresent() {
        val gatt = activeGatt ?: return
        if (!hasConnectPermission()) return
        enqueueAutoReadsAndProbes(gatt)
    }

    @SuppressLint("MissingPermission")
    override fun startLiveCheck(type: RealTimeReadingType) {
        val gatt = activeGatt ?: run {
            _liveSensorStatus.update { it.copy(statusMessage = "Connect your band first.") }
            return
        }
        if (!hasConnectPermission()) return
        val cmdSvc = gatt.services.firstOrNull {
            it.uuid.toString().equals(QoreCommandFrames.COMMAND_SERVICE_UUID, ignoreCase = true)
        }
        val writeChar = cmdSvc?.characteristics?.firstOrNull {
            (it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
        }
        val notifyChar = cmdSvc?.characteristics?.firstOrNull {
            (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
        }
        if (writeChar == null || notifyChar == null) {
            _liveSensorStatus.update { it.copy(statusMessage = "Band does not expose command channel.") }
            return
        }

        mainHandler.removeCallbacks(liveTimeoutRunnable)
        val prev = _liveSensorStatus.value.activeType
        if (prev != null && prev != type) {
            opQueue.addLast(GattOp.WriteChar(writeChar, QoreCommandFrames.buildStopRealTime(prev)))
        }
        _liveSensorStatus.update {
            it.copy(
                activeType = type,
                lastErrorCode = null,
                statusMessage = "Measuring ${type.label.lowercase()}… Hold still (up to 40s)."
            )
        }
        opQueue.addLast(GattOp.EnableNotify(notifyChar))
        opQueue.addLast(GattOp.WriteChar(writeChar, QoreCommandFrames.buildStartRealTime(type)))
        mainHandler.postDelayed(liveTimeoutRunnable, LIVE_CHECK_TIMEOUT_MS)
        if (!opInFlight) advanceQueue(gatt)
    }

    override fun stopLiveCheck() {
        stopLiveCheckInternal("Stopped.")
    }

    @SuppressLint("MissingPermission")
    private fun stopLiveCheckInternal(message: String) {
        mainHandler.removeCallbacks(liveTimeoutRunnable)
        val active = _liveSensorStatus.value.activeType
        _liveSensorStatus.update { it.copy(activeType = null, statusMessage = message) }
        val gatt = activeGatt ?: return
        if (active == null || !hasConnectPermission()) return
        val writeChar = gatt.services.firstOrNull {
            it.uuid.toString().equals(QoreCommandFrames.COMMAND_SERVICE_UUID, ignoreCase = true)
        }?.characteristics?.firstOrNull {
            (it.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE)) != 0
        } ?: return
        opQueue.addLast(GattOp.WriteChar(writeChar, QoreCommandFrames.buildStopRealTime(active)))
        if (!opInFlight) advanceQueue(gatt)
    }

    @SuppressLint("MissingPermission")
    private fun snapshotGatt(gatt: BluetoothGatt) {
        val bondStateLabel = when (runCatching { gatt.device.bondState }.getOrNull()) {
            BluetoothDevice.BOND_BONDED -> "BONDED"
            BluetoothDevice.BOND_BONDING -> "BONDING"
            BluetoothDevice.BOND_NONE -> "NONE"
            else -> "UNKNOWN"
        }
        val services = gatt.services.map { svc ->
            val svcUuid = svc.uuid.toString().lowercase()
            GattServiceInfo(
                uuid = svcUuid,
                instanceId = svc.instanceId,
                isPrimary = svc.type == android.bluetooth.BluetoothGattService.SERVICE_TYPE_PRIMARY,
                displayLabel = BluetoothSigLabels.serviceLabel(svcUuid),
                characteristics = svc.characteristics.map { ch ->
                    val key = "${ch.uuid}@${ch.instanceId}"
                    val bytes = readValues[key]
                    GattCharacteristicInfo(
                        uuid = ch.uuid.toString().lowercase(),
                        instanceId = ch.instanceId,
                        properties = decodeProperties(ch.properties),
                        readValueHex = bytes?.let { BluetoothSigLabels.formatBytesHex(it) },
                        readValueUtf8 = bytes?.let { BluetoothSigLabels.decodePrintableUtf8OrNull(it) },
                        readError = readErrors[key],
                        descriptors = ch.descriptors.map { desc: BluetoothGattDescriptor ->
                            GattDescriptorInfo(uuid = desc.uuid.toString().lowercase())
                        }
                    )
                }
            )
        }
        _latestGattCapture.value = RawGattCapture(
            capturedAtEpochMs = System.currentTimeMillis(),
            deviceName = runCatching { gatt.device.name }.getOrNull() ?: _connectedDevice.value?.name,
            deviceAddress = gatt.device.address,
            bondState = bondStateLabel,
            mtu = negotiatedMtu,
            services = services,
            protocolStatus = ProtocolVerificationStatus.PARTIALLY_VERIFIED
        )
    }

    override fun clearError() {
        _lastError.value = null
    }

    override fun exportLatestGattJson(): String? {
        val capture = _latestGattCapture.value ?: return null
        return json.encodeToString(capture)
    }

    @SuppressLint("MissingPermission")
    private fun closeGatt() {
        mainHandler.removeCallbacks(opTimeoutRunnable)
        mainHandler.removeCallbacks(liveTimeoutRunnable)
        _liveSensorStatus.update { it.copy(activeType = null) }
        bigDataAssembler.reset()
        hrLogAssembler.reset()
        stressAssembler.reset()
        hrvAssembler.reset()
        opQueue.clear()
        opInFlight = false
        readValues.clear()
        readErrors.clear()
        negotiatedMtu = null
        val old = activeGatt
        activeGatt = null
        if (old != null) {
            if (hasConnectPermission()) {
                runCatching { old.disconnect() }
            }
            // Defer close briefly so Android finishes tearing down the client link cleanly
            mainHandler.postDelayed({ runCatching { old.close() } }, CLOSE_DELAY_MS)
        }
    }

    private fun decodeProperties(props: Int): List<String> = buildList {
        if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) add("READ")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) add("WRITE")
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) add("WRITE_NO_RSP")
        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) add("NOTIFY")
        if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) add("INDICATE")
    }

    private fun hasScanPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }

    private fun hasConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    companion object {
        private const val TAG = "QoreBle"
        private const val SCAN_DURATION_MS = 12_000L
        private const val DISCOVER_DELAY_MS = 450L
        private const val CLOSE_DELAY_MS = 250L
        private const val REOPEN_DELAY_MS = 450L
        private const val RECONNECT_BASE_DELAY_MS = 1_500L
        private const val RECONNECT_MAX_DELAY_MS = 6_000L
        private const val MAX_DIRECT_RETRIES = 3
        private const val OP_TIMEOUT_MS = 2_500L
        private const val LIVE_CHECK_TIMEOUT_MS = 40_000L

        val REQUIRED_PERMISSIONS: Array<String>
            get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    android.Manifest.permission.BLUETOOTH_SCAN,
                    android.Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
            }
    }
}
