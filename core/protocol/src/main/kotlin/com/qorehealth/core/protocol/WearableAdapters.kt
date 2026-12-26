package com.qorehealth.core.protocol

import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * High-level capabilities detected on a connected wearable or fitness sensor.
 * Shown as concise, user-friendly labels in the UI without exposing raw UUIDs.
 */
@Serializable
enum class WearableCapability(val label: String) {
    BATTERY("Battery"),
    HEART_RATE("Heart Rate"),
    HRV("HRV"),
    SPO2("Blood Oxygen"),
    RUNNING("Running"),
    CYCLING("Cycling"),
    FULL_SYNC("Full Sync")
}

/**
 * Normalized live telemetry streamed from standard Bluetooth SIG sensors
 * (chest straps, optical armbands, pulse oximeters, foot pods, bike sensors,
 * and watches with Broadcast HR enabled).
 */
@Serializable
data class LiveFitnessTelemetry(
    val sourceProtocol: String? = null,
    val lastHrBpm: Int? = null,
    val lastHrEpochMs: Long? = null,
    val sensorContact: Boolean? = null,
    val lastHrvRmssdMs: Int? = null,
    val lastSpo2Percent: Int? = null,
    val lastSpo2EpochMs: Long? = null,
    val runningSpeedMps: Double? = null,
    val runningCadenceSpm: Int? = null,
    val runningStrideLengthCm: Int? = null,
    val runningDistanceMeters: Double? = null,
    val isRunning: Boolean? = null,
    val cyclingCadenceRpm: Int? = null,
    val cyclingWheelRevs: Long? = null
) {
    val hasAnyMetric: Boolean
        get() = lastHrBpm != null ||
            lastSpo2Percent != null ||
            runningSpeedMps != null ||
            runningCadenceSpm != null ||
            cyclingCadenceRpm != null
}

sealed interface WearableAdapterEvent {
    data class Battery(val reading: QoreBatteryReading) : WearableAdapterEvent
    data class HeartRate(
        val bpm: Int,
        val sensorContact: Boolean? = null,
        val energyExpendedKj: Int? = null,
        val rrIntervalsMs: List<Int> = emptyList(),
        val hrvRmssdMs: Int? = null
    ) : WearableAdapterEvent
    data class Spo2(val percent: Int, val pulseRateBpm: Int? = null) : WearableAdapterEvent
    data class RunningMetrics(
        val speedMps: Double,
        val cadenceSpm: Int,
        val strideLengthCm: Int? = null,
        val totalDistanceMeters: Double? = null,
        val isRunning: Boolean
    ) : WearableAdapterEvent
    data class CyclingMetrics(
        val cumulativeWheelRevs: Long? = null,
        val cumulativeCrankRevs: Int? = null,
        val cadenceRpm: Int? = null
    ) : WearableAdapterEvent
}

/**
 * Pluggable wearable protocol adapter contract.
 * Adding support for another open or community-documented wearable family only
 * requires implementing this interface and registering it with
 * [WearableProtocolRegistry].
 */
interface WearableProtocolAdapter {
    val id: String
    val displayName: String
    val status: ProtocolVerificationStatus
    val priority: Int

    fun matches(serviceUuids: Set<String>): Boolean
    fun activeCapabilities(serviceUuids: Set<String>): Set<WearableCapability>
    fun notificationCharacteristics(serviceUuids: Set<String>): List<String> = emptyList()
    fun handleNotification(
        characteristicUuid: String,
        value: ByteArray,
        timestampEpochMs: Long
    ): List<WearableAdapterEvent>
    fun reset()
}

/**
 * Official Bluetooth SIG GATT parsers for universal fitness devices:
 * - Battery Level (`0x2A19`)
 * - Heart Rate Measurement (`0x2A37`, HRS v1.0)
 * - Pulse Oximeter Spot-Check (`0x2A5E`) & Continuous (`0x2A5F`, PLXS v1.0)
 * - Running Speed and Cadence (`0x2A53`, RSCS v1.0)
 * - Cycling Speed and Cadence (`0x2A5B`, CSCS v1.0)
 */
object StandardSigParsers {
    const val SVC_BATTERY = "0000180f-0000-1000-8000-00805f9b34fb"
    const val SVC_HEART_RATE = "0000180d-0000-1000-8000-00805f9b34fb"
    const val SVC_RUNNING_SC = "00001814-0000-1000-8000-00805f9b34fb"
    const val SVC_CYCLING_SC = "00001816-0000-1000-8000-00805f9b34fb"
    const val SVC_PULSE_OX = "00001822-0000-1000-8000-00805f9b34fb"
    const val SVC_FITNESS_MACHINE = "00001826-0000-1000-8000-00805f9b34fb"

