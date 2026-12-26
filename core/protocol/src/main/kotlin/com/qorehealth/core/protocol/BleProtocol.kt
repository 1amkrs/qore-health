package com.qorehealth.core.protocol

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable
enum class BleConnectionState {
    DISCONNECTED,
    SCANNING,
    CONNECTING,
    DISCOVERING_SERVICES,
    CONNECTED,
    RECONNECTING,
    ERROR
}

@Serializable
enum class ProtocolVerificationStatus {
    /**
     * PFB94 custom GATT UUIDs, pairing/bonding flow, and binary packet formats
     * have NOT yet been verified from a physical device capture.
     */
    NOT_VERIFIED,
    PARTIALLY_VERIFIED,
    VERIFIED
}

@Serializable
data class BleScanResult(
    val address: String,
    val name: String?,
    val rssi: Int,
    val serviceUuids: List<String> = emptyList(),
    val manufacturerDataHex: Map<String, String> = emptyMap(),
    val lastSeenEpochMs: Long,
    val isConnectable: Boolean = true
)

@Serializable
data class GattDescriptorInfo(
    val uuid: String,
    val readValueHex: String? = null,
    val readError: String? = null
)

@Serializable
data class GattCharacteristicInfo(
    val uuid: String,
    val instanceId: Int,
    val properties: List<String>,
    val readValueHex: String? = null,
    val readValueUtf8: String? = null,
    val readError: String? = null,
    val descriptors: List<GattDescriptorInfo> = emptyList()
)

@Serializable
data class GattServiceInfo(
    val uuid: String,
    val instanceId: Int,
    val isPrimary: Boolean,
    val displayLabel: String? = null,
    val characteristics: List<GattCharacteristicInfo> = emptyList()
)

@Serializable
data class RawGattCapture(
    val capturedAtEpochMs: Long,
    val deviceName: String?,
    val deviceAddress: String,
    val bondState: String,
    val mtu: Int?,
    val services: List<GattServiceInfo>,
    val protocolStatus: ProtocolVerificationStatus = ProtocolVerificationStatus.NOT_VERIFIED,
    val notes: String = "Captured directly from device via Qore Health BLE inspector."
)

@Serializable
data class RawBlePacket(
    val timestampEpochMs: Long,
    val characteristicUuid: String,
    val direction: PacketDirection,
    val payloadHex: String
)

@Serializable
enum class PacketDirection {
    NOTIFICATION,
    INDICATION,
    READ_RESPONSE,
    WRITE
}

@Serializable
data class BleError(
    val code: String,
    val message: String,
    val recoverable: Boolean = true
)

sealed interface DecodeResult {
    data class NotSupported(val reason: String) : DecodeResult
    data class RawCaptured(val packet: RawBlePacket, val note: String) : DecodeResult
    data class Error(val reason: String) : DecodeResult
}

/**
 * Platform-independent Bluetooth LE contract so Android (BluetoothGatt) and
 * future iOS (CoreBluetooth) implementations share identical state semantics.
 */
interface BleDeviceTransport {
    val connectionState: StateFlow<BleConnectionState>
    val scanResults: StateFlow<List<BleScanResult>>
    val connectedDevice: StateFlow<BleScanResult?>
    val latestGattCapture: StateFlow<RawGattCapture?>
    val packetLog: StateFlow<List<RawBlePacket>>
    val lastError: StateFlow<BleError?>
    val isBluetoothEnabled: StateFlow<Boolean>
    val liveSensorStatus: StateFlow<LiveSensorStatus>
    val syncedActivitySlots: StateFlow<List<QoreActivitySlot>>
    val sleepSyncStatus: StateFlow<SleepSyncStatus>
    val protocolStatus: ProtocolVerificationStatus

    fun refreshBluetoothState()
    fun startScan()
    fun stopScan()
    fun connect(device: BleScanResult)
    fun disconnect()
    fun readStandardInfoIfPresent()
    fun startLiveCheck(type: RealTimeReadingType)
    fun stopLiveCheck()
    fun clearError()
    fun exportLatestGattJson(): String?
}

/**
 * Decoder abstraction for wearable binary protocols.
 * Implementations MUST only decode verified packet formats and NEVER invent
 * synthetic values.
 */
