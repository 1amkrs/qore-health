package com.qorehealth.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmartScaleProtocolTest {

    @Test
    fun parsesAllLiveCapturedDrTrustSsw526Frames() {
        val cases = listOf(
            "ac2700691e40000000000000000000000003d51f" to 73.30,
            "ac2700691d5a000000000000000000000003d518" to 73.05,
            "ac2700691d3c000000000000000000000003d51a" to 73.00,
            "ac2700691d28000000000000000000000003d506" to 73.00,
            "ac2700691d46000000000000000000000003d504" to 73.05,
            "ac2700691bb6000000000000000000000003d512" to 72.65
        )
        for ((hex, expectedKg) in cases) {
            val bytes = QoreCommandFrames.hexToBytesOrNull(hex)!!
            val parsed = SmartScaleUuids.parseDrTrustSsw526Frame(bytes, 1_700_000_000_000L)
            assertNotNull("Failed to parse $hex", parsed)
            assertEquals("Weight mismatch for $hex", expectedKg, parsed!!.weightKg, 0.001)
        }
    }

    @Test
    fun rejectsBadChecksumOrWrongType() {
        val badChecksum = QoreCommandFrames.hexToBytesOrNull("ac2700691d46000000000000000000000003d505")!!
        assertNull(SmartScaleUuids.parseDrTrustSsw526Frame(badChecksum, 1_000L))

        val nonWeight = QoreCommandFrames.hexToBytesOrNull("ac2700691d46000000000000000000000003d605")!!
        assertNull(SmartScaleUuids.parseDrTrustSsw526Frame(nonWeight, 1_000L))

        val shortFrame = ByteArray(10)
        assertNull(SmartScaleUuids.parseDrTrustSsw526Frame(shortFrame, 1_000L))
    }

    @Test
    fun buildsValidSsw526ConfigFrameAndParsesImpedance() {
        val cfg = SmartScaleUuids.buildDrTrustSsw526ConfigFrame(
            epochSeconds = 1_798_425_600L,
            heightCm = 171,
            ageYears = 25,
            isMale = true,
            initialWeightKg = 73.05
        )
        assertEquals(20, cfg.size)
        assertEquals(0xAC, cfg[0].toInt() and 0xFF)
        assertEquals(0x27, cfg[1].toInt() and 0xFF)
        assertEquals(171, cfg[9].toInt() and 0xFF)
        assertEquals(25, cfg[12].toInt() and 0xFF)
        assertEquals(1, cfg[13].toInt() and 0xFF)
        assertEquals(0xD0, cfg[18].toInt() and 0xFF)
        val expectedSum = (2..16).sumOf { cfg[it].toInt() and 0xFF } and 0xFF
        assertEquals(expectedSum, cfg[19].toInt() and 0xFF)

        // Direct ohm value (real live SSW526 capture: 532 ohm, checksum 0x10)
        val liveD6 = QoreCommandFrames.hexToBytesOrNull("ac2701000214000000000000000000000003d610")!!
        assertEquals(532, SmartScaleUuids.parseDrTrustSsw526ImpedanceFrame(liveD6, 73.20))

        // Invalid checksum on 0xD6 must be rejected
        val badD6 = QoreCommandFrames.hexToBytesOrNull("ac2701000214000000000000000000000003d611")!!
        assertNull(SmartScaleUuids.parseDrTrustSsw526ImpedanceFrame(badD6, 73.20))

        // Hardware stabilization bit (byte[2] == 0x80) verified live on SSW526 after 0xD0 config
        val liveUnlocked = QoreCommandFrames.hexToBytesOrNull("ac2700691ddc000000000000000000000003d51a")!!
        val liveLocked = QoreCommandFrames.hexToBytesOrNull("ac2780691ddc000000000000000000000003d51a")!!
        val pUnlocked = SmartScaleUuids.parseDrTrustSsw526Frame(liveUnlocked, 1_000L)!!
        val pLocked = SmartScaleUuids.parseDrTrustSsw526Frame(liveLocked, 2_000L)!!
        assertEquals(73.20, pUnlocked.weightKg, 0.001)
        assertEquals(false, pUnlocked.isStabilized)
        assertEquals(73.20, pLocked.weightKg, 0.001)
        assertEquals(true, pLocked.isStabilized)

        // ADC scaled value (raw >= 1500): e.g. 4292 -> ((3292 - 292.2)/0.6)/10 = 499.97 -> 500 ohm
        val d6Adc = ByteArray(20).apply {
            this[0] = 0xAC.toByte()
            this[1] = 0x27
            this[2] = 0x01
            this[4] = (4292 ushr 8).toByte()
            this[5] = (4292 and 0xFF).toByte()
            this[18] = 0xD6.toByte()
            this[19] = ((2..18).sumOf { this[it].toInt() and 0xFF } and 0x1F).toByte()
        }
        assertEquals(500, SmartScaleUuids.parseDrTrustSsw526ImpedanceFrame(d6Adc, 73.05))
    }
}