    const val CHR_BATTERY_LEVEL = "00002a19-0000-1000-8000-00805f9b34fb"
    const val CHR_HEART_RATE_MEAS = "00002a37-0000-1000-8000-00805f9b34fb"
    const val CHR_RSC_MEAS = "00002a53-0000-1000-8000-00805f9b34fb"
    const val CHR_CSC_MEAS = "00002a5b-0000-1000-8000-00805f9b34fb"
    const val CHR_PLX_SPOT_CHECK = "00002a5e-0000-1000-8000-00805f9b34fb"
    const val CHR_PLX_CONTINUOUS = "00002a5f-0000-1000-8000-00805f9b34fb"

    fun parseBatteryLevel(value: ByteArray): QoreBatteryReading? {
        if (value.isEmpty()) return null
        val pct = value[0].toInt() and 0xFF
        if (pct !in 0..100) return null
        return QoreBatteryReading(percent = pct, isCharging = false)
    }

    /**
     * Parses Bluetooth SIG `0x2A37` Heart Rate Measurement per HRS v1.0 §3.1.1.
     */
    fun parseHeartRateMeasurement(value: ByteArray): WearableAdapterEvent.HeartRate? {
        if (value.size < 2) return null
        val flags = value[0].toInt() and 0xFF
        val is16Bit = (flags and 0x01) != 0
        val contactBits = (flags and 0x06) ushr 1
        val sensorContact: Boolean? = when (contactBits) {
            0x02 -> false
            0x03 -> true
            else -> null
        }
        val energyPresent = (flags and 0x08) != 0
        val rrPresent = (flags and 0x10) != 0

        var idx = 1
        val bpm = if (is16Bit) {
            if (value.size < idx + 2) return null
            val v = uint16Le(value, idx)
            idx += 2
            v
        } else {
            val v = value[idx].toInt() and 0xFF
            idx += 1
            v
        }
        if (bpm !in 25..260) return null

        val energyKj: Int? = if (energyPresent && value.size >= idx + 2) {
            val e = uint16Le(value, idx)
            idx += 2
            e
        } else {
            null
        }

        val rrMs = mutableListOf<Int>()
        if (rrPresent) {
            while (value.size >= idx + 2) {
                val rawRr = uint16Le(value, idx)
                idx += 2
                val ms = (rawRr * 1000.0 / 1024.0).roundToInt()
                if (ms in 300..2000) rrMs.add(ms)
            }
        }
        return WearableAdapterEvent.HeartRate(
            bpm = bpm,
            sensorContact = sensorContact,
            energyExpendedKj = energyKj,
            rrIntervalsMs = rrMs
        )
    }

    /**
     * Parses Bluetooth SIG `0x2A5E` (Spot-Check) or `0x2A5F` (Continuous) PLX measurement.
     * Bytes `[0]` = flags, `[1..2]` = SpO2 SFLOAT, `[3..4]` = Pulse Rate SFLOAT.
     */
    fun parsePlxMeasurement(value: ByteArray): WearableAdapterEvent.Spo2? {
        if (value.size < 5) return null
        val spo2Raw = decodeSfloat(value, 1) ?: return null
        val spo2 = spo2Raw.roundToInt()
        if (spo2 !in 70..100) return null
        val prRaw = decodeSfloat(value, 3)
        val pr = prRaw?.roundToInt()?.takeIf { it in 25..260 }
        return WearableAdapterEvent.Spo2(percent = spo2, pulseRateBpm = pr)
    }

    /**
     * Parses Bluetooth SIG `0x2A53` Running Speed and Cadence measurement per RSCS v1.0 §3.1.1.
     */
    fun parseRscMeasurement(value: ByteArray): WearableAdapterEvent.RunningMetrics? {
        if (value.size < 4) return null
        val flags = value[0].toInt() and 0xFF
        val hasStride = (flags and 0x01) != 0
        val hasDistance = (flags and 0x02) != 0
        val isRunning = (flags and 0x04) != 0

        val speedMps = uint16Le(value, 1) / 256.0
        val cadenceSpm = value[3].toInt() and 0xFF
        var idx = 4

        val strideCm = if (hasStride && value.size >= idx + 2) {
            val s = uint16Le(value, idx)
            idx += 2
            s
        } else {
            null
        }
        val distMeters = if (hasDistance && value.size >= idx + 4) {
            uint32Le(value, idx) / 10.0
        } else {
            null
        }
        return WearableAdapterEvent.RunningMetrics(
            speedMps = speedMps,
            cadenceSpm = cadenceSpm,
            strideLengthCm = strideCm,
            totalDistanceMeters = distMeters,
            isRunning = isRunning
        )
    }

