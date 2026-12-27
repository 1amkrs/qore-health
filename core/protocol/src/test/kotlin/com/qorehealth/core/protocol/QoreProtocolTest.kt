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

    @Test
    fun activitySlotsAndBigDataSleepFrameParseLiveHardwareCaptures() {
        // Live captures from PBL Qore_4A07 on 2026-12-26
        val hdrToday = QoreCommandFrames.hexToBytesOrNull("43f00100000000000000000000000034")!!
        assertEquals(1, QoreCommandFrames.parseActivityHeaderCount(hdrToday))
        assertNull(QoreCommandFrames.parseActivitySlot(hdrToday))

        val slotToday = QoreCommandFrames.parseActivitySlot(
            QoreCommandFrames.hexToBytesOrNull("43261226000001262a5301da00000020")!!
        )!!
        assertEquals(2026, slotToday.year)
        assertEquals(12, slotToday.month)
        assertEquals(26, slotToday.day)
        assertEquals(0, slotToday.slotIndex)
        assertEquals(0, slotToday.hour)
        assertEquals(339, slotToday.steps)
        assertEquals(218, slotToday.distanceMeters)
        assertEquals(10_790, slotToday.caloriesCal)

        val hdrYesterday = QoreCommandFrames.hexToBytesOrNull("43f00400000000000000000000000037")!!
        assertEquals(4, QoreCommandFrames.parseActivityHeaderCount(hdrYesterday))

        val yesterdayHex = listOf(
            "432612255000042a0315001000000046",
            "43261225540104e0010c000a000000f0",
            "432612255802040e38c401230100002d",
            "432612255c0304cc10880058000000bf"
        )
        val parsed = yesterdayHex.map { QoreCommandFrames.parseActivitySlot(QoreCommandFrames.hexToBytesOrNull(it)!!)!! }
        assertEquals(listOf(20, 21, 22, 23), parsed.map { it.hour })
        assertEquals(621, parsed.sumOf { it.steps })
        assertEquals(405, parsed.sumOf { it.distanceMeters })
        assertEquals(19_940, parsed.sumOf { it.caloriesCal })

        // Unsolicited 0x73 0x2C event frame checksum
        assertTrue(QoreCommandFrames.verifyFrame16(QoreCommandFrames.hexToBytesOrNull("732c000000000000000000000000009f")!!))

        // Corrupt checksum and invalid BCD month must return null
        val badChecksum = QoreCommandFrames.hexToBytesOrNull("43261226000001262a5301da00000021")!!
        assertNull(QoreCommandFrames.parseActivitySlot(badChecksum))

        val badBcd = QoreCommandFrames.buildFrame16(
            QoreCommandFrames.CMD_ACTIVITY_DAY,
            byteArrayOf(0x26, 0x1A, 0x01, 0x00, 0x00, 0x01)
        )
        assertNull(QoreCommandFrames.parseActivitySlot(badBcd))

        // Live Big Data sleep reply (0 nights stored): BC 27 01 00 BF 40 00
        assertEquals(0x40BF, QoreCommandFrames.crc16Modbus(byteArrayOf(0x00)))
        val assembler = BigDataFrameAssembler()
        val part1 = QoreCommandFrames.hexToBytesOrNull("bc2701")!!
        val part2 = QoreCommandFrames.hexToBytesOrNull("00bf4000")!!
        assertTrue(assembler.append(part1).isEmpty())
        val frames = assembler.append(part2)
        assertEquals(1, frames.size)
        val f = frames[0]
        assertEquals(0xBC, f.magic)
        assertEquals(0x27, f.dataId)
        assertEquals(1, f.dataLen)
        assertTrue(f.crcValid)
        assertEquals(0, f.payload[0].toInt() and 0xFF)
    }

    @Test
    fun officialPebbleQoreSnoopFramesDecodeActivityHrStressHrvSpo2AndSleepRequests() {
        // Official request frames captured from com.pebble.ring.app HCI snoop log
        assertEquals("43000f005f01000000000000000000b2", BluetoothSigLabels.formatBytesHex(QoreCommandFrames.buildActivityDayRequest(0)))
        assertEquals("43010f005f01000000000000000000b3", BluetoothSigLabels.formatBytesHex(QoreCommandFrames.buildActivityDayRequest(1)))
        assertEquals("bc270200c0700001", BluetoothSigLabels.formatBytesHex(QoreCommandFrames.buildSleepRequest(0x00)))
        assertEquals("bc2702008180ff01", BluetoothSigLabels.formatBytesHex(QoreCommandFrames.buildSleepRequest(0xFF)))
        assertEquals("bc2a0100ff00ff", BluetoothSigLabels.formatBytesHex(QoreCommandFrames.buildSpo2HistoryRequest()))
        assertEquals("155419306b000000000000000000001d", BluetoothSigLabels.formatBytesHex(QoreCommandFrames.buildHeartRateLogRequest(1_798_314_324L)))

        // Full-day 0x43 (flag=1 -> 10 cal units) matches 0x48 live totals exactly
        val fullDayHex = listOf(
            "4326122600000937045301da00000013",
            "432612260401099a033601bc0000003f",
            "432612260802096f08a902b70100008e",
            "432612260c0309cf033101c600000083",
            "432612261404095c0022001300000053",
            "432612261c050982002c001a00000093",
            "432612262006097c002e001900000093",
            "4326122624070921000c000700000009",
            "432612264c08099a0039001f000000f0"
        )
        val fullSlots = fullDayHex.map {
            QoreCommandFrames.parseActivitySlot(QoreCommandFrames.hexToBytesOrNull(it)!!, calorieScaleMultiplier = 10)!!
        }
        val total = QoreCommandFrames.parseTodayTotal(
            QoreCommandFrames.hexToBytesOrNull("4800072400000000dd6800047f002e69")!!
        )!!
        assertEquals(1828, fullSlots.sumOf { it.steps })
        assertEquals(1828, total.steps)
        assertEquals(1151, fullSlots.sumOf { it.distanceMeters })
        assertEquals(1151, total.distanceMeters)
        assertEquals(56_680, fullSlots.sumOf { it.caloriesCal })
        assertEquals(56_680, total.caloriesCal)

        // 0x15 Heart Rate log (5-min intervals; includes 19:40 -> 99 bpm)
        val hrAssembler = QoreHeartRateLogAssembler()
        val hrHex = listOf(
            "15001805000000000000000000000032",
            "15015419306b5c000000640000004b29",
            "150200000042000000410000004b00e5",
            "150300005d0000006c0000005d00003e",
            "1504005b0000006c0000004300000023",
            "150572000000490000006f0000004286",
            "15060000006e0000006f0000005f0057",
            "150700005d0000005d0000005e000034",
            "150800690000005f0000006000000045",
            "1509720000005f000000550000005ca0",
            "150a0000005800000000000000000077",
            "150b0000000000000000000000000020",
            "150c0000000000000000000000000021",
            "150d0000000000000000000000000022",
            "150e0000000000000000000000000023",
            "150f0000000000000000000000000024",
            "15100000000000000000000000000025",
            "15110000000000000000000000000026",
            "15120000000000000000000000000027",
            "1513000000000000630000000000008b",
            "15140000000000000000000000000029",
            "1515000000000000000000000000002a",
            "1516000000000000000000000000002b",
            "1517000000000000000000000000002c"
        )
        var hrBatch: QoreHeartRateLogBatch? = null
        hrHex.forEach { hrBatch = hrAssembler.acceptBatch(QoreCommandFrames.hexToBytesOrNull(it)!!) ?: hrBatch }
        assertEquals("2026-12-26", QoreCommandFrames.localEpochDateIso(hrBatch!!.localEpochSeconds))
        assertEquals(31, hrBatch?.samplesByFiveMinSlot?.size)
        assertEquals(92, hrBatch?.samplesByFiveMinSlot?.get(0))
        assertEquals(99, hrBatch?.samplesByFiveMinSlot?.get(236))

        // Real yesterday 0x15 burst from snoop (routes to 2026-12-25 + verifies bytes[0..5] checksum quirk)
        hrAssembler.reset()
        var yHrBatch: QoreHeartRateLogBatch? = null
        listOf(
            "15001805000000000000000000000032",
            "15012eb22d6b0000000000000000008e",
            "1514000000000000000000520000007b",
            "1515560000005a00000049000000587b",
            "15160000005d00000072000000660060",
            "15170000640000000000000000000090"
        ).forEach { yHrBatch = hrAssembler.acceptBatch(QoreCommandFrames.hexToBytesOrNull(it)!!) ?: yHrBatch }
        assertEquals("2026-12-25", QoreCommandFrames.localEpochDateIso(yHrBatch!!.localEpochSeconds))
        assertEquals(9, yHrBatch?.samplesByFiveMinSlot?.size)
        assertEquals(82, yHrBatch?.samplesByFiveMinSlot?.get(252))
        assertEquals(100, yHrBatch?.samplesByFiveMinSlot?.get(284))

        // 0x37 Stress (30-min intervals; dayOffset=0 -> today, includes 19:30 -> 41)
        val stressAsm = QoreHalfHourSeriesAssembler(QoreCommandFrames.CMD_STRESS_LOG)
        var stressBatch: QoreHalfHourSeriesBatch? = null
        listOf(
            "3700051e00000000000000000000005a",
            "3701003d41243f2f3330412a19251e72",
            "370226302529213c2f2d000000000096",
            "3703000000000000000000000000003a",
            "37040029000000000000000000000064"
        ).forEach { stressBatch = stressAsm.acceptBatch(QoreCommandFrames.hexToBytesOrNull(it)!!) ?: stressBatch }
        assertEquals(0, stressBatch?.dayOffset)
        assertEquals(21, stressBatch?.valuesByHalfHourSlot?.size)
        assertEquals(61, stressBatch?.valuesByHalfHourSlot?.get(0))
        assertEquals(41, stressBatch?.valuesByHalfHourSlot?.get(39))

        // Real yesterday 0x37 Stress burst from snoop (dayOffset=1 -> 2026-12-25)
        stressAsm.reset()
        var yStressBatch: QoreHalfHourSeriesBatch? = null
        listOf(
            "3700051e00000000000000000000005a",
            "37010100000000000000000000000039",
            "37020000000000000000000000000039",
            "3703000000000000000000000000003a",
            "3704000000001e1e1f2521300000000c"
        ).forEach { yStressBatch = stressAsm.acceptBatch(QoreCommandFrames.hexToBytesOrNull(it)!!) ?: yStressBatch }
        assertEquals(1, yStressBatch?.dayOffset)
        assertEquals("2026-12-25", QoreCommandFrames.offsetDateIso("2026-12-26", yStressBatch!!.dayOffset))
        assertEquals(listOf(30, 30, 31, 37, 33, 48), yStressBatch?.valuesByHalfHourSlot?.values?.toList())

        // 0x39 HRV (30-min intervals; dayOffset=0 -> 35..50 ms)
        val hrvAsm = QoreHalfHourSeriesAssembler(QoreCommandFrames.CMD_HRV_LOG)
        var hrvBatch: QoreHalfHourSeriesBatch? = null
        listOf(
            "3900051e00000000000000000000005c",
            "3901002d002400270030002300310036",
            "39022e002b002d0032000000000000f3",
            "3903000000000000000000000000003c",
            "3904000000000000000000000000003d"
        ).forEach { hrvBatch = hrvAsm.acceptBatch(QoreCommandFrames.hexToBytesOrNull(it)!!) ?: hrvBatch }
        assertEquals(0, hrvBatch?.dayOffset)
        assertEquals(10, hrvBatch?.valuesByHalfHourSlot?.size)
        assertEquals(45, hrvBatch?.valuesByHalfHourSlot?.get(0))
        assertEquals(50, hrvBatch?.valuesByHalfHourSlot?.get(18))

        // Real yesterday 0x39 HRV burst from snoop (dayOffset=1 -> 32, 40, 40 ms)
        hrvAsm.reset()
        var yHrvBatch: QoreHalfHourSeriesBatch? = null
        listOf(
            "3900051e00000000000000000000005c",
            "3901010000000000000000000000003b",
            "3902000000000000000000000000003b",
            "3903000000000000000000000000003c",
            "390400000000200028002800000000ad"
        ).forEach { yHrvBatch = hrvAsm.acceptBatch(QoreCommandFrames.hexToBytesOrNull(it)!!) ?: yHrvBatch }
        assertEquals(1, yHrvBatch?.dayOffset)
        assertEquals(listOf(32, 40, 40), yHrvBatch?.valuesByHalfHourSlot?.values?.toList())

        // 0xBC 0x2A SpO2 Big Data response (live 2*49=98B capture: daysAgo=1 & daysAgo=0)
        val spo2Frame = QoreCommandFrames.parseBigDataFrame(
            QoreCommandFrames.hexToBytesOrNull(
                "bc2a62001e260100000000000000000000000000000000000000000000000000000000000000000000000000000000000063636363616100616163636262606063636262616162626363636300000000000000000000000000000000000063630000000000000000"
            )!!
        )!!
        assertTrue(spo2Frame.crcValid)
        val spo2ByDay = QoreCommandFrames.parseSpo2ByDaysAgo(spo2Frame.payload)
        assertEquals(listOf(99, 99, 97), spo2ByDay[1]) // yesterday 21:00..23:00
        assertEquals(11, spo2ByDay[0]?.size)            // today 00:00..09:00 (10) & 19:00 (1)
        assertEquals(96, spo2ByDay[0]?.minOrNull())
        assertEquals(99, spo2ByDay[0]?.maxOrNull())
        assertTrue(QoreCommandFrames.parseSpo2ByDaysAgo(byteArrayOf(0x00)).isEmpty())

        // Live 3*49=147B capture from 2026-12-27 02:32 (daysAgo=2, 1, 0 strictly isolated)
        val spo2Payload147 = QoreCommandFrames.hexToBytesOrNull(
            "02000000000000000000000000000000000000000000000000000000000000000000000000000000000000636363636161" +
                "01616163636262606063636262616162626363636300000000000000000000000000000000000063636363636360606262" +
                "00606063636363000000000000000000000000000000000000000000000000000000000000000000000000000000000000"
        )!!
        val parsed147 = QoreCommandFrames.parseSpo2ByDaysAgo(spo2Payload147)
        assertEquals(setOf(0, 1, 2), parsed147.keys)
        assertEquals(listOf(99, 99, 97), parsed147[2])
        assertEquals(15, parsed147[1]?.size)
        assertEquals(listOf(96, 99, 99), parsed147[0])

        // Regression: stray packet without header or pktIdx >= expectedPackets must be rejected
        val freshHr = QoreHeartRateLogAssembler()
        assertNull(freshHr.acceptBatch(QoreCommandFrames.hexToBytesOrNull("15015419306b5c000000640000004b29")!!))
        assertNull(freshHr.acceptBatch(QoreCommandFrames.hexToBytesOrNull("1517000000000000000000000000002c")!!))
        assertNull(freshHr.acceptBatch(QoreCommandFrames.hexToBytesOrNull("1500020500000000000000000000001c")!!))
        assertNull(freshHr.acceptBatch(QoreCommandFrames.hexToBytesOrNull("150200000042000000410000004b00e5")!!)) // >= 2

        val freshStress = QoreHalfHourSeriesAssembler(QoreCommandFrames.CMD_STRESS_LOG)
        assertNull(freshStress.acceptBatch(QoreCommandFrames.hexToBytesOrNull("3701003d41243f2f3330412a19251e72")!!))
        assertNull(freshStress.acceptBatch(QoreCommandFrames.hexToBytesOrNull("37040029000000000000000000000064")!!))
        // 0xFF resets state cleanly
        assertNull(freshStress.acceptBatch(QoreCommandFrames.hexToBytesOrNull("3700051e00000000000000000000005a")!!))
        assertNull(freshStress.acceptBatch(QoreCommandFrames.hexToBytesOrNull("37ff0000000000000000000000000036")!!))
        assertNull(freshStress.acceptBatch(QoreCommandFrames.hexToBytesOrNull("37040029000000000000000000000064")!!))
        // Missing pkt 0x01 (no dayOffset) must not emit
        assertNull(freshStress.acceptBatch(QoreCommandFrames.hexToBytesOrNull("3700051e00000000000000000000005a")!!))
        assertNull(freshStress.acceptBatch(QoreCommandFrames.hexToBytesOrNull("37040029000000000000000000000064")!!))
    }

    @Test
    fun bc27SleepBigDataParserDecodesStagesSkipsPaddingAndHandlesEmpty() {
        // Real empty payload from PBL Qore_4A07 (`bc270100bf4000`)
        assertTrue(QoreCommandFrames.parseSleepBigDataPayload(byteArrayOf(0x00)).isEmpty())

        // Single night with negative start (-60 = 23:00), end (420 = 07:00), all 4 stages + ignored codes
        val singleNight = byteArrayOf(
            0x01,       // sleepDays = 1
            0x00, 0x10, // daysAgo = 0, curDayBytes = 16 (4 + 6*2)
            0xC4.toByte(), 0xFF.toByte(), // sleepStartMin = -60
            0xA4.toByte(), 0x01,          // sleepEndMin = 420
            0x02, 0x3C, // LIGHT 60m
            0x03, 0x5A, // DEEP 90m
            0x04, 0x2D, // REM 45m
            0x05, 0x0F, // AWAKE 15m
            0x00, 0x0A, // NODATA (ignored)
            0x01, 0x05  // ERROR (ignored)
        )
        val parsedSingle = QoreCommandFrames.parseSleepBigDataPayload(singleNight)
        assertEquals(1, parsedSingle.size)
        assertEquals(0, parsedSingle[0].daysAgo)
        assertEquals(-60, parsedSingle[0].sleepStartMin)
        assertEquals(420, parsedSingle[0].sleepEndMin)
        assertEquals(
            listOf(
                QoreSleepStageBlock(QoreSleepStageKind.LIGHT, 60),
                QoreSleepStageBlock(QoreSleepStageKind.DEEP, 90),
                QoreSleepStageBlock(QoreSleepStageKind.REM, 45),
                QoreSleepStageBlock(QoreSleepStageKind.AWAKE, 15)
            ),
            parsedSingle[0].stages
        )

        // Multi-night with empty padding record (`curDayBytes = 4`, no stages) must skip phantom night
        val withPadding = byteArrayOf(
            0x02,       // sleepDays = 2
            0x00, 0x04, 0x00, 0x00, 0x00, 0x00, // phantom empty record
            0x01, 0x08, // daysAgo = 1, curDayBytes = 8 (4 + 2*2)
            0x64, 0x05, // sleepStartMin = 1380 (unsigned 23:00 wrap)
            0xA4.toByte(), 0x01, // sleepEndMin = 420 (07:00)
            0x02, 0x78, // LIGHT 120m
            0x03, 0x3C  // DEEP 60m
        )
        val parsedPadded = QoreCommandFrames.parseSleepBigDataPayload(withPadding)
        assertEquals(1, parsedPadded.size)
        assertEquals(1, parsedPadded[0].daysAgo)
        assertEquals(1380, parsedPadded[0].sleepStartMin)
        assertEquals(2, parsedPadded[0].stages.size)

        // Real empty BC 3E nap reply (`bc3e0100bf4000`) & live 2026-12-27 BC 3E nap capture (`0100084d03960302270222`)
        val napFrame = QoreCommandFrames.parseBigDataFrame(QoreCommandFrames.hexToBytesOrNull("bc3e0100bf4000")!!)!!
        assertEquals(QoreCommandFrames.BIG_DATA_ID_NAP, napFrame.dataId)
        assertTrue(napFrame.crcValid)
        assertTrue(QoreCommandFrames.parseSleepBigDataPayload(napFrame.payload).isEmpty())

        val liveNapPayload = QoreCommandFrames.hexToBytesOrNull("0100084d03960302270222")!!
        val liveNaps = QoreCommandFrames.parseSleepBigDataPayload(liveNapPayload)
        assertEquals(1, liveNaps.size)
        assertEquals(0, liveNaps[0].daysAgo)
        assertEquals(845, liveNaps[0].sleepStartMin) // 14:05
        assertEquals(918, liveNaps[0].sleepEndMin)   // 15:18
        assertEquals(
            listOf(
                QoreSleepStageBlock(QoreSleepStageKind.LIGHT, 39),
                QoreSleepStageBlock(QoreSleepStageKind.LIGHT, 34)
            ),
            liveNaps[0].stages
        )

        val evtFrame = QoreCommandFrames.buildFrame16(QoreCommandFrames.CMD_DEVICE_EVENT, byteArrayOf(0x2C, 0x01))
        val parsedEvt = QoreCommandFrames.parseDeviceEvent(evtFrame)
        assertEquals(0x2C, parsedEvt?.eventCode)
        assertEquals(0x01, parsedEvt?.value)
    }
}