interface QoreProtocolDecoder {
    val status: ProtocolVerificationStatus
    val description: String
    fun decode(packet: RawBlePacket): DecodeResult
}

/**
 * Default Milestone 1/2 decoder while Pebble Qore PFB94 custom UUIDs and packet
 * formats remain unverified from real hardware captures.
 */
class UnverifiedPebbleQoreDecoder : QoreProtocolDecoder {
    override val status: ProtocolVerificationStatus = ProtocolVerificationStatus.NOT_VERIFIED
    override val description: String =
        "Pebble Qore PFB94 proprietary GATT protocol is not yet verified. Raw packets are logged without fabrication."

    override fun decode(packet: RawBlePacket): DecodeResult {
        if (packet.payloadHex.isBlank()) {
            return DecodeResult.Error("Empty BLE packet payload.")
        }
        return DecodeResult.RawCaptured(
            packet = packet,
            note = "Stored raw payload (${packet.payloadHex.length / 2} bytes). Protocol decoding awaits verified PFB94 packet capture."
        )
    }
}

/**
 * Official Bluetooth SIG 16-bit assigned numbers used ONLY to label services
 * and characteristics that are actually discovered on a device.
 * Presence of an entry here does NOT mean the PFB94 exposes it.
 */
object BluetoothSigLabels {
    private val serviceLabels = mapOf(
        "00001800-0000-1000-8000-00805f9b34fb" to "Generic Access (SIG)",
        "00001801-0000-1000-8000-00805f9b34fb" to "Generic Attribute (SIG)",
        "0000180a-0000-1000-8000-00805f9b34fb" to "Device Information (SIG)",
        "0000180d-0000-1000-8000-00805f9b34fb" to "Heart Rate (SIG)",
        "0000180f-0000-1000-8000-00805f9b34fb" to "Battery Service (SIG)",
        "00001814-0000-1000-8000-00805f9b34fb" to "Running Speed & Cadence (SIG)",
        "00001822-0000-1000-8000-00805f9b34fb" to "Pulse Oximeter (SIG)",
        "6e40fff0-b5a3-f393-e0a9-e50e24dcca9e" to "Command Channel (NUS-variant)",
        "de5bf728-d711-4e47-af26-65e3012a5dc7" to "Bulk Data Channel",
        "0000fee7-0000-1000-8000-00805f9b34fb" to "Companion Legacy Stub (0xFEE7)"
    )

    private val characteristicLabels = mapOf(
        "00002a00-0000-1000-8000-00805f9b34fb" to "Device Name",
        "00002a19-0000-1000-8000-00805f9b34fb" to "Battery Level",
        "00002a24-0000-1000-8000-00805f9b34fb" to "Model Number String",
        "00002a26-0000-1000-8000-00805f9b34fb" to "Firmware Revision String",
        "00002a27-0000-1000-8000-00805f9b34fb" to "Hardware Revision String",
        "00002a28-0000-1000-8000-00805f9b34fb" to "Software Revision String",
        "00002a29-0000-1000-8000-00805f9b34fb" to "Manufacturer Name String",
        "00002a37-0000-1000-8000-00805f9b34fb" to "Heart Rate Measurement"
    )

    fun serviceLabel(uuid: String): String? = serviceLabels[uuid.lowercase()]
    fun characteristicLabel(uuid: String): String? = characteristicLabels[uuid.lowercase()]

    fun formatBytesHex(bytes: ByteArray): String =
        bytes.joinToString(separator = "") { b -> "%02x".format(b) }

    fun decodePrintableUtf8OrNull(bytes: ByteArray): String? {
        if (bytes.isEmpty()) return null
        val text = runCatching { bytes.decodeToString(throwOnInvalidSequence = true) }.getOrNull() ?: return null
        return if (text.all { it.code in 32..126 || it == '\n' || it == '\r' || it == '\t' }) text else null
    }
}

@Serializable
data class QoreBatteryReading(
    val percent: Int,
    val isCharging: Boolean
)

@Serializable
enum class RealTimeReadingType(val code: Int, val label: String) {
    HEART_RATE(0x01, "Heart rate"),
    SPO2(0x03, "SpO₂")
}

