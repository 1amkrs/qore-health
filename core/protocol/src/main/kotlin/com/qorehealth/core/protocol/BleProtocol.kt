package com.qorehealth.core.protocol

import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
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
    val batteryReading: StateFlow<QoreBatteryReading?>
    val syncedActivitySlots: StateFlow<List<QoreActivitySlot>>
    val syncedVitals: StateFlow<QoreSyncedVitals>
    val sleepSyncStatus: StateFlow<SleepSyncStatus>
    val activeCapabilities: StateFlow<Set<WearableCapability>>
    val activeProtocolName: StateFlow<String?>
    val liveTelemetry: StateFlow<LiveFitnessTelemetry>
    val protocolStatus: ProtocolVerificationStatus

    fun refreshBluetoothState()
    fun startScan()
    fun stopScan()
    fun connect(device: BleScanResult)
    fun disconnect()
    fun readStandardInfoIfPresent()
    fun startLiveCheck(type: RealTimeReadingType)
    fun stopLiveCheck()
    fun clearSyncedCaches()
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
        "00001816-0000-1000-8000-00805f9b34fb" to "Cycling Speed & Cadence (SIG)",
        "00001822-0000-1000-8000-00805f9b34fb" to "Pulse Oximeter (SIG)",
        "00001826-0000-1000-8000-00805f9b34fb" to "Fitness Machine (SIG)",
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
        "00002a37-0000-1000-8000-00805f9b34fb" to "Heart Rate Measurement",
        "00002a53-0000-1000-8000-00805f9b34fb" to "RSC Measurement",
        "00002a5b-0000-1000-8000-00805f9b34fb" to "CSC Measurement",
        "00002a5e-0000-1000-8000-00805f9b34fb" to "PLX Spot-Check Measurement",
        "00002a5f-0000-1000-8000-00805f9b34fb" to "PLX Continuous Measurement"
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
enum class QoreSleepStageKind {
    LIGHT,
    DEEP,
    REM,
    AWAKE
}

@Serializable
data class QoreSleepStageBlock(
    val stage: QoreSleepStageKind,
    val durationMinutes: Int
)

@Serializable
data class QoreSleepNight(
    val daysAgo: Int,
    /** Minutes relative to local midnight of the wake date (negative = before midnight, e.g. -60 = 23:00). */
    val sleepStartMin: Int,
    val sleepEndMin: Int,
    val stages: List<QoreSleepStageBlock>
)

@Serializable
data class SleepSyncStatus(
    val revision: Long = 0L,
    val syncDateIso: String? = null,
    val lastCheckedEpochMs: Long? = null,
    val nightsReported: Int? = null,
    val parsedNights: List<QoreSleepNight> = emptyList(),
    val parsedNaps: List<QoreSleepNight> = emptyList(),
    val rawPayloadHex: String? = null,
    val statusMessage: String? = null
)

@Serializable
data class QoreDeviceEvent(
    val eventCode: Int,
    val value: Int
)

@Serializable
data class QoreTodayTotal(
    val steps: Int,
    val caloriesCal: Int,
    val distanceMeters: Int
)

@Serializable
data class QoreDayVitals(
    val hrSamplesByMinuteSlot: Map<Int, Int> = emptyMap(), // 0..287 (5-min intervals from local midnight)
    val stressByHalfHourSlot: Map<Int, Int> = emptyMap(), // 0..47 (30-min intervals)
    val hrvByHalfHourSlot: Map<Int, Int> = emptyMap(),    // 0..47 (30-min intervals, ms)
    val spo2ValuesPercent: List<Int> = emptyList()        // valid 70..100 readings from single-day BC 2A block
) {
    val isEmpty: Boolean
        get() = hrSamplesByMinuteSlot.isEmpty() &&
            stressByHalfHourSlot.isEmpty() &&
            hrvByHalfHourSlot.isEmpty() &&
            spo2ValuesPercent.isEmpty()
}

@Serializable
data class QoreSyncedVitals(
    val revision: Long = 0L,
    val updatedAtEpochMs: Long? = null,
    val byDateIso: Map<String, QoreDayVitals> = emptyMap()
)

@Serializable
data class QoreHeartRateLogBatch(
    val localEpochSeconds: Long,
    val samplesByFiveMinSlot: Map<Int, Int>
)

