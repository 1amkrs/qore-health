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
        // Bit 7 of byte[2] is set by SSW526 once 0xD0 config handshake is active and weight locks.
        val hardwareStabilized = (value[2].toInt() and 0x80) != 0

        return SmartScaleReading(
            weightKg = displayKg,
            isStabilized = hardwareStabilized,
            timestampEpochMs = timestampEpochMs,
            sourceProtocol = "Dr Trust SSW526 (0xFFB2)",
            rawHex = BluetoothSigLabels.formatBytesHex(value)
        )
    }

    /**
     * Builds the 20-byte `0xAC 0x27` `0xD0` user profile configuration frame sent
     * to `0xFFB1` right after enabling `0xFFB2` notifications so the scale runs its
     * barefoot BIA impedance scan (`0xD6`) instead of staying in weight-only mode.
     *
     * Wire layout:
     * `[0]=0xAC, [1]=0x27, [2..5]=unixSec BE, [6]=0x04, [7]=unit(0=kg), [8]=userId(1),`
     * `[9]=heightCm, [10..11]=initWeight*100 BE, [12]=age, [13]=gender(1=M,2=F),`
     * `[14..15]=targetWeight*100 BE, [16]=0x03, [17]=0x00, [18]=0xD0, [19]=sum([2..16])&0xFF`.
     */
    fun buildDrTrustSsw526ConfigFrame(
        epochSeconds: Long,
        heightCm: Int,
        ageYears: Int,
        isMale: Boolean,
        initialWeightKg: Double = 70.0,
        targetWeightKg: Double = initialWeightKg,
        unitCode: Int = 0
    ): ByteArray {
        val h = heightCm.coerceIn(100, 240)
        val a = ageYears.coerceIn(10, 100)
        val g = if (isMale) 0x01 else 0x02
        val initW = kotlin.math.ceil(initialWeightKg.coerceIn(20.0, 250.0) * 100.0).toInt().coerceIn(0, 0xFFFF)
        val targetW = kotlin.math.ceil(targetWeightKg.coerceIn(20.0, 250.0) * 100.0).toInt().coerceIn(0, 0xFFFF)

        val frame = ByteArray(20)
        frame[0] = DR_TRUST_MAGIC_0.toByte()
        frame[1] = DR_TRUST_MAGIC_1.toByte()
        frame[2] = ((epochSeconds ushr 24) and 0xFF).toByte()
        frame[3] = ((epochSeconds ushr 16) and 0xFF).toByte()
        frame[4] = ((epochSeconds ushr 8) and 0xFF).toByte()
        frame[5] = (epochSeconds and 0xFF).toByte()
        frame[6] = 0x04
        frame[7] = (unitCode and 0xFF).toByte()
        frame[8] = 0x01
        frame[9] = (h and 0xFF).toByte()
        frame[10] = ((initW ushr 8) and 0xFF).toByte()
        frame[11] = (initW and 0xFF).toByte()
        frame[12] = (a and 0xFF).toByte()
        frame[13] = (g and 0xFF).toByte()
        frame[14] = ((targetW ushr 8) and 0xFF).toByte()
        frame[15] = (targetW and 0xFF).toByte()
        frame[16] = 0x03
        frame[17] = 0x00
        frame[18] = 0xD0.toByte()

        var sum = 0
        for (i in 2..16) {
            sum += frame[i].toInt() and 0xFF
        }
        frame[19] = (sum and 0xFF).toByte()
        return frame
    }

    /**
     * Parses a 20-byte `0xAC 0x27` `0xD6` ADC / bioelectrical impedance frame.
     * Returns resistance in ohms (`100..1500 Ω`) or `null` if invalid/unsupported.
     */
    fun parseDrTrustSsw526ImpedanceFrame(value: ByteArray, currentWeightKg: Double): Int? {
        if (value.size != 20) return null
        if ((value[0].toInt() and 0xFF) != DR_TRUST_MAGIC_0) return null
        if ((value[1].toInt() and 0xFF) != DR_TRUST_MAGIC_1) return null
        if ((value[18].toInt() and 0xFF) != DR_TRUST_TYPE_IMPEDANCE) return null
        if ((value[2].toInt() and 0xFF) != 0x01) return null

        var sum = 0
        for (i in 2..18) {
            sum += value[i].toInt() and 0xFF
        }
        if ((sum and 0x1F) != (value[19].toInt() and 0xFF)) return null

        val rawAdc = ((value[4].toInt() and 0xFF) shl 8) or (value[5].toInt() and 0xFF)
        if (rawAdc <= 0) return null
        val ohm = if (rawAdc >= 1500 && currentWeightKg > 10.0) {
            (((rawAdc - 1000.0) + (currentWeightKg * 10.0 * -0.4)) / 0.6) / 10.0
        } else {
            rawAdc.toDouble()
        }
        val rounded = kotlin.math.round(ohm).toInt()
        return rounded.takeIf { it in 100..1500 }
    }
}