    data class RawCscSample(
        val cumulativeWheelRevs: Long?,
        val lastWheelEventTimeTicks: Int?,
        val cumulativeCrankRevs: Int?,
        val lastCrankEventTimeTicks: Int?
    )

    /**
     * Parses Bluetooth SIG `0x2A5B` Cycling Speed and Cadence measurement per CSCS v1.0 §3.1.1.
     */
    fun parseCscMeasurement(value: ByteArray): RawCscSample? {
        if (value.isEmpty()) return null
        val flags = value[0].toInt() and 0xFF
        val hasWheel = (flags and 0x01) != 0
        val hasCrank = (flags and 0x02) != 0
        var idx = 1

        var wheelRevs: Long? = null
        var wheelTime: Int? = null
        if (hasWheel) {
            if (value.size < idx + 6) return null
            wheelRevs = uint32Le(value, idx)
            wheelTime = uint16Le(value, idx + 4)
            idx += 6
        }
        var crankRevs: Int? = null
        var crankTime: Int? = null
        if (hasCrank) {
            if (value.size < idx + 4) return null
            crankRevs = uint16Le(value, idx)
            crankTime = uint16Le(value, idx + 2)
        }
        if (wheelRevs == null && crankRevs == null) return null
        return RawCscSample(wheelRevs, wheelTime, crankRevs, crankTime)
    }

    /**
     * Decodes an IEEE-11073 16-bit SFLOAT (little-endian).
     * Rejects reserved NaN / NRes / +/-Infinity / RFU sentinel encodings.
     */
    fun decodeSfloat(bytes: ByteArray, offset: Int): Double? {
        val raw = uint16Le(bytes, offset)
        if (raw == 0x07FF || raw == 0x0800 || raw == 0x07FE || raw == 0x0802 || raw == 0x0801) {
            return null
        }
        val rawMantissa = raw and 0x0FFF
        val mantissa = if (rawMantissa >= 0x0800) rawMantissa - 0x1000 else rawMantissa
        val rawExponent = (raw ushr 12) and 0x0F
        val exponent = if (rawExponent >= 0x08) rawExponent - 0x10 else rawExponent
        return mantissa * 10.0.pow(exponent.toDouble())
    }

    /**
     * Computes RMSSD (ms) from consecutive RR intervals in milliseconds.
     * Requires at least 4 valid intervals to avoid noisy single-pair estimates.
     */
    fun computeRmssdMs(rrIntervalsMs: List<Int>): Int? {
        if (rrIntervalsMs.size < 4) return null
        var sumSqDiff = 0.0
        var count = 0
        for (i in 0 until rrIntervalsMs.size - 1) {
            val diff = (rrIntervalsMs[i + 1] - rrIntervalsMs[i]).toDouble()
            sumSqDiff += diff * diff
            count++
        }
        if (count == 0) return null
        val rmssd = sqrt(sumSqDiff / count).roundToInt()
        return rmssd.takeIf { it in 5..300 }
    }

    private fun uint16Le(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun uint32Le(bytes: ByteArray, offset: Int): Long =
        (bytes[offset].toLong() and 0xFFL) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFFL) shl 24)
}

/**
 * Universal adapter covering any Bluetooth SIG-compliant chest strap, optical
 * armband, pulse oximeter, foot pod, cycling sensor, or watch broadcasting HR.
 */
class StandardSigHealthAdapter : WearableProtocolAdapter {
    override val id: String = "bluetooth-sig-health"
    override val displayName: String = "Bluetooth Health Standard"
    override val status: ProtocolVerificationStatus = ProtocolVerificationStatus.VERIFIED
    override val priority: Int = 10

    private val rrWindow = ArrayDeque<Int>()
    private var lastCrankRevs: Int? = null
    private var lastCrankTimeTicks: Int? = null

    private val supportedServices = setOf(
        StandardSigParsers.SVC_BATTERY,
        StandardSigParsers.SVC_HEART_RATE,
        StandardSigParsers.SVC_PULSE_OX,
        StandardSigParsers.SVC_RUNNING_SC,
        StandardSigParsers.SVC_CYCLING_SC
    )

    override fun matches(serviceUuids: Set<String>): Boolean =
        serviceUuids.any { it.lowercase() in supportedServices }

