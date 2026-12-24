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
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.BleDeviceTransport
import com.qorehealth.core.protocol.BleError
import com.qorehealth.core.protocol.BleScanResult
import com.qorehealth.core.protocol.BluetoothSigLabels
import com.qorehealth.core.protocol.GattCharacteristicInfo
import com.qorehealth.core.protocol.GattDescriptorInfo
import com.qorehealth.core.protocol.GattServiceInfo
import com.qorehealth.core.protocol.PacketDirection
import com.qorehealth.core.protocol.ProtocolVerificationStatus
import com.qorehealth.core.protocol.RawBlePacket
import com.qorehealth.core.protocol.RawGattCapture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Real Android Bluetooth Low Energy transport & GATT inspector.
 *
 * Strictly honest:
 * - Never fakes a connection or fabricates telemetry.
 * - Never writes guessed commands to unverified characteristics.
 * - Exposes raw discovered GATT tables as exportable JSON so the Pebble Qore
 *   PFB94 protocol can be verified against real hardware.
 */
class AndroidBleManager(
    private val context: Context
) : BleDeviceTransport {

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
    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()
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

    override val protocolStatus: ProtocolVerificationStatus = ProtocolVerificationStatus.NOT_VERIFIED

    private val scanTimeoutRunnable = Runnable { stopScan() }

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
            if (status != BluetoothGatt.GATT_SUCCESS) {
                closeGatt()
                _connectedDevice.value = null
                _connectionState.value = BleConnectionState.ERROR
                _lastError.value = BleError(
                    code = "GATT_STATUS_$status",
                    message = "Couldn't connect. Keep it close, close its other app, and try again."
                )
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    _connectionState.value = BleConnectionState.DISCOVERING_SERVICES
                    readValues.clear()
                    readErrors.clear()
                    negotiatedMtu = null
                    runCatching { gatt.discoverServices() }.onFailure { err ->
                        _lastError.value = BleError("DISCOVER_FAILED", err.message ?: "Service discovery failed.")
                        _connectionState.value = BleConnectionState.ERROR
                    }
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGatt()
                    _connectedDevice.value = null
                    _connectionState.value = BleConnectionState.DISCONNECTED
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = BleConnectionState.ERROR
                _lastError.value = BleError(
                    code = "SERVICES_STATUS_$status",
                    message = "Couldn't read this device's details."
                )
                return
            }
            _connectionState.value = BleConnectionState.CONNECTED
            snapshotGatt(gatt)
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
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

    private fun handleCharacteristicRead(
        gatt: BluetoothGatt,
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        status: Int
    ) {
        val key = "${characteristic.uuid}@${characteristic.instanceId}"
        if (status == BluetoothGatt.GATT_SUCCESS) {
            readValues[key] = value
            appendPacket(
                RawBlePacket(
                    timestampEpochMs = System.currentTimeMillis(),
                    characteristicUuid = characteristic.uuid.toString(),
                    direction = PacketDirection.READ_RESPONSE,
                    payloadHex = BluetoothSigLabels.formatBytesHex(value)
                )
            )
        } else {
            readErrors[key] = "GATT read error status=$status"
        }
        snapshotGatt(gatt)
        drainNextRead(gatt)
    }

    private fun recordNotification(uuid: String, value: ByteArray) {
        appendPacket(
            RawBlePacket(
                timestampEpochMs = System.currentTimeMillis(),
                characteristicUuid = uuid,
                direction = PacketDirection.NOTIFICATION,
                payloadHex = BluetoothSigLabels.formatBytesHex(value)
            )
        )
    }

    private fun appendPacket(packet: RawBlePacket) {
        _packetLog.update { current -> (listOf(packet) + current).take(200) }
    }

    @SuppressLint("MissingPermission")
    override fun refreshBluetoothState() {
        _isBluetoothEnabled.value = adapter?.isEnabled == true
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
        val btAdapter = adapter ?: return
        val remote = runCatching { btAdapter.getRemoteDevice(device.address) }.getOrNull() ?: run {
            _lastError.value = BleError("INVALID_ADDRESS", "Could not resolve Bluetooth address ${device.address}.")
            return
        }

        closeGatt()
        _lastError.value = null
        _connectedDevice.value = device
        _connectionState.value = BleConnectionState.CONNECTING

        activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            remote.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            remote.connectGatt(context, false, gattCallback)
        }
    }

    @SuppressLint("MissingPermission")
    override fun disconnect() {
        stopScan()
        closeGatt()
        _connectedDevice.value = null
        _connectionState.value = BleConnectionState.DISCONNECTED
    }

    /**
     * Reads ONLY standard Bluetooth SIG readable characteristics (e.g. Device Information
     * `0x180A`, Battery Level `0x180F`, Generic Access `0x1800`) if present on the device.
     * Never writes to or probes unknown vendor characteristics.
     */
    @SuppressLint("MissingPermission")
    override fun readStandardInfoIfPresent() {
        val gatt = activeGatt ?: return
        if (!hasConnectPermission()) return
        readQueue.clear()
        val allowedServices = setOf(
            "00001800-0000-1000-8000-00805f9b34fb",
            "0000180a-0000-1000-8000-00805f9b34fb",
            "0000180f-0000-1000-8000-00805f9b34fb"
        )
        gatt.services.filter { it.uuid.toString().lowercase() in allowedServices }.forEach { svc ->
            svc.characteristics.forEach { ch ->
                if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) {
                    readQueue.addLast(ch)
                }
            }
        }
        drainNextRead(gatt)
    }

    @SuppressLint("MissingPermission")
    private fun drainNextRead(gatt: BluetoothGatt) {
        while (readQueue.isNotEmpty()) {
            val next = readQueue.removeFirstOrNull() ?: return
            val started = runCatching { gatt.readCharacteristic(next) }.getOrDefault(false)
            if (started) return
            val key = "${next.uuid}@${next.instanceId}"
            readErrors[key] = "Read request rejected"
        }
        snapshotGatt(gatt)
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
            protocolStatus = ProtocolVerificationStatus.NOT_VERIFIED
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
        readQueue.clear()
        readValues.clear()
        readErrors.clear()
        negotiatedMtu = null
        val old = activeGatt
        activeGatt = null
        if (old != null) {
            if (hasConnectPermission()) {
                runCatching { old.disconnect() }
            }
            runCatching { old.close() }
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
        private const val SCAN_DURATION_MS = 12_000L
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