@Serializable
data class RealTimeMeasurement(
    val type: RealTimeReadingType,
    val errorCode: Int,
    val value: Int
) {
    val isValidValue: Boolean
        get() = errorCode == 0 && when (type) {
            RealTimeReadingType.HEART_RATE -> value in 30..240
            RealTimeReadingType.SPO2 -> value in 70..100
        }
}

@Serializable
data class LiveSensorStatus(
    val activeType: RealTimeReadingType? = null,
    val lastHrBpm: Int? = null,
    val lastHrEpochMs: Long? = null,
    val lastSpo2Percent: Int? = null,
    val lastSpo2EpochMs: Long? = null,
    val lastErrorCode: Int? = null,
    val statusMessage: String? = null
)

@Serializable
data class QoreActivitySlot(
    val year: Int,
    val month: Int,
    val day: Int,
    val slotIndex: Int, // 0..95 (15-min intervals from local midnight)
    val packetIndex: Int,
    val totalPackets: Int,
    val caloriesCal: Int, // small calories (divide by 1000.0 for kcal)
    val steps: Int,
    val distanceMeters: Int
) {
    val hour: Int get() = (slotIndex / 4).coerceIn(0, 23)
    val dedupKey: String get() = "%04d-%02d-%02d#%02d".format(year, month, day, slotIndex)
}

@Serializable
data class BigDataFrame(
    val magic: Int,
    val dataId: Int,
    val dataLen: Int,
    val crc16: Int,
    val payload: ByteArray,
    val crcValid: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BigDataFrame) return false
        return magic == other.magic &&
            dataId == other.dataId &&
            dataLen == other.dataLen &&
            crc16 == other.crc16 &&
            crcValid == other.crcValid &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = magic
        result = 31 * result + dataId
        result = 31 * result + dataLen
        result = 31 * result + crc16
        result = 31 * result + payload.contentHashCode()
        result = 31 * result + crcValid.hashCode()
        return result
    }
}

@Serializable
data class SleepSyncStatus(
    val lastCheckedEpochMs: Long? = null,
    val nightsReported: Int? = null,
    val rawPayloadHex: String? = null,
    val statusMessage: String? = null
)

/**
 * Reassembles fragmented Oudmon/QRing Big Data frames (`0xBC <dataId> <lenLE16> <crc16LE16> <payload>`)
 * streamed across BLE notifications (e.g., MTU 23 = 20-byte chunks).
 */
class BigDataFrameAssembler {
    private val buffer = ArrayList<Byte>()

    fun reset() {
        buffer.clear()
    }

    fun append(chunk: ByteArray): List<BigDataFrame> {
        val completed = mutableListOf<BigDataFrame>()
        for (b in chunk) {
            if (buffer.isEmpty() && (b.toInt() and 0xFF) != QoreCommandFrames.BIG_DATA_MAGIC) {
                continue
            }
            buffer.add(b)
            if (buffer.size >= 6) {
                val len = (buffer[2].toInt() and 0xFF) or ((buffer[3].toInt() and 0xFF) shl 8)
                val totalNeeded = 6 + len
                if (len > MAX_FRAME_PAYLOAD_BYTES) {
                    buffer.clear()
                    continue
                }
                if (buffer.size >= totalNeeded) {
                    val raw = ByteArray(totalNeeded) { i -> buffer[i] }
                    repeat(totalNeeded) { buffer.removeAt(0) }
                    QoreCommandFrames.parseBigDataFrame(raw)?.let { completed.add(it) }
                }
            }
        }
        return completed
    }

    companion object {
        private const val MAX_FRAME_PAYLOAD_BYTES = 16_384
    }
}

/**
 * Shared read-only frame builder and verified parsers for the Oudmon/QRing-family
 * 16-byte command channel (`6e40fff0-b5a3-f393-e0a9-e50e24dcca9e`), confirmed on
 * real Pebble Qore PFB94 hardware (`PBL Qore_4A07`, `HS05PQA_2.00.00_260311`).
 *
 * Checksum rule verified live on hardware: `sum(bytes[0..14]) and 0xFF`
 * (proven by `43 ff 00..00 -> 42`, where `(0x43 + 0xFF) & 0xFF = 0x42`, not `0x43`).
 */