    override fun activeCapabilities(serviceUuids: Set<String>): Set<WearableCapability> {
        val lower = serviceUuids.map { it.lowercase() }.toSet()
        return buildSet {
            if (StandardSigParsers.SVC_BATTERY in lower) add(WearableCapability.BATTERY)
            if (StandardSigParsers.SVC_HEART_RATE in lower) add(WearableCapability.HEART_RATE)
            if (StandardSigParsers.SVC_PULSE_OX in lower) add(WearableCapability.SPO2)
            if (StandardSigParsers.SVC_RUNNING_SC in lower) add(WearableCapability.RUNNING)
            if (StandardSigParsers.SVC_CYCLING_SC in lower) add(WearableCapability.CYCLING)
        }
    }

    override fun notificationCharacteristics(serviceUuids: Set<String>): List<String> {
        val lower = serviceUuids.map { it.lowercase() }.toSet()
        return buildList {
            if (StandardSigParsers.SVC_BATTERY in lower) add(StandardSigParsers.CHR_BATTERY_LEVEL)
            if (StandardSigParsers.SVC_HEART_RATE in lower) add(StandardSigParsers.CHR_HEART_RATE_MEAS)
            if (StandardSigParsers.SVC_PULSE_OX in lower) {
                add(StandardSigParsers.CHR_PLX_CONTINUOUS)
                add(StandardSigParsers.CHR_PLX_SPOT_CHECK)
            }
            if (StandardSigParsers.SVC_RUNNING_SC in lower) add(StandardSigParsers.CHR_RSC_MEAS)
            if (StandardSigParsers.SVC_CYCLING_SC in lower) add(StandardSigParsers.CHR_CSC_MEAS)
        }
    }

    override fun handleNotification(
        characteristicUuid: String,
        value: ByteArray,
        timestampEpochMs: Long
    ): List<WearableAdapterEvent> = when (characteristicUuid.lowercase()) {
        StandardSigParsers.CHR_BATTERY_LEVEL -> {
            StandardSigParsers.parseBatteryLevel(value)?.let { listOf(WearableAdapterEvent.Battery(it)) }.orEmpty()
        }
        StandardSigParsers.CHR_HEART_RATE_MEAS -> {
            val hr = StandardSigParsers.parseHeartRateMeasurement(value) ?: return emptyList()
            hr.rrIntervalsMs.forEach { rr ->
                if (rrWindow.size >= MAX_RR_WINDOW) rrWindow.removeFirst()
                rrWindow.addLast(rr)
            }
            val rmssd = if (hr.rrIntervalsMs.isNotEmpty()) {
                StandardSigParsers.computeRmssdMs(rrWindow.toList())
            } else {
                null
            }
            listOf(hr.copy(hrvRmssdMs = rmssd))
        }
        StandardSigParsers.CHR_PLX_CONTINUOUS, StandardSigParsers.CHR_PLX_SPOT_CHECK -> {
            StandardSigParsers.parsePlxMeasurement(value)?.let { listOf(it) }.orEmpty()
        }
        StandardSigParsers.CHR_RSC_MEAS -> {
            StandardSigParsers.parseRscMeasurement(value)?.let { listOf(it) }.orEmpty()
        }
        StandardSigParsers.CHR_CSC_MEAS -> {
            val raw = StandardSigParsers.parseCscMeasurement(value) ?: return emptyList()
            var cadenceRpm: Int? = null
            if (raw.cumulativeCrankRevs != null && raw.lastCrankEventTimeTicks != null) {
                val prevRevs = lastCrankRevs
                val prevTime = lastCrankTimeTicks
                if (prevRevs != null && prevTime != null) {
                    val dRevs = (raw.cumulativeCrankRevs - prevRevs) and 0xFFFF
                    val dTicks = (raw.lastCrankEventTimeTicks - prevTime) and 0xFFFF
                    if (dRevs in 1..20 && dTicks > 0) {
                        val minutes = dTicks / (1024.0 * 60.0)
                        val rpm = (dRevs / minutes).roundToInt()
                        if (rpm in 10..220) cadenceRpm = rpm
                    }
                }
                lastCrankRevs = raw.cumulativeCrankRevs
                lastCrankTimeTicks = raw.lastCrankEventTimeTicks
            }
            listOf(
                WearableAdapterEvent.CyclingMetrics(
                    cumulativeWheelRevs = raw.cumulativeWheelRevs,
                    cumulativeCrankRevs = raw.cumulativeCrankRevs,
                    cadenceRpm = cadenceRpm
                )
            )
        }
        else -> emptyList()
    }

    override fun reset() {
        rrWindow.clear()
        lastCrankRevs = null
        lastCrankTimeTicks = null
    }

