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
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import com.qorehealth.core.protocol.BluetoothSigLabels
import com.qorehealth.core.protocol.ScaleStatus
import com.qorehealth.core.protocol.SmartScaleState
import com.qorehealth.core.protocol.SmartScaleUuids
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Independent, strictly read-only BLE transport for smart bathroom scales
 * (starting with Dr Trust SSW526) so the user's primary band/ring stays
 * connected uninterrupted.
 */
class SmartScaleManager(
    private val context: Context
) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var activeGatt: BluetoothGatt? = null
    @Volatile
    private var writeChar: BluetoothGattCharacteristic? = null
    @Volatile
    private var configSent = false
    @Volatile
    private var pendingConfigParams = ConfigParams()
    @Volatile
    private var autoListenEnabled = false
    @Volatile
    private var knownScaleAddress: String? = null
    @Volatile
    private var profileProvider: (() -> ScaleProfile)? = null
    @Volatile
    private var passiveScanActive = false
    @Volatile
    private var passiveGattArmed = false
    @Volatile
    private var manualSessionActive = false
    @Volatile
    var onScaleConnected: ((address: String, name: String?) -> Unit)? = null
    @Volatile
    private var opInFlight = false
    @Volatile
    private var lastLiveKg: Double? = null
    @Volatile
    private var stableRepeatCount = 0
    @Volatile
    private var lockedWeightSaved = false
    @Volatile
    private var lastImpedanceOhm: Int? = null
    private val notifyQueue = ArrayDeque<BluetoothGattCharacteristic>()

    data class ScaleProfile(
        val heightCm: Int = 170,
        val ageYears: Int = 28,
        val isMale: Boolean = true,
        val initialWeightKg: Double = 70.0,
        val targetWeightKg: Double = initialWeightKg
    )

    private data class ConfigParams(
        val heightCm: Int = 170,
        val ageYears: Int = 28,
        val isMale: Boolean = true,
        val initialWeightKg: Double = 70.0,
        val targetWeightKg: Double = initialWeightKg
    )

    private val rearmPassiveRunnable = Runnable {
        armPassiveIfReady()
    }

    private val _state = MutableStateFlow(SmartScaleState())
    val state: StateFlow<SmartScaleState> = _state.asStateFlow()

    private val scanTimeoutRunnable = Runnable {
        if (_state.value.status == ScaleStatus.SCANNING) {
            stopScanInternal()
            _state.update {
                it.copy(
                    status = ScaleStatus.IDLE,
                    statusMessage = "No scale found. Step on it to wake it up, then retry."
                )
            }
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val record = result.scanRecord
            val name = if (hasConnectPermission()) {
                runCatching { device.name }.getOrNull() ?: record?.deviceName
            } else {
                record?.deviceName
            }
            val serviceUuids = record?.serviceUuids?.map { it.uuid.toString() }.orEmpty()
            if (!SmartScaleUuids.looksLikeSmartScale(name, serviceUuids)) return

            val rawAdv = record?.bytes?.let { BluetoothSigLabels.formatBytesHex(it) }.orEmpty()
            Log.i(
                TAG,
                "ADV name=${name ?: "?"} addr=${device.address} rssi=${result.rssi} svcs=$serviceUuids raw=$rawAdv"
            )
            record?.manufacturerSpecificData?.let { sparse ->
                for (i in 0 until sparse.size()) {
                    val cid = sparse.keyAt(i)
                    val data = sparse.valueAt(i) ?: continue
                    Log.i(TAG, "ADV_MFG cid=0x%04x hex=%s".format(cid, BluetoothSigLabels.formatBytesHex(data)))
                }
            }

            if (_state.value.status == ScaleStatus.SCANNING || (passiveScanActive && activeGatt == null)) {
                stopScanInternal()
                connectInternal(device, name, autoConnect = false)
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e(TAG, "Scale scan failed code=$errorCode")
            _state.update {
                it.copy(status = ScaleStatus.ERROR, statusMessage = "Scan failed ($errorCode).")
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (gatt != activeGatt) return
            Log.i(TAG, "onConnectionStateChange addr=${gatt.device.address} status=$status newState=$newState")
            if (status != BluetoothGatt.GATT_SUCCESS) {
                val wasPassive = passiveGattArmed && _state.value.capturedPacketCount == 0
                closeGatt()
                if (wasPassive) {
                    _state.update { it.copy(status = ScaleStatus.IDLE, statusMessage = null) }
                } else {
                    _state.update {
                        it.copy(
                            status = ScaleStatus.ERROR,
                            statusMessage = "Scale disconnected (status $status). Step on it and retry."
                        )
                    }
                }
                manualSessionActive = false
                schedulePassiveRearm()
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    val wasPassive = passiveGattArmed
                    passiveGattArmed = false
                    lastLiveKg = null
                    stableRepeatCount = 0
                    lockedWeightSaved = false
                    lastImpedanceOhm = null
                    configSent = false
                    opInFlight = false
                    profileProvider?.invoke()?.let { prof ->
                        pendingConfigParams = ConfigParams(
                            heightCm = prof.heightCm,
                            ageYears = prof.ageYears,
                            isMale = prof.isMale,
                            initialWeightKg = prof.initialWeightKg,
                            targetWeightKg = prof.targetWeightKg
                        )
                    }
                    val devAddr = gatt.device.address
                    val devName = if (hasConnectPermission()) runCatching { gatt.device.name }.getOrNull() else null
                    if (!devAddr.isNullOrBlank()) {
                        knownScaleAddress = devAddr
                        onScaleConnected?.invoke(devAddr, devName)
                    }
                    Log.i(TAG, "SCALE_CONNECTED addr=$devAddr passive=$wasPassive")
                    _state.update {
                        it.copy(
                            status = ScaleStatus.CONNECTED,
                            deviceName = devName ?: it.deviceName ?: "Smart scale",
                            deviceAddress = devAddr,
                            capturedPacketCount = 0,
                            statusMessage = "Connected. Reading…"
                        )
                    }
                    mainHandler.postDelayed({
                        if (gatt == activeGatt && hasConnectPermission()) {
                            runCatching { gatt.discoverServices() }
                        }
                    }, 350L)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    val hadPackets = _state.value.capturedPacketCount > 0
                    val wasManual = manualSessionActive
                    manualSessionActive = false
                    closeGatt()
                    _state.update {
                        it.copy(
                            status = if (hadPackets || wasManual) ScaleStatus.DISCONNECTED else ScaleStatus.IDLE,
                            statusMessage = when {
                                hadPackets && it.latestReading?.impedanceOhm != null ->
                                    "%.2f kg · Scan complete".format(it.latestReading!!.weightKg)
                                hadPackets -> "Weigh-in complete."
                                wasManual -> "Scale went to sleep. Step on it to wake it."
                                else -> null
                            }
                        )
                    }
                    schedulePassiveRearm()
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (gatt != activeGatt) return
            Log.i(TAG, "onServicesDiscovered status=$status count=${gatt.services.size}")
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _state.update { it.copy(status = ScaleStatus.ERROR, statusMessage = "Service discovery failed ($status).") }
                return
            }
            notifyQueue.clear()
            writeChar = null
            configSent = false
            opInFlight = false
            gatt.services.forEach { svc ->
                val svcUuid = svc.uuid.toString().lowercase()
                Log.i(TAG, "SVC $svcUuid")
                svc.characteristics.forEach { ch ->
                    val chUuid = ch.uuid.toString().lowercase()
                    if (chUuid == SmartScaleUuids.DR_TRUST_WRITE_CHAR) {
                        writeChar = ch
                    }
                    val props = buildList {
                        if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0) add("R")
                        if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) add("W")
                        if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) add("WNR")
                        if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) add("N")
                        if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) add("I")
                    }.joinToString(",")
                    Log.i(TAG, "  CHR $chUuid [$props]")
                    ch.descriptors.forEach { d -> Log.i(TAG, "    DSC ${d.uuid}") }
                    val isSubscribable = (ch.properties and (BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE)) != 0
                    if (isSubscribable && (
                            svcUuid == SmartScaleUuids.DR_TRUST_VENDOR_SERVICE ||
                                svcUuid == SmartScaleUuids.SIG_WEIGHT_SCALE_SERVICE ||
                                svcUuid == SmartScaleUuids.SIG_BODY_COMPOSITION_SERVICE ||
                                chUuid == SmartScaleUuids.DR_TRUST_NOTIFY_CHAR ||
                                chUuid == SmartScaleUuids.SIG_WEIGHT_MEASUREMENT_CHAR ||
                                chUuid == SmartScaleUuids.SIG_BODY_COMPOSITION_CHAR
                            )
                    ) {
                        notifyQueue.addLast(ch)
                    }
                }
            }
            _state.update {
                it.copy(
                    status = ScaleStatus.CONNECTED,
                    statusMessage = "Stand barefoot on scale (${notifyQueue.size} channels listening)…"
                )
            }
            advanceNotifyQueue(gatt)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (gatt != activeGatt) return
            Log.i(TAG, "onDescriptorWrite char=${descriptor.characteristic.uuid} status=$status")
            opInFlight = false
            if (status == BluetoothGatt.GATT_SUCCESS &&
                descriptor.characteristic.uuid.toString().equals(SmartScaleUuids.DR_TRUST_NOTIFY_CHAR, ignoreCase = true)
            ) {
                sendDrTrustConfigIfReady(gatt)
            }
            advanceNotifyQueue(gatt)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (gatt != activeGatt) return
            Log.i(TAG, "onCharacteristicWrite char=${characteristic.uuid} status=$status")
        }

        @SuppressLint("MissingPermission")
        private fun sendDrTrustConfigIfReady(gatt: BluetoothGatt) {
            if (configSent || !hasConnectPermission()) return
            val targetChar = writeChar ?: return
            configSent = true
            val p = pendingConfigParams
            val payload = SmartScaleUuids.buildDrTrustSsw526ConfigFrame(
                epochSeconds = System.currentTimeMillis() / 1000L,
                heightCm = p.heightCm,
                ageYears = p.ageYears,
                isMale = p.isMale,
                initialWeightKg = p.initialWeightKg,
                targetWeightKg = p.targetWeightKg
            )
            Log.i(
                TAG,
                "TX_CONFIG char=${targetChar.uuid} h=${p.heightCm} a=${p.ageYears} male=${p.isMale} w=${p.initialWeightKg} hex=${BluetoothSigLabels.formatBytesHex(payload)}"
            )
            runCatching {
                val writeType = if ((targetChar.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) {
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                } else {
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeCharacteristic(targetChar, payload, writeType)
                } else {
                    targetChar.writeType = writeType
                    @Suppress("DEPRECATION")
                    targetChar.value = payload
                    @Suppress("DEPRECATION")
                    gatt.writeCharacteristic(targetChar)
                }
            }.onFailure { err ->
                Log.w(TAG, "TX_CONFIG failed", err)
            }
        }

        @Deprecated("Deprecated in API 33, kept for minSdk 26 compatibility")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            handleNotify(characteristic.uuid.toString(), characteristic.value ?: ByteArray(0))
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleNotify(characteristic.uuid.toString(), value)
        }
    }

    private fun handleNotify(uuid: String, value: ByteArray) {
        val lower = uuid.lowercase()
        val hex = BluetoothSigLabels.formatBytesHex(value)
        val nowMs = System.currentTimeMillis()
        Log.i(TAG, "RX char=$lower len=${value.size} hex=$hex")

        // Handle non-weight SSW526 frames (especially 0xD6 impedance!).
        if (lower == SmartScaleUuids.DR_TRUST_NOTIFY_CHAR && value.size == 20) {
            val type = value[18].toInt() and 0xFF
            if (type != SmartScaleUuids.DR_TRUST_TYPE_WEIGHT) {
                val alg = value[17].toInt() and 0xFF
                val rawAdc = ((value[4].toInt() and 0xFF) shl 8) or (value[5].toInt() and 0xFF)
                Log.i(TAG, "SSW526_NON_WEIGHT type=0x%02x alg=0x%02x rawAdc=%d hex=%s".format(type, alg, rawAdc, hex))
                if (type == SmartScaleUuids.DR_TRUST_TYPE_IMPEDANCE) {
                    val curKg = lastLiveKg ?: _state.value.latestReading?.weightKg ?: pendingConfigParams.initialWeightKg
                    val ohm = SmartScaleUuids.parseDrTrustSsw526ImpedanceFrame(value, curKg)
                    if (ohm != null) {
                        lastImpedanceOhm = ohm
                        Log.i(TAG, "IMPEDANCE_LOCKED ohm=$ohm alg=0x%02x weightKg=%.2f".format(alg, curKg))
                        _state.update { cur ->
                            val base = cur.latestReading ?: return@update cur
                            val updated = base.copy(
                                impedanceOhm = ohm,
                                isStabilized = true,
                                timestampEpochMs = nowMs,
                                rawHex = hex
                            )
                            cur.copy(
                                latestReading = updated,
                                lastRawHex = hex,
                                capturedPacketCount = cur.capturedPacketCount + 1,
                                statusMessage = "%.2f kg · Scan complete".format(updated.weightKg)
                            )
                        }
                        return
                    }
                }
            }
        }

        val parsed = when (lower) {
            SmartScaleUuids.SIG_WEIGHT_MEASUREMENT_CHAR ->
                SmartScaleUuids.parseSigWeightMeasurement(value, nowMs)
            SmartScaleUuids.DR_TRUST_NOTIFY_CHAR ->
                SmartScaleUuids.parseDrTrustSsw526Frame(value, nowMs)
            else -> null
        }

        val stabilizedReading = if (parsed != null) {
            if (parsed.isStabilized) {
                lockedWeightSaved = true
                parsed.copy(impedanceOhm = lastImpedanceOhm)
            } else {
                val prev = lastLiveKg
                if (prev != null && kotlin.math.abs(prev - parsed.weightKg) < 0.001) {
                    stableRepeatCount++
                } else {
                    lastLiveKg = parsed.weightKg
                    stableRepeatCount = 1
                }
                val isLocked = stableRepeatCount >= STABLE_REPEAT_THRESHOLD
                if (isLocked && !lockedWeightSaved) {
                    lockedWeightSaved = true
                    Log.i(TAG, "WEIGHT_LOCKED kg=%.2f raw=%s".format(parsed.weightKg, hex))
                }
                parsed.copy(isStabilized = isLocked, impedanceOhm = lastImpedanceOhm)
            }
        } else null

        _state.update { cur ->
            val count = cur.capturedPacketCount + 1
            cur.copy(
                latestReading = stabilizedReading ?: cur.latestReading,
                lastRawHex = hex,
                capturedPacketCount = count,
                statusMessage = when {
                    stabilizedReading != null && stabilizedReading.impedanceOhm != null ->
                        "%.2f kg · Scan complete".format(stabilizedReading.weightKg)
                    stabilizedReading != null && stabilizedReading.isStabilized ->
                        "%.2f kg · Measuring body fat…".format(stabilizedReading.weightKg)
                    stabilizedReading != null ->
                        "%.2f kg · Stabilizing…".format(stabilizedReading.weightKg)
                    else ->
                        "Listening ($count ${if (count == 1) "packet" else "packets"})…"
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun advanceNotifyQueue(gatt: BluetoothGatt) {
        if (gatt != activeGatt || opInFlight || !hasConnectPermission()) return
        while (notifyQueue.isNotEmpty()) {
            val ch = notifyQueue.removeFirst()
            val localOk = runCatching { gatt.setCharacteristicNotification(ch, true) }.getOrDefault(false)
            val cccd = ch.getDescriptor(UUID.fromString(SmartScaleUuids.CCCD_UUID))
            if (!localOk || cccd == null) {
                Log.w(TAG, "Skip notify char=${ch.uuid} localOk=$localOk cccd=${cccd != null}")
                continue
            }
            val value = if ((ch.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) {
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            } else {
                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            }
            opInFlight = true
            val ok = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(cccd, value) == android.bluetooth.BluetoothStatusCodes.SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = value
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(cccd)
                }
            }.getOrDefault(false)
            if (ok) return
            opInFlight = false
            Log.w(TAG, "writeDescriptor rejected char=${ch.uuid}")
        }
    }

    fun configureAutoListen(
        enabled: Boolean,
        knownAddress: String?,
        provider: () -> ScaleProfile
    ) {
        autoListenEnabled = enabled
        if (!knownAddress.isNullOrBlank()) knownScaleAddress = knownAddress
        profileProvider = provider
        if (!enabled) {
            mainHandler.removeCallbacks(rearmPassiveRunnable)
            if (passiveScanActive) stopScanInternal()
            if (passiveGattArmed && !manualSessionActive) {
                closeGatt()
                _state.update { it.copy(status = ScaleStatus.IDLE, statusMessage = null) }
            }
            return
        }
        armPassiveIfReady()
    }

    private fun schedulePassiveRearm() {
        mainHandler.removeCallbacks(rearmPassiveRunnable)
        if (autoListenEnabled) {
            mainHandler.postDelayed(rearmPassiveRunnable, PASSIVE_REARM_DELAY_MS)
        }
    }

    @SuppressLint("MissingPermission")
    private fun armPassiveIfReady() {
        if (!autoListenEnabled || manualSessionActive || activeGatt != null) return
        val btAdapter = adapter ?: return
        if (!btAdapter.isEnabled || !hasScanPermission() || !hasConnectPermission()) return

        val savedAddr = knownScaleAddress
        if (!savedAddr.isNullOrBlank()) {
            // Hardware-whitelisted low-power reconnect for the user's known scale (works even screen-off, zero scan throttle).
            stopScanInternal()
            runCatching { btAdapter.getRemoteDevice(savedAddr) }.getOrNull()?.let { device ->
                Log.i(TAG, "PASSIVE_AUTOCONNECT armed for $savedAddr")
                connectInternal(device, null, autoConnect = true)
            }
            return
        }

        // First-time discovery: quiet low-power filtered scan while app is alive.
        if (passiveScanActive) return
        val scanner = btAdapter.bluetoothLeScanner ?: return
        val filters = listOf(
            ScanFilter.Builder().setServiceUuid(ParcelUuid.fromString(SmartScaleUuids.DR_TRUST_VENDOR_SERVICE)).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid.fromString(SmartScaleUuids.SIG_WEIGHT_SCALE_SERVICE)).build(),
            ScanFilter.Builder().setServiceUuid(ParcelUuid.fromString(SmartScaleUuids.SIG_BODY_COMPOSITION_SERVICE)).build()
        )
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_POWER).build()
        runCatching {
            passiveScanActive = true
            scanner.startScan(filters, settings, scanCallback)
            Log.i(TAG, "PASSIVE_SCAN armed (LOW_POWER)")
        }.onFailure { err ->
            passiveScanActive = false
            Log.w(TAG, "PASSIVE_SCAN failed", err)
        }
    }

    @SuppressLint("MissingPermission")
    fun startWeighIn(
        heightCm: Int = 170,
        ageYears: Int = 28,
        isMale: Boolean = true,
        initialWeightKg: Double = 70.0,
        targetWeightKg: Double = initialWeightKg
    ) {
        mainHandler.removeCallbacks(rearmPassiveRunnable)
        manualSessionActive = true
        pendingConfigParams = ConfigParams(
            heightCm = heightCm,
            ageYears = ageYears,
            isMale = isMale,
            initialWeightKg = initialWeightKg,
            targetWeightKg = targetWeightKg
        )
        val btAdapter = adapter
        if (btAdapter == null || !btAdapter.isEnabled) {
            manualSessionActive = false
            _state.update { it.copy(status = ScaleStatus.ERROR, statusMessage = "Turn Bluetooth on first.") }
            return
        }
        if (!hasScanPermission() || !hasConnectPermission()) {
            manualSessionActive = false
            _state.update { it.copy(status = ScaleStatus.ERROR, statusMessage = "Allow Bluetooth permissions first.") }
            return
        }
        stopScanInternal()
        closeGatt()

        // First scan actively so we capture live advertisements (some scales stream weight in ADV).
        val scanner = btAdapter.bluetoothLeScanner
        if (scanner == null) {
            _state.update { it.copy(status = ScaleStatus.ERROR, statusMessage = "BLE scanner unavailable.") }
            return
        }
        _state.value = SmartScaleState(
            status = ScaleStatus.SCANNING,
            statusMessage = "Step on the scale to wake it…"
        )
        lastLiveKg = null
        stableRepeatCount = 0
        lockedWeightSaved = false
        lastImpedanceOhm = null
        configSent = false
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        runCatching {
            scanner.startScan(null, settings, scanCallback)
            mainHandler.removeCallbacks(scanTimeoutRunnable)
            mainHandler.postDelayed(scanTimeoutRunnable, SCAN_DURATION_MS)
        }.onFailure { err ->
            _state.update { it.copy(status = ScaleStatus.ERROR, statusMessage = err.message ?: "Scan failed.") }
        }
    }

    fun stopWeighIn() {
        manualSessionActive = false
        stopScanInternal()
        closeGatt()
        _state.update { it.copy(status = ScaleStatus.IDLE, statusMessage = null) }
        schedulePassiveRearm()
    }

    @SuppressLint("MissingPermission")
    private fun connectInternal(device: BluetoothDevice, name: String?, autoConnect: Boolean = false) {
        if (!hasConnectPermission()) return
        closeGatt()
        passiveGattArmed = autoConnect
        if (!autoConnect) {
            _state.update {
                it.copy(
                    status = ScaleStatus.CONNECTING,
                    deviceName = name ?: "Smart scale",
                    deviceAddress = device.address,
                    statusMessage = "Connecting to ${name ?: device.address}…"
                )
            }
        }
        Log.i(TAG, "connectGatt addr=${device.address} name=${name ?: "?"} autoConnect=$autoConnect")
        activeGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            device.connectGatt(context, autoConnect, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } else {
            device.connectGatt(context, autoConnect, gattCallback)
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopScanInternal() {
        mainHandler.removeCallbacks(scanTimeoutRunnable)
        passiveScanActive = false
        if (!hasScanPermission()) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    @SuppressLint("MissingPermission")
    private fun closeGatt() {
        notifyQueue.clear()
        writeChar = null
        configSent = false
        opInFlight = false
        passiveGattArmed = false
        val old = activeGatt
        activeGatt = null
        if (old != null) {
            if (hasConnectPermission()) {
                runCatching { old.disconnect() }
            }
            mainHandler.postDelayed({ runCatching { old.close() } }, 250L)
        }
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
        private const val TAG = "QoreScale"
        private const val SCAN_DURATION_MS = 30_000L
        private const val PASSIVE_REARM_DELAY_MS = 6_000L
        private const val STABLE_REPEAT_THRESHOLD = 4
    }
}