object QoreCommandFrames {
    const val COMMAND_SERVICE_UUID = "6e40fff0-b5a3-f393-e0a9-e50e24dcca9e"
    const val COMMAND_WRITE_CHAR_UUID = "6e400002-b5a3-f393-e0a9-e50e24dcca9e"
    const val COMMAND_NOTIFY_CHAR_UUID = "6e400003-b5a3-f393-e0a9-e50e24dcca9e"
    const val BIG_DATA_SERVICE_UUID = "de5bf728-d711-4e47-af26-65e3012a5dc7"
    const val BIG_DATA_WRITE_CHAR_UUID = "de5bf72a-d711-4e47-af26-65e3012a5dc7"
    const val BIG_DATA_NOTIFY_CHAR_UUID = "de5bf729-d711-4e47-af26-65e3012a5dc7"
    const val CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

    const val CMD_BATTERY_OR_STATE: Int = 0x03
    const val CMD_ACTIVITY_DAY: Int = 0x43
    const val CMD_START_REAL_TIME: Int = 0x69
    const val CMD_STOP_REAL_TIME: Int = 0x6A
    const val CMD_DEVICE_EVENT: Int = 0x73

    // Oudmon/QRing Big Data framing over `de5bf72a` (write) / `de5bf729` (notify)
    const val BIG_DATA_MAGIC: Int = 0xBC
    const val BIG_DATA_ID_SLEEP: Int = 0x27
    const val BIG_DATA_ID_SPO2: Int = 0x2A

    fun buildBigDataRequest(dataId: Int): ByteArray = byteArrayOf(
        BIG_DATA_MAGIC.toByte(),
        (dataId and 0xFF).toByte(),
        0x00,
        0x00,
        0xFF.toByte(),
        0xFF.toByte()
    )

    fun buildStartRealTime(type: RealTimeReadingType): ByteArray =
        buildFrame16(CMD_START_REAL_TIME, byteArrayOf(type.code.toByte(), 0x01))

    fun buildStopRealTime(type: RealTimeReadingType): ByteArray =
        buildFrame16(CMD_STOP_REAL_TIME, byteArrayOf(type.code.toByte(), 0x00))

    fun parseRealTimeResponse(frame: ByteArray): RealTimeMeasurement? {
        if (!verifyFrame16(frame)) return null
        if ((frame[0].toInt() and 0xFF) != CMD_START_REAL_TIME) return null
        val type = when (frame[1].toInt() and 0xFF) {
            RealTimeReadingType.HEART_RATE.code -> RealTimeReadingType.HEART_RATE
            RealTimeReadingType.SPO2.code -> RealTimeReadingType.SPO2
            else -> return null
        }
        return RealTimeMeasurement(
            type = type,
            errorCode = frame[2].toInt() and 0xFF,
            value = frame[3].toInt() and 0xFF
        )
    }

    fun buildFrame16(commandId: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val frame = ByteArray(16)
        frame[0] = (commandId and 0xFF).toByte()
        val copyLen = payload.size.coerceAtMost(14)
        for (i in 0 until copyLen) {
            frame[1 + i] = payload[i]
        }
        frame[15] = computeChecksum(frame)
        return frame
    }

    fun computeChecksum(frame16: ByteArray): Byte {
        var sum = 0
        val end = frame16.size.coerceAtMost(15)
        for (i in 0 until end) {
            sum += frame16[i].toInt() and 0xFF
        }
        return (sum and 0xFF).toByte()
    }

    fun verifyFrame16(frame: ByteArray): Boolean =
        frame.size == 16 && computeChecksum(frame) == frame[15]

