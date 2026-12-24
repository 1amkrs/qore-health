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
    val protocolStatus: ProtocolVerificationStatus

    fun refreshBluetoothState()
    fun startScan()
    fun stopScan()
    fun connect(device: BleScanResult)
    fun disconnect()
    fun readStandardInfoIfPresent()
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
        "00001822-0000-1000-8000-00805f9b34fb" to "Pulse Oximeter (SIG)"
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
