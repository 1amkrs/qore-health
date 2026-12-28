package com.qorehealth.core.protocol

import kotlinx.serialization.Serializable

@Serializable
enum class ScaleStatus {
    IDLE,
    SCANNING,
    CONNECTING,
    CONNECTED,
    DISCONNECTED,
    ERROR
}

@Serializable
data class SmartScaleReading(
    val weightKg: Double,
    val impedanceOhm: Int? = null,
    val isStabilized: Boolean = false,
    val timestampEpochMs: Long,
    val sourceProtocol: String,
    val rawHex: String? = null
)

@Serializable
data class SmartScaleState(
    val status: ScaleStatus = ScaleStatus.IDLE,
    val deviceName: String? = null,
    val deviceAddress: String? = null,
    val statusMessage: String? = null,
    val latestReading: SmartScaleReading? = null,
    val lastRawHex: String? = null,
    val capturedPacketCount: Int = 0
)

/**
 * Known Bluetooth SIG and Dr Trust SSW526-family service/characteristic UUIDs.
 *
 * Honesty note:
 * - Standard Bluetooth SIG Weight Scale (`0x181D` / `0x2A9D`) decoding follows the
 *   official GATT specification.
 * - Proprietary `0xFFB0` / `0xFFB2` decoding for `SSW526` is intentionally NOT
 *   guessed prior to live hardware capture from the user's physical scale.
 */
object SmartScaleUuids {
    const val SIG_WEIGHT_SCALE_SERVICE = "0000181d-0000-1000-8000-00805f9b34fb"
    const val SIG_WEIGHT_MEASUREMENT_CHAR = "00002a9d-0000-1000-8000-00805f9b34fb"
    const val SIG_BODY_COMPOSITION_SERVICE = "0000181b-0000-1000-8000-00805f9b34fb"
    const val SIG_BODY_COMPOSITION_CHAR = "00002a9c-0000-1000-8000-00805f9b34fb"

    const val DR_TRUST_VENDOR_SERVICE = "0000ffb0-0000-1000-8000-00805f9b34fb"
    const val DR_TRUST_WRITE_CHAR = "0000ffb1-0000-1000-8000-00805f9b34fb"
    const val DR_TRUST_NOTIFY_CHAR = "0000ffb2-0000-1000-8000-00805f9b34fb"

    const val CCCD_UUID = "00002902-0000-1000-8000-00805f9b34fb"

    fun looksLikeSmartScale(name: String?, serviceUuids: List<String>): Boolean {
        val lowerName = name?.lowercase().orEmpty()
        if (lowerName.startsWith("ssw526") ||
            lowerName.startsWith("ssw532") ||
            "dr trust" in lowerName ||
            "drtrust" in lowerName ||
            "scale" in lowerName ||
            "icomon" in lowerName
        ) {
            return true
        }
        return serviceUuids.any { uuid ->
            val l = uuid.lowercase()
            l == SIG_WEIGHT_SCALE_SERVICE ||
                l == SIG_BODY_COMPOSITION_SERVICE ||
                l == DR_TRUST_VENDOR_SERVICE ||
                l.startsWith("0000ffb0") ||
                l.startsWith("0000181d") ||
                l.startsWith("0000181b")
        }
    }

    /** Official Bluetooth SIG Weight Measurement (`0x2A9D`) parser. */
    fun parseSigWeightMeasurement(value: ByteArray, timestampEpochMs: Long): SmartScaleReading? {
        if (value.size < 3) return null
        val flags = value[0].toInt() and 0xFF
        val isImperial = (flags and 0x01) != 0
        val rawWeight = (value[1].toInt() and 0xFF) or ((value[2].toInt() and 0xFF) shl 8)
        if (rawWeight <= 0) return null
        val kg = if (isImperial) rawWeight * 0.01 * 0.45359237 else rawWeight * 0.005
        if (kg !in 2.0..300.0) return null
        return SmartScaleReading(
            weightKg = kg,
            isStabilized = true,
            timestampEpochMs = timestampEpochMs,
            sourceProtocol = "Bluetooth Weight Scale (0x2A9D)",
            rawHex = BluetoothSigLabels.formatBytesHex(value)
        )
    }
}
