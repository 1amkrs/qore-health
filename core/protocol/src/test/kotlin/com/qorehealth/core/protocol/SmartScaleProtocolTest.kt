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
}