    fun hexToBytesOrNull(hex: String): ByteArray? {
        val clean = hex.trim().replace(" ", "")
        if (clean.isEmpty() || clean.length % 2 != 0) return null
        return runCatching {
            ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }

    /** Verified against live `PBL Qore_4A07` response `03 64 00..00 67` (100%, not charging). */
    fun parseBatteryResponse(frame: ByteArray): QoreBatteryReading? {
        if (!verifyFrame16(frame)) return null
        if ((frame[0].toInt() and 0xFF) != CMD_BATTERY_OR_STATE) return null
        val pct = frame[1].toInt() and 0xFF
        if (pct !in 0..100) return null
        val charging = (frame[2].toInt() and 0xFF) != 0
        return QoreBatteryReading(percent = pct, isCharging = charging)
    }

    /** Verified against live `PBL Qore_4A07` response `43 ff 00..00 42`. */
    fun isActivityNoDataResponse(frame: ByteArray): Boolean =
        verifyFrame16(frame) &&
            (frame[0].toInt() and 0xFF) == CMD_ACTIVITY_DAY &&
            (frame[1].toInt() and 0xFF) == 0xFF

    /** Verified against live `PBL Qore_4A07` headers `43 f0 01 ... 34` and `43 f0 04 ... 37`. */
    fun parseActivityHeaderCount(frame: ByteArray): Int? {
        if (!verifyFrame16(frame)) return null
        if ((frame[0].toInt() and 0xFF) != CMD_ACTIVITY_DAY) return null
        if ((frame[1].toInt() and 0xFF) != 0xF0) return null
        return frame[2].toInt() and 0xFF
    }

    /**
     * Verified against live `PBL Qore_4A07` 15-minute slot frames (`2026-12-25` and `2026-12-26`).
     * Byte layout:
     *   [0]=0x43, [1]=yy(BCD), [2]=mm(BCD), [3]=dd(BCD), [4]=slot15m(0..95),
     *   [5]=pktIdx, [6]=totalPkts, [7..8]=caloriesCal(LE), [9..10]=steps(LE), [11..12]=distMeters(LE),
     *   [15]=sum(bytes[0..14]) and 0xFF.
     */
    fun parseActivitySlot(frame: ByteArray): QoreActivitySlot? {
        if (!verifyFrame16(frame)) return null
        if ((frame[0].toInt() and 0xFF) != CMD_ACTIVITY_DAY) return null
        val b1 = frame[1].toInt() and 0xFF
        if (b1 == 0xF0 || b1 == 0xFF) return null
        val yy = bcdToInt(b1) ?: return null
        val mm = bcdToInt(frame[2].toInt() and 0xFF) ?: return null
        val dd = bcdToInt(frame[3].toInt() and 0xFF) ?: return null
        if (mm !in 1..12 || dd !in 1..31) return null
        val slot = frame[4].toInt() and 0xFF
        if (slot !in 0..95) return null
        return QoreActivitySlot(
            year = 2000 + yy,
            month = mm,
            day = dd,
            slotIndex = slot,
            packetIndex = frame[5].toInt() and 0xFF,
            totalPackets = frame[6].toInt() and 0xFF,
            caloriesCal = uint16Le(frame, 7),
            steps = uint16Le(frame, 9),
            distanceMeters = uint16Le(frame, 11)
        )
    }

    /** Verified against live `PBL Qore_4A07` Big Data sleep reply `bc270100bf4000` (`CRC16([0x00]) = 0x40BF`). */
    fun crc16Modbus(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var crc = 0xFFFF
        for (i in offset until (offset + length)) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 1) != 0) (crc ushr 1) xor 0xA001 else (crc ushr 1)
            }
        }
        return crc and 0xFFFF
    }

    fun parseBigDataFrame(bytes: ByteArray): BigDataFrame? {
        if (bytes.size < 6) return null
        val magic = bytes[0].toInt() and 0xFF
        if (magic != BIG_DATA_MAGIC) return null
        val dataId = bytes[1].toInt() and 0xFF
        val dataLen = uint16Le(bytes, 2)
        if (bytes.size != 6 + dataLen) return null
        val crc16 = uint16Le(bytes, 4)
        val payload = bytes.copyOfRange(6, 6 + dataLen)
        val expected = crc16Modbus(payload)
        return BigDataFrame(
            magic = magic,
            dataId = dataId,
            dataLen = dataLen,
            crc16 = crc16,
            payload = payload,
            crcValid = (crc16 == expected)
        )
    }

    private fun uint16Le(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun bcdToInt(b: Int): Int? {
        val hi = (b ushr 4) and 0x0F
        val lo = b and 0x0F
        if (hi > 9 || lo > 9) return null
        return hi * 10 + lo
    }
}
