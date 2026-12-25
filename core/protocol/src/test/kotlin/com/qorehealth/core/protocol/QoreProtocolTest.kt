package com.qorehealth.core.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QoreProtocolTest {
    @Test
    fun unverifiedDecoderPreservesRawPayloadWithoutFabricatingMetrics() {
        val decoder = UnverifiedPebbleQoreDecoder()
        val packet = RawBlePacket(
            timestampEpochMs = 1_700_000_000_000L,
            characteristicUuid = "00000000-0000-1000-8000-00805f9b34fb",
            direction = PacketDirection.NOTIFICATION,
            payloadHex = "01020304"
        )

        val result = decoder.decode(packet)
        assertEquals(ProtocolVerificationStatus.NOT_VERIFIED, decoder.status)
        assertTrue(result is DecodeResult.RawCaptured)
        assertEquals("01020304", (result as DecodeResult.RawCaptured).packet.payloadHex)
    }

    @Test
    fun unverifiedDecoderRejectsBlankPayload() {
        val decoder = UnverifiedPebbleQoreDecoder()
        val packet = RawBlePacket(
            timestampEpochMs = 1_700_000_000_000L,
            characteristicUuid = "00000000-0000-1000-8000-00805f9b34fb",
            direction = PacketDirection.NOTIFICATION,
            payloadHex = ""
        )
        assertTrue(decoder.decode(packet) is DecodeResult.Error)
    }

    @Test
    fun bluetoothSigHelpersFormatHexAndPrintableStrings() {
        assertEquals("0a1bff", BluetoothSigLabels.formatBytesHex(byteArrayOf(0x0A, 0x1B, 0xFF.toByte())))
        assertEquals("PFB94", BluetoothSigLabels.decodePrintableUtf8OrNull("PFB94".encodeToByteArray()))
        assertNull(BluetoothSigLabels.decodePrintableUtf8OrNull(byteArrayOf(0x00, 0xFF.toByte(), 0x80.toByte())))
        assertEquals("Battery Service (SIG)", BluetoothSigLabels.serviceLabel("0000180F-0000-1000-8000-00805F9B34FB"))
    }

    @Test
    fun qoreCommandFramesVerifyLiveCapturedPacketsFromPblQore4A07() {
        val batteryTx = QoreCommandFrames.buildFrame16(QoreCommandFrames.CMD_BATTERY_OR_STATE)
        assertEquals("03000000000000000000000000000003", BluetoothSigLabels.formatBytesHex(batteryTx))

        val batteryRx = QoreCommandFrames.hexToBytesOrNull("03640000000000000000000000000067")!!
        val reading = QoreCommandFrames.parseBatteryResponse(batteryRx)
        assertEquals(QoreBatteryReading(percent = 100, isCharging = false), reading)

        // Checksum mod 256 proven by real hardware response: (0x43 + 0xFF) & 0xFF = 0x42
        val noDataRx = QoreCommandFrames.hexToBytesOrNull("43ff0000000000000000000000000042")!!
        assertTrue(QoreCommandFrames.isActivityNoDataResponse(noDataRx))

        val eventRx = QoreCommandFrames.hexToBytesOrNull("73010000000000000000000000000074")!!
        assertTrue(QoreCommandFrames.verifyFrame16(eventRx))

        // Corrupted checksum must be rejected
        val corrupt = batteryRx.copyOf().also { it[15] = 0x00 }
        assertNull(QoreCommandFrames.parseBatteryResponse(corrupt))
    }

    @Test
    fun realTimeHeartRateAndSpo2FramesBuildAndParseSafely() {
        val startHr = QoreCommandFrames.buildStartRealTime(RealTimeReadingType.HEART_RATE)
        assertEquals("6901010000000000000000000000006b", BluetoothSigLabels.formatBytesHex(startHr))
        val stopHr = QoreCommandFrames.buildStopRealTime(RealTimeReadingType.HEART_RATE)
        assertEquals("6a01000000000000000000000000006b", BluetoothSigLabels.formatBytesHex(stopHr))

        val startSpo2 = QoreCommandFrames.buildStartRealTime(RealTimeReadingType.SPO2)
        assertEquals("6903010000000000000000000000006d", BluetoothSigLabels.formatBytesHex(startSpo2))

        val validHrFrame = QoreCommandFrames.buildFrame16(
            QoreCommandFrames.CMD_START_REAL_TIME,
            byteArrayOf(0x01, 0x00, 72)
        )
        val parsedHr = QoreCommandFrames.parseRealTimeResponse(validHrFrame)
        assertEquals(RealTimeReadingType.HEART_RATE, parsedHr?.type)
        assertEquals(72, parsedHr?.value)
        assertTrue(parsedHr?.isValidValue == true)

        val validSpo2Frame = QoreCommandFrames.buildFrame16(
            QoreCommandFrames.CMD_START_REAL_TIME,
            byteArrayOf(0x03, 0x00, 98)
        )
        val parsedSpo2 = QoreCommandFrames.parseRealTimeResponse(validSpo2Frame)
        assertEquals(RealTimeReadingType.SPO2, parsedSpo2?.type)
        assertEquals(98, parsedSpo2?.value)
        assertTrue(parsedSpo2?.isValidValue == true)

        val warmingUp = QoreCommandFrames.buildFrame16(
            QoreCommandFrames.CMD_START_REAL_TIME,
            byteArrayOf(0x01, 0x00, 0)
        )
        assertEquals(false, QoreCommandFrames.parseRealTimeResponse(warmingUp)?.isValidValue)

        val offWrist = QoreCommandFrames.buildFrame16(
            QoreCommandFrames.CMD_START_REAL_TIME,
            byteArrayOf(0x03, 0x02, 95)
        )
        assertEquals(false, QoreCommandFrames.parseRealTimeResponse(offWrist)?.isValidValue)

        // Exact frames captured live from PBL Qore_4A07 (HS05PQA_2.00.00_260311)
        val liveHrRx = QoreCommandFrames.hexToBytesOrNull("690100650000160200000000000000e7")!!
        val liveHrParsed = QoreCommandFrames.parseRealTimeResponse(liveHrRx)
        assertEquals(RealTimeReadingType.HEART_RATE, liveHrParsed?.type)
        assertEquals(101, liveHrParsed?.value)
        assertTrue(liveHrParsed?.isValidValue == true)

        val liveSpo2Rx = QoreCommandFrames.hexToBytesOrNull("690300600100000000000000000000cd")!!
        val liveSpo2Parsed = QoreCommandFrames.parseRealTimeResponse(liveSpo2Rx)
        assertEquals(RealTimeReadingType.SPO2, liveSpo2Parsed?.type)
        assertEquals(96, liveSpo2Parsed?.value)
        assertTrue(liveSpo2Parsed?.isValidValue == true)

        assertTrue(QoreCommandFrames.verifyFrame16(QoreCommandFrames.hexToBytesOrNull("6a0165000000000000000000000000d0")!!))
        assertTrue(QoreCommandFrames.verifyFrame16(QoreCommandFrames.hexToBytesOrNull("6a0360000000000000000000000000cd")!!))
    }
}
