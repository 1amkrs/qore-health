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
}