    private companion object {
        const val MAX_RR_WINDOW = 32
    }
}

/**
 * Adapter identifying Oudmon / QRing-family wearables (including Pebble Qore
 * PFB94 / `PBL Qore_4A07`). Full history sync, sleep/nap Big Data, and live
 * spot checks remain driven by [QoreCommandFrames] and its verified assemblers.
 */
class OudmonQRingAdapter : WearableProtocolAdapter {
    override val id: String = "oudmon-qring"
    override val displayName: String = "QRing / Pebble Qore"
    override val status: ProtocolVerificationStatus = ProtocolVerificationStatus.PARTIALLY_VERIFIED
    override val priority: Int = 100

    override fun matches(serviceUuids: Set<String>): Boolean =
        serviceUuids.any { it.equals(QoreCommandFrames.COMMAND_SERVICE_UUID, ignoreCase = true) }

    override fun activeCapabilities(serviceUuids: Set<String>): Set<WearableCapability> {
        val lower = serviceUuids.map { it.lowercase() }.toSet()
        return buildSet {
            if (QoreCommandFrames.COMMAND_SERVICE_UUID in lower) {
                add(WearableCapability.FULL_SYNC)
                add(WearableCapability.BATTERY)
                add(WearableCapability.HEART_RATE)
                add(WearableCapability.HRV)
            }
            if (QoreCommandFrames.BIG_DATA_SERVICE_UUID in lower) {
                add(WearableCapability.SPO2)
            }
        }
    }

    override fun notificationCharacteristics(serviceUuids: Set<String>): List<String> = buildList {
        if (serviceUuids.any { it.equals(QoreCommandFrames.COMMAND_SERVICE_UUID, ignoreCase = true) }) {
            add(QoreCommandFrames.COMMAND_NOTIFY_CHAR_UUID)
        }
        if (serviceUuids.any { it.equals(QoreCommandFrames.BIG_DATA_SERVICE_UUID, ignoreCase = true) }) {
            add(QoreCommandFrames.BIG_DATA_NOTIFY_CHAR_UUID)
        }
    }

    override fun handleNotification(
        characteristicUuid: String,
        value: ByteArray,
        timestampEpochMs: Long
    ): List<WearableAdapterEvent> {
        if (!characteristicUuid.equals(QoreCommandFrames.COMMAND_NOTIFY_CHAR_UUID, ignoreCase = true)) {
            return emptyList()
        }
        val events = mutableListOf<WearableAdapterEvent>()
        QoreCommandFrames.parseBatteryResponse(value)?.let {
            events.add(WearableAdapterEvent.Battery(it))
        }
        return events
    }

    override fun reset() = Unit
}

/**
 * Registry coordinating all wearable protocol adapters discovered on a device.
 * Devices exposing both standard Bluetooth SIG services and a proprietary
 * vendor service match both adapters cleanly.
 */
class WearableProtocolRegistry(
    initialAdapters: List<WearableProtocolAdapter> = defaultAdapters()
) {
    private val registered = initialAdapters.toMutableList()

    fun register(adapter: WearableProtocolAdapter) {
        registered.removeAll { it.id == adapter.id }
        registered.add(adapter)
    }

    val adapters: List<WearableProtocolAdapter>
        get() = registered.sortedByDescending { it.priority }

    fun matchAll(serviceUuids: Set<String>): List<WearableProtocolAdapter> =
        adapters.filter { it.matches(serviceUuids) }

    fun primaryAdapter(serviceUuids: Set<String>): WearableProtocolAdapter? =
        matchAll(serviceUuids).firstOrNull()

    fun capabilitiesFor(serviceUuids: Set<String>): Set<WearableCapability> =
        matchAll(serviceUuids).flatMapTo(linkedSetOf()) { it.activeCapabilities(serviceUuids) }

    fun resetAll() {
        registered.forEach { it.reset() }
    }

    companion object {
        val HEALTH_SCAN_SERVICE_HINTS: Set<String> = setOf(
            "180d", // Heart Rate
            "180f", // Battery
            "1814", // Running Speed & Cadence
            "1816", // Cycling Speed & Cadence
            "1822", // Pulse Oximeter
            "1826", // Fitness Machine
            "6e40fff0", // Oudmon / QRing command channel
            "de5bf728", // Oudmon / QRing bulk data channel
            "fee7", // Legacy wearable stub
            "fee0", // Huami / Mi Band advertisement family
            "feea"
        )

        fun defaultAdapters(): List<WearableProtocolAdapter> = listOf(
            OudmonQRingAdapter(),
            StandardSigHealthAdapter()
        )
    }
}