@Serializable
data class QoreHalfHourSeriesBatch(
    val dayOffset: Int,
    val valuesByHalfHourSlot: Map<Int, Int>
)

/**
 * Reassembles 5-minute Heart Rate log frames (`0x15`).
 * Layout verified against `com.pebble.ring.app` HCI snoop capture on `PBL Qore_4A07`:
 * - `15 00 <totalPkts> <intervalMin=5> ...`
 * - `15 01 <tsLE32> <9 HR bytes>` (note: firmware quirk on pkt 0x01 may checksum bytes[0..5] only)
 * - `15 02..17 <13 HR bytes>`
 */
class QoreHeartRateLogAssembler {
    private val samples = LinkedHashMap<Int, Int>()
    private var expectedPackets = 0
    private var echoedLocalEpochSec: Long? = null

    fun reset() {
        samples.clear()
        expectedPackets = 0
        echoedLocalEpochSec = null
    }

    fun acceptBatch(frame: ByteArray): QoreHeartRateLogBatch? {
        if (frame.size != 16 || (frame[0].toInt() and 0xFF) != QoreCommandFrames.CMD_HR_LOG) return null
        val pktIdx = frame[1].toInt() and 0xFF
        if (pktIdx == 0xFF) {
            reset()
            return null
        }
        if (pktIdx == 0x00) {
            if (!QoreCommandFrames.verifyFrame16(frame)) return null
            samples.clear()
            echoedLocalEpochSec = null
            expectedPackets = frame[2].toInt() and 0xFF
            return null
        }
        if (pktIdx == 0x01) {
            if (expectedPackets <= 0) return null
            // Verified firmware quirk on PBL Qore_4A07: yesterday's pkt 0x01 checksummed bytes[0..5] only.
            val fullValid = QoreCommandFrames.verifyFrame16(frame)
            val tsOnlyValid = (frame.take(6).sumOf { it.toInt() and 0xFF } and 0xFF) == (frame[15].toInt() and 0xFF)
            if (!fullValid && !tsOnlyValid) return null
            echoedLocalEpochSec = (frame[2].toLong() and 0xFFL) or
                ((frame[3].toLong() and 0xFFL) shl 8) or
                ((frame[4].toLong() and 0xFFL) shl 16) or
                ((frame[5].toLong() and 0xFFL) shl 24)
            for (i in 0 until 9) {
                val bpm = frame[6 + i].toInt() and 0xFF
                if (bpm in 30..240) samples[i] = bpm
            }
            return null
        }
        if (expectedPackets <= 0 || pktIdx >= expectedPackets) return null
        if (!QoreCommandFrames.verifyFrame16(frame)) return null
        val base = 9 + (pktIdx - 2) * 13
        for (i in 0 until 13) {
            val slot = base + i
            if (slot >= 288) break
            val bpm = frame[2 + i].toInt() and 0xFF
            if (bpm in 30..240) samples[slot] = bpm
        }
        if (pktIdx == expectedPackets - 1) {
            val epoch = echoedLocalEpochSec ?: return null
            return QoreHeartRateLogBatch(
                localEpochSeconds = epoch,
                samplesByFiveMinSlot = samples.toMap()
            )
        }
        return null
    }
}

/**
 * Reassembles 30-minute Stress (`0x37`) and HRV (`0x39`) log frames.
 * Verified against `com.pebble.ring.app` HCI snoop capture on `PBL Qore_4A07`:
 * - `<cmd> 00 <totalPkts=5> <intervalMin=30> ...`
 * - `<cmd> 01 <dayOffset> <12 values>` (`0` = today, `1` = yesterday, ...)
 * - `<cmd> 02..04 <13 values>`
 */
class QoreHalfHourSeriesAssembler(private val commandId: Int) {
    private val values = LinkedHashMap<Int, Int>()
    private var expectedPackets = 0
    private var dayOffset: Int? = null

    fun reset() {
        values.clear()
        expectedPackets = 0
        dayOffset = null
    }

