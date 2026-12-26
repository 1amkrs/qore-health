package com.qorehealth.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WearableAdaptersTest {

    @Test
    fun standardSigBatteryParserValidatesBounds() {
        assertEquals(QoreBatteryReading(85, false), StandardSigParsers.parseBatteryLevel(byteArrayOf(85)))
        assertNull(StandardSigParsers.parseBatteryLevel(byteArrayOf()))
        assertNull(StandardSigParsers.parseBatteryLevel(byteArrayOf(120.toByte())))
    }

    @Test
    fun heartRate8BitAnd16BitWithContactEnergyAndRrDecodeCorrectly() {
        // flags=0x1E (8-bit HR, contact supported+detected, energy present, RR present)
        // HR=72, energy=420 kJ (0x01A4 LE), RR=819 (~800ms), 870 (~850ms)
        val packet = byteArrayOf(
            0x1E,
            72,
            0xA4.toByte(), 0x01,
            0x33, 0x03, // 819 -> 800 ms
            0x66, 0x03  // 870 -> 850 ms
        )
        val parsed = StandardSigParsers.parseHeartRateMeasurement(packet)
        assertNotNull(parsed)
        assertEquals(72, parsed!!.bpm)
        assertEquals(true, parsed.sensorContact)
        assertEquals(420, parsed.energyExpendedKj)
        assertEquals(listOf(800, 850), parsed.rrIntervalsMs)

        // flags=0x05 (16-bit HR, contact supported & NOT detected) -> HR=185 (0x00B9 LE)
        val hr16 = StandardSigParsers.parseHeartRateMeasurement(byteArrayOf(0x05, 0xB9.toByte(), 0x00))
        assertEquals(185, hr16!!.bpm)
        assertEquals(false, hr16.sensorContact)
        assertNull(hr16.energyExpendedKj)
        assertTrue(hr16.rrIntervalsMs.isEmpty())
    }

    @Test
    fun standardSigAdapterComputesRollingRmssdHrvFromRrIntervals() {
        val adapter = StandardSigHealthAdapter()
        // 4 RR intervals: 800, 840, 800, 840 -> diffs = [40, -40, 40] -> RMSSD = 40 ms
        val pkt = byteArrayOf(
            0x10, 75,
            0x33, 0x03, // 819 -> 800 ms
            0x5C, 0x03, // 860 -> 840 ms
            0x33, 0x03, // 819 -> 800 ms
            0x5C, 0x03  // 860 -> 840 ms
        )
        val events = adapter.handleNotification(StandardSigParsers.CHR_HEART_RATE_MEAS, pkt, 1000L)
        val hr = events.single() as WearableAdapterEvent.HeartRate
        assertEquals(75, hr.bpm)
        assertEquals(40, hr.hrvRmssdMs)
    }

    @Test
    fun plxSfloatParsesSpo2AndPulseRateAndRejectsNan() {
        // SpO2 = 98 (mantissa=98, exp=0 -> 0x0062 LE), PR = 72.0 (mantissa=720, exp=-1 -> 0xF2D0 LE)
        val packet = byteArrayOf(0x00, 0x62, 0x00, 0xD0.toByte(), 0xF2.toByte())
        val parsed = StandardSigParsers.parsePlxMeasurement(packet)
        assertNotNull(parsed)
        assertEquals(98, parsed!!.percent)
        assertEquals(72, parsed.pulseRateBpm)

        // NaN SFLOAT = 0x07FF
        val nanPacket = byteArrayOf(0x00, 0xFF.toByte(), 0x07, 0x48, 0x00)
        assertNull(StandardSigParsers.parsePlxMeasurement(nanPacket))
    }

    @Test
    fun rscAndCscParsersDecodeSpeedCadenceDistanceAndWraparoundRpm() {
        // RSC: flags=0x07 (stride + distance + running), speed=3.5 m/s (896=0x0380), cadence=172, stride=110cm, dist=1250.5m (12505=0x000030D9)
        val rscBytes = byteArrayOf(
            0x07,
            0x80.toByte(), 0x03,
            172.toByte(),
            110, 0x00,
            0xD9.toByte(), 0x30, 0x00, 0x00
        )
        val rsc = StandardSigParsers.parseRscMeasurement(rscBytes)!!
        assertEquals(3.5, rsc.speedMps, 0.001)
        assertEquals(172, rsc.cadenceSpm)
        assertEquals(110, rsc.strideLengthCm)
        assertEquals(1250.5, rsc.totalDistanceMeters!!, 0.01)
        assertTrue(rsc.isRunning)

        // CSC crank-only (flags=0x02) with uint16 rollover: 65535 -> 2 (3 revs), time 65024 -> 1536 (2048 ticks = 2.0s => 90 rpm)
        val adapter = StandardSigHealthAdapter()
        val first = byteArrayOf(0x02, 0xFF.toByte(), 0xFF.toByte(), 0x00, 0xFE.toByte())
        val second = byteArrayOf(0x02, 0x02, 0x00, 0x00, 0x06)
        val e1 = adapter.handleNotification(StandardSigParsers.CHR_CSC_MEAS, first, 1000L).single() as WearableAdapterEvent.CyclingMetrics
        assertNull(e1.cadenceRpm)
        val e2 = adapter.handleNotification(StandardSigParsers.CHR_CSC_MEAS, second, 3000L).single() as WearableAdapterEvent.CyclingMetrics
        assertEquals(90, e2.cadenceRpm)
    }

    @Test
    fun registryMatchesMultiAdapterAndCustomPluggableAdapters() {
        val registry = WearableProtocolRegistry()

        // Pebble Qore / QRing exposes Oudmon command + Big Data services
        val qoreSvcs = setOf(QoreCommandFrames.COMMAND_SERVICE_UUID, QoreCommandFrames.BIG_DATA_SERVICE_UUID)
        val qoreMatches = registry.matchAll(qoreSvcs)
        assertEquals(listOf("oudmon-qring"), qoreMatches.map { it.id })
        assertTrue(WearableCapability.FULL_SYNC in registry.capabilitiesFor(qoreSvcs))
        assertTrue(WearableCapability.SPO2 in registry.capabilitiesFor(qoreSvcs))

        // Polar / Garmin / Wahoo chest strap broadcasting standard HR + Battery
        val strapSvcs = setOf(StandardSigParsers.SVC_HEART_RATE, StandardSigParsers.SVC_BATTERY)
        assertEquals(listOf("bluetooth-sig-health"), registry.matchAll(strapSvcs).map { it.id })
        assertEquals(
            setOf(WearableCapability.BATTERY, WearableCapability.HEART_RATE),
            registry.capabilitiesFor(strapSvcs)
        )

        // Unknown proprietary device safely yields no adapters
        assertTrue(registry.matchAll(setOf("0000aaaa-0000-1000-8000-00805f9b34fb")).isEmpty())
        assertFalse(registry.capabilitiesFor(emptySet()).isNotEmpty())

        // Pluggable custom adapter registration
        registry.register(object : WearableProtocolAdapter {
            override val id = "custom-demo"
            override val displayName = "Custom Open Band"
            override val status = ProtocolVerificationStatus.PARTIALLY_VERIFIED
            override val priority = 50
            override fun matches(serviceUuids: Set<String>) = "0000fee0-0000-1000-8000-00805f9b34fb" in serviceUuids
            override fun activeCapabilities(serviceUuids: Set<String>) = setOf(WearableCapability.HEART_RATE)
            override fun handleNotification(characteristicUuid: String, value: ByteArray, timestampEpochMs: Long) = emptyList<WearableAdapterEvent>()
            override fun reset() = Unit
        })
        assertEquals("Custom Open Band", registry.primaryAdapter(setOf("0000fee0-0000-1000-8000-00805f9b34fb"))?.displayName)
    }
}
