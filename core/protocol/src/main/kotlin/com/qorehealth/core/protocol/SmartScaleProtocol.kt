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
 * Verified live on physical Dr Trust `SSW526` (`98:F6:7A:00:64:10`):
 * - Service `0xFFB0`, Notify `0xFFB2`, Write `0xFFB1`.
 * - 20-byte frame header `0xAC 0x27`, packet type at `byte[18]` (`0xD5` = live weight).
 * - Checksum `byte[19] == sum(bytes[2..18]) and 0x1F` (6/6 unique live captures verified).
 * - Weight `grams18 = ((b[3] << 16) | (b[4] << 8) | b[5]) and 0x3FFFF`, `kg = grams18 / 1000.0`
 *   (rounded to `0.05 kg` display step: live `73,030 g -> 73.05 kg`, matching scale LCD).
 * - `0xD6` impedance decoding is intentionally deferred until a real `0xD6` frame is captured.
 */
object SmartScaleUuids {
    const val SIG_WEIGHT_SCALE_SERVICE = "0000181d-0000-1000-8000-00805f9b34fb"
    const val SIG_WEIGHT_MEASUREMENT_CHAR = "00002a9d-0000-1000-8000-00805f9b34fb"
    const val SIG_BODY_COMPOSITION_SERVICE = "0000181b-0000-1000-8000-00805f9b34fb"
    const val SIG_BODY_COMPOSITION_CHAR = "00002a9c-0000-1000-8000-00805f9b34fb"

    const val DR_TRUST_VENDOR_SERVICE = "0000ffb0-0000-1000-8000-00805f9b34fb"
    const val DR_TRUST_WRITE_CHAR = "0000ffb1-0000-1000-8000-00805f9b34fb"
    const val DR_TRUST_NOTIFY_CHAR = "0000ffb2-0000-1000-8000-00805f9b34fb"

    const val DR_TRUST_MAGIC_0 = 0xAC
    const val DR_TRUST_MAGIC_1 = 0x27
    const val DR_TRUST_TYPE_WEIGHT = 0xD5
    const val DR_TRUST_TYPE_IMPEDANCE = 0xD6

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

    /**
     * Parses a verified 20-byte Dr Trust `SSW526` (`0xAC 0x27`) live weight frame (`0xD5`).
     * Returns `null` for non-matching magic, non-`0xD5` frames, invalid checksum, or out-of-range weight.
     */
    fun parseDrTrustSsw526Frame(value: ByteArray, timestampEpochMs: Long): SmartScaleReading? {
        if (value.size != 20) return null
        if ((value[0].toInt() and 0xFF) != DR_TRUST_MAGIC_0) return null
        if ((value[1].toInt() and 0xFF) != DR_TRUST_MAGIC_1) return null
        if ((value[18].toInt() and 0xFF) != DR_TRUST_TYPE_WEIGHT) return null

        var sum = 0
        for (i in 2..18) {
            sum += value[i].toInt() and 0xFF
        }
        val expectedChecksum = sum and 0x1F
        val actualChecksum = value[19].toInt() and 0xFF
        if (expectedChecksum != actualChecksum) return null

        val u24 = ((value[3].toInt() and 0xFF) shl 16) or
            ((value[4].toInt() and 0xFF) shl 8) or
            (value[5].toInt() and 0xFF)
        val grams18 = u24 and 0x3FFFF
        if (grams18 !in 2_000..300_000) return null

        // Round to the scale LCD's 0.05 kg display step (e.g. 73.030 -> 73.05 kg).
        val rawKg = grams18 / 1000.0
        val displayKg = kotlin.math.round(rawKg * 20.0) / 20.0

        return SmartScaleReading(
            weightKg = displayKg,
            isStabilized = false,
            timestampEpochMs = timestampEpochMs,
            sourceProtocol = "Dr Trust SSW526 (0xFFB2)",
            rawHex = BluetoothSigLabels.formatBytesHex(value)
        )
    }
}