    fun acceptBatch(frame: ByteArray): QoreHalfHourSeriesBatch? {
        if (frame.size != 16 || (frame[0].toInt() and 0xFF) != commandId) return null
        if (!QoreCommandFrames.verifyFrame16(frame)) return null
        val pktIdx = frame[1].toInt() and 0xFF
        if (pktIdx == 0xFF) {
            reset()
            return null
        }
        if (pktIdx == 0x00) {
            values.clear()
            dayOffset = null
            expectedPackets = frame[2].toInt() and 0xFF
            return null
        }
        if (pktIdx == 0x01) {
            if (expectedPackets <= 0) return null
            dayOffset = frame[2].toInt() and 0xFF
            for (i in 0 until 12) {
                val v = frame[3 + i].toInt() and 0xFF
                if (v > 0) values[i] = v
            }
            return null
        }
        if (expectedPackets <= 0 || pktIdx >= expectedPackets) return null
        val base = 12 + (pktIdx - 2) * 13
        for (i in 0 until 13) {
            val slot = base + i
            if (slot >= 48) break
            val v = frame[2 + i].toInt() and 0xFF
            if (v > 0) values[slot] = v
        }
        if (pktIdx == expectedPackets - 1) {
            val offset = dayOffset ?: return null
            return QoreHalfHourSeriesBatch(
                dayOffset = offset,
                valuesByHalfHourSlot = values.toMap()
            )
        }
        return null
    }
}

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
    const val CMD_HR_LOG: Int = 0x15
    const val CMD_STRESS_LOG: Int = 0x37
    const val CMD_HRV_LOG: Int = 0x39
    const val CMD_ACTIVITY_DAY: Int = 0x43
    const val CMD_TODAY_TOTAL: Int = 0x48
    const val CMD_START_REAL_TIME: Int = 0x69
    const val CMD_STOP_REAL_TIME: Int = 0x6A
    const val CMD_DEVICE_EVENT: Int = 0x73

    // Oudmon/QRing Big Data framing over `de5bf72a` (write) / `de5bf729` (notify)
    const val BIG_DATA_MAGIC: Int = 0xBC
    const val BIG_DATA_ID_SLEEP: Int = 0x27
    const val BIG_DATA_ID_SPO2: Int = 0x2A
    const val BIG_DATA_ID_NAP: Int = 0x3E

    /** Verified unsolicited band event prefix `0x73` (e.g. `0x01`, `0x2C` seen in live snoop). */
    fun parseDeviceEvent(frame: ByteArray): QoreDeviceEvent? {
        if (!verifyFrame16(frame)) return null
        if ((frame[0].toInt() and 0xFF) != CMD_DEVICE_EVENT) return null
        return QoreDeviceEvent(
            eventCode = frame[1].toInt() and 0xFF,
            value = frame[2].toInt() and 0xFF
        )
    }

    fun buildBigDataRequest(dataId: Int): ByteArray = byteArrayOf(
        BIG_DATA_MAGIC.toByte(),
        (dataId and 0xFF).toByte(),
        0x00,
        0x00,
        0xFF.toByte(),
        0xFF.toByte()
    )

    fun buildBigDataRequestWithPayload(dataId: Int, payload: ByteArray): ByteArray {
        val len = payload.size
        val crc = crc16Modbus(payload)
        val out = ByteArray(6 + len)
        out[0] = BIG_DATA_MAGIC.toByte()
        out[1] = (dataId and 0xFF).toByte()
        out[2] = (len and 0xFF).toByte()
        out[3] = ((len ushr 8) and 0xFF).toByte()
        out[4] = (crc and 0xFF).toByte()
        out[5] = ((crc ushr 8) and 0xFF).toByte()
        payload.copyInto(out, destinationOffset = 6)
        return out
    }

    /** Exact request captured from `com.pebble.ring.app`: `bc270200c0700001` (day=0) & `bc2702008180ff01` (all=0xFF). */
    fun buildSleepRequest(dayOffsetOrAll: Int = 0xFF): ByteArray =
        buildBigDataRequestWithPayload(BIG_DATA_ID_SLEEP, byteArrayOf((dayOffsetOrAll and 0xFF).toByte(), 0x01))

    /** Exact request captured from `com.pebble.ring.app`: `bc2a0100ff00ff`. */
    fun buildSpo2HistoryRequest(): ByteArray =
        buildBigDataRequestWithPayload(BIG_DATA_ID_SPO2, byteArrayOf(0xFF.toByte()))

    /**
     * Exact full-day 15-min slot request captured from `com.pebble.ring.app`:
     * `43 <dayOffset> 0f 00 5f 01 00..00 <cs>`.
     * Note: `flag=1` encodes calories in `0.01 kcal` (10 cal) units instead of `0.001 kcal` (1 cal) units.
     */
    fun buildActivityDayRequest(dayOffset: Int): ByteArray =
        buildFrame16(CMD_ACTIVITY_DAY, byteArrayOf((dayOffset and 0xFF).toByte(), 0x0F, 0x00, 0x5F, 0x01))

    /** Exact request captured from `com.pebble.ring.app`: `15 <localEpochSecLE32> 00..00 <cs>`. */
    fun buildHeartRateLogRequest(localEpochSeconds: Long): ByteArray =
        buildFrame16(
            CMD_HR_LOG,
            byteArrayOf(
                (localEpochSeconds and 0xFF).toByte(),
                ((localEpochSeconds ushr 8) and 0xFF).toByte(),
                ((localEpochSeconds ushr 16) and 0xFF).toByte(),
                ((localEpochSeconds ushr 24) and 0xFF).toByte()
            )
        )

    fun buildStressLogRequest(dayOffset: Int = 0): ByteArray =
        buildFrame16(CMD_STRESS_LOG, byteArrayOf((dayOffset and 0xFF).toByte()))

    fun buildHrvLogRequest(dayOffset: Int = 0): ByteArray =
        buildFrame16(CMD_HRV_LOG, byteArrayOf((dayOffset and 0xFF).toByte()))

    /** Verified against live `4800072400000000dd6800047f002e69` (1828 steps, 56,680 cal, 1151m). */
    fun parseTodayTotal(frame: ByteArray): QoreTodayTotal? {
        if (!verifyFrame16(frame)) return null
        if ((frame[0].toInt() and 0xFF) != CMD_TODAY_TOTAL) return null
        val steps = uint16Be(frame, 2)
        val cal = uint24Be(frame, 7)
        val dist = uint24Be(frame, 10)
        return QoreTodayTotal(steps = steps, caloriesCal = cal, distanceMeters = dist)
    }

    /**
     * Converts a `0x15` echoed `localEpochSeconds` value (already shifted by local UTC offset)
     * back to its calendar `yyyy-MM-dd` string.
     */
    fun localEpochDateIso(localEpochSeconds: Long): String =
        Instant.fromEpochSeconds(localEpochSeconds).toLocalDateTime(TimeZone.UTC).date.toString()

    /** Subtracts [daysAgo] from a `yyyy-MM-dd` date string, returning `null` if invalid. */
    fun offsetDateIso(baseDateIso: String, daysAgo: Int): String? = runCatching {
        LocalDate.parse(baseDateIso).minus(DatePeriod(days = daysAgo)).toString()
    }.getOrNull()

    /**
     * Parses an Oudmon/QRing `0xBC 0x27` Big Data sleep payload.
     * Layout verified across openring & Colmi BLE protocol docs (matches empty `0x00` reply `bc270100bf4000`):
     * - `[0]`: `sleepDays`
     * - Repeating per night:
     *   - `[p]`: `daysAgo` (0 = last night / today, 1 = previous night, ...)
     *   - `[p+1]`: `curDayBytes` (bytes following `[daysAgo, curDayBytes]`, i.e. `4 + stagePairs * 2`)
     *   - `[p+2..p+3]`: `sleepStartMin` (signed int16 LE minutes from midnight; negative = before midnight)
     *   - `[p+4..p+5]`: `sleepEndMin` (signed int16 LE minutes from midnight)
     *   - `[p+6..p+2+curDayBytes)`: `(stageCode, durationMinutes)` pairs where `2=LIGHT, 3=DEEP, 4=REM, 5=AWAKE`.
     *
     * Drops empty/padding nights (`stages.isEmpty()`, implausible `daysAgo`, or total minutes outside `1..1440`)
     * so phantom sleep records can never be persisted.
     */
    fun parseSleepBigDataPayload(payload: ByteArray): List<QoreSleepNight> {
        if (payload.isEmpty()) return emptyList()
        val sleepDays = payload[0].toInt() and 0xFF
        if (sleepDays == 0) return emptyList()

        val nights = mutableListOf<QoreSleepNight>()
        var p = 1
        var seen = 0
        while (seen < sleepDays && p + 6 <= payload.size) {
            val daysAgo = payload[p].toInt() and 0xFF
            val curDayBytes = payload[p + 1].toInt() and 0xFF
            val recordEnd = minOf(payload.size, p + 2 + curDayBytes)
            val sleepStartMin = int16Le(payload, p + 2)
            val sleepEndMin = int16Le(payload, p + 4)
            val stages = mutableListOf<QoreSleepStageBlock>()
            var q = p + 6
            while (q + 1 < recordEnd && q + 1 < payload.size) {
                val kind = when (payload[q].toInt() and 0xFF) {
                    2 -> QoreSleepStageKind.LIGHT
                    3 -> QoreSleepStageKind.DEEP
                    4 -> QoreSleepStageKind.REM
                    5 -> QoreSleepStageKind.AWAKE
                    else -> null
                }
                val dur = payload[q + 1].toInt() and 0xFF
                if (kind != null && dur > 0) {
                    stages.add(QoreSleepStageBlock(stage = kind, durationMinutes = dur))
                }
                q += 2
            }
            val totalStageMin = stages.sumOf { it.durationMinutes }
            if (stages.isNotEmpty() && daysAgo in 0..30 && totalStageMin in 1..1440) {
                nights.add(
                    QoreSleepNight(
                        daysAgo = daysAgo,
                        sleepStartMin = sleepStartMin,
                        sleepEndMin = sleepEndMin,
                        stages = stages
                    )
                )
            }
            p = if (recordEnd > p + 2) recordEnd else p + 6
            seen++
        }
        return nights
    }

    /**
     * Parses concatenated 49-byte Oudmon/QRing `0xBC 0x2A` SpO2 history records
     * (verified live on `PBL Qore_4A07` `len=147 = 3 * 49` bytes, NO leading dayCount byte):
     * - `[p]`: `daysAgo` (`0` = today, `1` = yesterday, `2` = 2 days ago, ...)
     * - `[p + 1 .. p + 48]`: 24 hourly `(max, min)` byte pairs (hour `0..23`).
     *
     * Returns a map of `daysAgo -> valid SpO2% readings (70..100)` so days never mix.
     */
    fun parseSpo2ByDaysAgo(payload: ByteArray): Map<Int, List<Int>> {
        if (payload.size < SPO2_DAY_RECORD_BYTES) return emptyMap()
        val result = LinkedHashMap<Int, List<Int>>()
        var p = 0
        while (p + SPO2_DAY_RECORD_BYTES <= payload.size) {
            val daysAgo = payload[p].toInt() and 0xFF
            if (daysAgo in 0..30) {
                val values = mutableListOf<Int>()
                for (hour in 0 until 24) {
                    val hi = payload[p + 1 + hour * 2].toInt() and 0xFF
                    val lo = payload[p + 2 + hour * 2].toInt() and 0xFF
                    val reading = when {
                        hi in 70..100 && lo in 70..100 -> ((hi + lo) / 2.0).let { kotlin.math.round(it).toInt() }
                        hi in 70..100 -> hi
                        lo in 70..100 -> lo
                        else -> null
                    }
                    if (reading != null) values.add(reading)
                }
                if (values.isNotEmpty()) {
                    result[daysAgo] = values
                }
            }
            p += SPO2_DAY_RECORD_BYTES
        }
        return result
    }

    private const val SPO2_DAY_RECORD_BYTES = 49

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
     *   [5]=pktIdx, [6]=totalPkts, [7..8]=calories(LE), [9..10]=steps(LE), [11..12]=distMeters(LE),
     *   [15]=sum(bytes[0..14]) and 0xFF.
     *
     * @param calorieScaleMultiplier `1` for `flag=0` (`0.001 kcal` units), `10` for `flag=1` (`0.01 kcal` units).
     */
    fun parseActivitySlot(frame: ByteArray, calorieScaleMultiplier: Int = 1): QoreActivitySlot? {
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
            caloriesCal = uint16Le(frame, 7) * calorieScaleMultiplier,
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

    private fun int16Le(bytes: ByteArray, offset: Int): Int {
        val v = uint16Le(bytes, offset)
        return if (v >= 0x8000) v - 0x10000 else v
    }

    private fun uint16Le(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun uint16Be(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

    private fun uint24Be(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            (bytes[offset + 2].toInt() and 0xFF)

    private fun bcdToInt(b: Int): Int? {
        val hi = (b ushr 4) and 0x0F
        val lo = b and 0x0F
        if (hi > 9 || lo > 9) return null
        return hi * 10 + lo
    }
}
