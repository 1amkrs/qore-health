import Foundation

enum BleConnectionState: String, Sendable {
    case disconnected
    case scanning
    case connecting
    case discoveringServices
    case connected
    case reconnecting
    case error

    var label: String {
        switch self {
        case .disconnected: return "Not Connected"
        case .scanning: return "Scanning…"
        case .connecting: return "Connecting…"
        case .discoveringServices: return "Reading…"
        case .connected: return "Connected"
        case .reconnecting: return "Reconnecting…"
        case .error: return "Error"
        }
    }
}

struct BleScanResult: Identifiable, Equatable, Sendable {
    let id: String // CBPeripheral UUID string
    let name: String?
    let rssi: Int
    let serviceUuids: [String]
    let lastSeenEpochMs: Int64
    let isConnectable: Bool
}

struct QoreBatteryReading: Equatable, Sendable {
    let percent: Int
    let isCharging: Bool
}

enum RealTimeReadingType: Int, CaseIterable, Sendable {
    case heartRate = 0x01
    case spo2 = 0x03

    var label: String {
        switch self {
        case .heartRate: return "Heart Rate"
        case .spo2: return "SpO₂"
        }
    }
}

struct RealTimeMeasurement: Equatable, Sendable {
    let type: RealTimeReadingType
    let errorCode: Int
    let value: Int

    var isValidValue: Bool {
        guard errorCode == 0 else { return false }
        switch type {
        case .heartRate: return (30...240).contains(value)
        case .spo2: return (70...100).contains(value)
        }
    }
}

struct LiveSensorStatus: Equatable, Sendable {
    var activeType: RealTimeReadingType?
    var lastHrBpm: Int?
    var lastHrEpochMs: Int64?
    var lastSpo2Percent: Int?
    var lastSpo2EpochMs: Int64?
    var lastErrorCode: Int?
    var statusMessage: String?
}

struct QoreActivitySlot: Equatable, Sendable {
    let year: Int
    let month: Int
    let day: Int
    let slotIndex: Int // 0..95 (15-min intervals)
    let packetIndex: Int
    let totalPackets: Int
    let caloriesCal: Int
    let steps: Int
    let distanceMeters: Int

    var hour: Int { min(23, max(0, slotIndex / 4)) }
    var dateIso: String { String(format: "%04d-%02d-%02d", year, month, day) }
    var dedupKey: String { String(format: "%04d-%02d-%02d#%02d", year, month, day, slotIndex) }
}

struct BigDataFrame: Equatable, Sendable {
    let magic: Int
    let dataId: Int
    let dataLen: Int
    let crc16: Int
    let payload: Data
    let crcValid: Bool
}

enum QoreSleepStageKind: Sendable {
    case light, deep, rem, awake
}

struct QoreSleepStageBlock: Equatable, Sendable {
    let stage: QoreSleepStageKind
    let durationMinutes: Int
}

struct QoreSleepNight: Equatable, Sendable {
    let daysAgo: Int
    let sleepStartMin: Int
    let sleepEndMin: Int
    let stages: [QoreSleepStageBlock]
}

struct QoreTodayTotal: Equatable, Sendable {
    let steps: Int
    let caloriesCal: Int
    let distanceMeters: Int
}

struct QoreHeartRateLogBatch: Equatable, Sendable {
    let localEpochSeconds: Int64
    let samplesByFiveMinSlot: [Int: Int]
}

struct QoreHalfHourSeriesBatch: Equatable, Sendable {
    let dayOffset: Int
    let valuesByHalfHourSlot: [Int: Int]
}

// MARK: - Verified Oudmon / QRing / Pebble Qore PFB94 Command Frames

enum QoreCommandFrames {
    static let commandServiceUUID = "6e40fff0-b5a3-f393-e0a9-e50e24dcca9e"
    static let commandWriteCharUUID = "6e400002-b5a3-f393-e0a9-e50e24dcca9e"
    static let commandNotifyCharUUID = "6e400003-b5a3-f393-e0a9-e50e24dcca9e"
    static let bigDataServiceUUID = "de5bf728-d711-4e47-af26-65e3012a5dc7"
    static let bigDataWriteCharUUID = "de5bf72a-d711-4e47-af26-65e3012a5dc7"
    static let bigDataNotifyCharUUID = "de5bf729-d711-4e47-af26-65e3012a5dc7"

    static let cmdBatteryOrState = 0x03
    static let cmdHrLog = 0x15
    static let cmdStressLog = 0x37
    static let cmdHrvLog = 0x39
    static let cmdActivityDay = 0x43
    static let cmdTodayTotal = 0x48
    static let cmdStartRealTime = 0x69
    static let cmdStopRealTime = 0x6A
    static let cmdDeviceEvent = 0x73

    static let bigDataMagic = 0xBC
    static let bigDataIdSleep = 0x27
    static let bigDataIdSpo2 = 0x2A
    static let bigDataIdNap = 0x3E

    private static let spo2DayRecordBytes = 49

    static func buildFrame16(commandId: Int, payload: [UInt8] = []) -> Data {
        var bytes = [UInt8](repeating: 0, count: 16)
        bytes[0] = UInt8(commandId & 0xFF)
        for i in 0..<min(14, payload.count) {
            bytes[1 + i] = payload[i]
        }
        bytes[15] = computeChecksum(bytes)
        return Data(bytes)
    }

    /// Checksum verified on real PFB94 hardware: sum(bytes[0..14]) & 0xFF.
    static func computeChecksum(_ frame16: [UInt8]) -> UInt8 {
        var sum = 0
        for i in 0..<min(15, frame16.count) {
            sum += Int(frame16[i])
        }
        return UInt8(sum & 0xFF)
    }

    static func verifyFrame16(_ data: Data) -> Bool {
        guard data.count == 16 else { return false }
        let bytes = [UInt8](data)
        return computeChecksum(bytes) == bytes[15]
    }

    static func buildBatteryRequest() -> Data {
        buildFrame16(commandId: cmdBatteryOrState)
    }

    static func buildTodayTotalRequest() -> Data {
        buildFrame16(commandId: cmdTodayTotal)
    }

    static func buildActivityDayRequest(dayOffset: Int) -> Data {
        buildFrame16(commandId: cmdActivityDay, payload: [UInt8(dayOffset & 0xFF), 0x0F, 0x00, 0x5F, 0x01])
    }

    static func buildHeartRateLogRequest(localEpochSeconds: Int64) -> Data {
        buildFrame16(commandId: cmdHrLog, payload: [
            UInt8(localEpochSeconds & 0xFF),
            UInt8((localEpochSeconds >> 8) & 0xFF),
            UInt8((localEpochSeconds >> 16) & 0xFF),
            UInt8((localEpochSeconds >> 24) & 0xFF)
        ])
    }

    static func buildStressLogRequest(dayOffset: Int = 0) -> Data {
        buildFrame16(commandId: cmdStressLog, payload: [UInt8(dayOffset & 0xFF)])
    }

    static func buildHrvLogRequest(dayOffset: Int = 0) -> Data {
        buildFrame16(commandId: cmdHrvLog, payload: [UInt8(dayOffset & 0xFF)])
    }

    static func buildStartRealTime(_ type: RealTimeReadingType) -> Data {
        buildFrame16(commandId: cmdStartRealTime, payload: [UInt8(type.rawValue), 0x01])
    }

    static func buildStopRealTime(_ type: RealTimeReadingType) -> Data {
        buildFrame16(commandId: cmdStopRealTime, payload: [UInt8(type.rawValue), 0x00])
    }

    static func buildBigDataRequestWithPayload(dataId: Int, payload: [UInt8]) -> Data {
        let len = payload.count
        let crc = crc16Modbus(payload)
        var out: [UInt8] = [
            UInt8(bigDataMagic),
            UInt8(dataId & 0xFF),
            UInt8(len & 0xFF),
            UInt8((len >> 8) & 0xFF),
            UInt8(crc & 0xFF),
            UInt8((crc >> 8) & 0xFF)
        ]
        out.append(contentsOf: payload)
        return Data(out)
    }

    static func buildSleepRequest(dayOffsetOrAll: Int = 0xFF) -> Data {
        buildBigDataRequestWithPayload(dataId: bigDataIdSleep, payload: [UInt8(dayOffsetOrAll & 0xFF), 0x01])
    }

    static func buildSpo2HistoryRequest() -> Data {
        buildBigDataRequestWithPayload(dataId: bigDataIdSpo2, payload: [0xFF])
    }

    static func crc16Modbus(_ bytes: [UInt8]) -> Int {
        var crc = 0xFFFF
        for b in bytes {
            crc ^= Int(b)
            for _ in 0..<8 {
                crc = (crc & 1) != 0 ? (crc >> 1) ^ 0xA001 : (crc >> 1)
            }
        }
        return crc & 0xFFFF
    }

    static func parseBatteryResponse(_ data: Data) -> QoreBatteryReading? {
        guard verifyFrame16(data) else { return nil }
        let b = [UInt8](data)
        guard Int(b[0]) == cmdBatteryOrState, (0...100).contains(Int(b[1])) else { return nil }
        return QoreBatteryReading(percent: Int(b[1]), isCharging: b[2] != 0)
    }

    static func parseTodayTotal(_ data: Data) -> QoreTodayTotal? {
        guard verifyFrame16(data) else { return nil }
        let b = [UInt8](data)
        guard Int(b[0]) == cmdTodayTotal else { return nil }
        let steps = uint16Be(b, 2)
        let cal = uint24Be(b, 7)
        let dist = uint24Be(b, 10)
        return QoreTodayTotal(steps: steps, caloriesCal: cal, distanceMeters: dist)
    }

    static func parseActivityHeaderCount(_ data: Data) -> Int? {
        guard verifyFrame16(data) else { return nil }
        let b = [UInt8](data)
        guard Int(b[0]) == cmdActivityDay, b[1] == 0xF0 else { return nil }
        return Int(b[2])
    }

    static func isActivityNoDataResponse(_ data: Data) -> Bool {
        guard verifyFrame16(data) else { return false }
        let b = [UInt8](data)
        return Int(b[0]) == cmdActivityDay && b[1] == 0xFF
    }

    static func parseActivitySlot(_ data: Data, calorieScaleMultiplier: Int = 10) -> QoreActivitySlot? {
        guard verifyFrame16(data) else { return nil }
        let b = [UInt8](data)
        guard Int(b[0]) == cmdActivityDay, b[1] != 0xF0, b[1] != 0xFF else { return nil }
        guard let yy = bcdToInt(b[1]), let mm = bcdToInt(b[2]), let dd = bcdToInt(b[3]),
              (1...12).contains(mm), (1...31).contains(dd) else { return nil }
        let slot = Int(b[4])
        guard (0...95).contains(slot) else { return nil }
        return QoreActivitySlot(
            year: 2000 + yy, month: mm, day: dd,
            slotIndex: slot, packetIndex: Int(b[5]), totalPackets: Int(b[6]),
            caloriesCal: uint16Le(b, 7) * calorieScaleMultiplier,
            steps: uint16Le(b, 9),
            distanceMeters: uint16Le(b, 11)
        )
    }

    static func parseRealTimeResponse(_ data: Data) -> RealTimeMeasurement? {
        guard verifyFrame16(data) else { return nil }
        let b = [UInt8](data)
        guard Int(b[0]) == cmdStartRealTime, let type = RealTimeReadingType(rawValue: Int(b[1])) else { return nil }
        return RealTimeMeasurement(type: type, errorCode: Int(b[2]), value: Int(b[3]))
    }

    static func parseBigDataFrame(_ data: Data) -> BigDataFrame? {
        guard data.count >= 6 else { return nil }
        let b = [UInt8](data)
        guard Int(b[0]) == bigDataMagic else { return nil }
        let dataLen = uint16Le(b, 2)
        guard b.count == 6 + dataLen else { return nil }
        let crc16 = uint16Le(b, 4)
        let payloadBytes = Array(b[6..<(6 + dataLen)])
        let valid = crc16 == crc16Modbus(payloadBytes)
        return BigDataFrame(magic: Int(b[0]), dataId: Int(b[1]), dataLen: dataLen, crc16: crc16, payload: Data(payloadBytes), crcValid: valid)
    }

    static func parseSleepBigDataPayload(_ payload: Data) -> [QoreSleepNight] {
        let b = [UInt8](payload)
        guard !b.isEmpty else { return [] }
        let sleepDays = Int(b[0])
        guard sleepDays > 0 else { return [] }

        var nights: [QoreSleepNight] = []
        var p = 1
        var seen = 0
        while seen < sleepDays && p + 6 <= b.count {
            let daysAgo = Int(b[p])
            let curDayBytes = Int(b[p + 1])
            let recordEnd = min(b.count, p + 2 + curDayBytes)
            let startMin = int16Le(b, p + 2)
            let endMin = int16Le(b, p + 4)
            var stages: [QoreSleepStageBlock] = []
            var q = p + 6
            while q + 1 < recordEnd && q + 1 < b.count {
                let kind: QoreSleepStageKind? = {
                    switch Int(b[q]) {
                    case 2: return .light
                    case 3: return .deep
                    case 4: return .rem
                    case 5: return .awake
                    default: return nil
                    }
                }()
                let dur = Int(b[q + 1])
                if let kind, dur > 0 {
                    stages.append(QoreSleepStageBlock(stage: kind, durationMinutes: dur))
                }
                q += 2
            }
            let totalMin = stages.reduce(0) { $0 + $1.durationMinutes }
            if !stages.isEmpty && (0...30).contains(daysAgo) && (1...1440).contains(totalMin) {
                nights.append(QoreSleepNight(daysAgo: daysAgo, sleepStartMin: startMin, sleepEndMin: endMin, stages: stages))
            }
            p = recordEnd > p + 2 ? recordEnd : p + 6
            seen += 1
        }
        return nights
    }

    static func parseSpo2ByDaysAgo(_ payload: Data) -> [Int: [Int]] {
        let b = [UInt8](payload)
        guard b.count >= spo2DayRecordBytes else { return [:] }
        var result: [Int: [Int]] = [:]
        var p = 0
        while p + spo2DayRecordBytes <= b.count {
            let daysAgo = Int(b[p])
            if (0...30).contains(daysAgo) {
                var vals: [Int] = []
                for hour in 0..<24 {
                    let hi = Int(b[p + 1 + hour * 2])
                    let lo = Int(b[p + 2 + hour * 2])
                    let reading: Int?
                    if (70...100).contains(hi) && (70...100).contains(lo) {
                        reading = Int((Double(hi + lo) / 2.0).rounded())
                    } else if (70...100).contains(hi) {
                        reading = hi
                    } else if (70...100).contains(lo) {
                        reading = lo
                    } else {
                        reading = nil
                    }
                    if let reading { vals.append(reading) }
                }
                if !vals.isEmpty { result[daysAgo] = vals }
            }
            p += spo2DayRecordBytes
        }
        return result
    }

    // MARK: - Byte Helpers
    private static func uint16Le(_ b: [UInt8], _ o: Int) -> Int { Int(b[o]) | (Int(b[o + 1]) << 8) }
    private static func int16Le(_ b: [UInt8], _ o: Int) -> Int {
        let v = uint16Le(b, o)
        return v >= 0x8000 ? v - 0x10000 : v
    }
    private static func uint16Be(_ b: [UInt8], _ o: Int) -> Int { (Int(b[o]) << 8) | Int(b[o + 1]) }
    private static func uint24Be(_ b: [UInt8], _ o: Int) -> Int { (Int(b[o]) << 16) | (Int(b[o + 1]) << 8) | Int(b[o + 2]) }
    private static func bcdToInt(_ byte: UInt8) -> Int? {
        let hi = Int((byte >> 4) & 0x0F)
        let lo = Int(byte & 0x0F)
        guard hi <= 9 && lo <= 9 else { return nil }
        return hi * 10 + lo
    }
}

// MARK: - Multi-Packet Assemblers

final class QoreHeartRateLogAssembler {
    private var samples: [Int: Int] = [:]
    private var expectedPackets = 0
    private var echoedLocalEpochSec: Int64?

    func reset() {
        samples.removeAll()
        expectedPackets = 0
        echoedLocalEpochSec = nil
    }

    func acceptBatch(_ data: Data) -> QoreHeartRateLogBatch? {
        let b = [UInt8](data)
        guard b.count == 16, Int(b[0]) == QoreCommandFrames.cmdHrLog else { return nil }
        let pktIdx = Int(b[1])
        if pktIdx == 0xFF { reset(); return nil }
        if pktIdx == 0x00 {
            guard QoreCommandFrames.verifyFrame16(data) else { return nil }
            samples.removeAll()
            echoedLocalEpochSec = nil
            expectedPackets = Int(b[2])
            return nil
        }
        if pktIdx == 0x01 {
            guard expectedPackets > 0 else { return nil }
            let fullValid = QoreCommandFrames.verifyFrame16(data)
            let tsOnlySum = b.prefix(6).reduce(0) { $0 + Int($1) } & 0xFF
            let tsOnlyValid = tsOnlySum == Int(b[15])
            guard fullValid || tsOnlyValid else { return nil }
            echoedLocalEpochSec = Int64(b[2]) | (Int64(b[3]) << 8) | (Int64(b[4]) << 16) | (Int64(b[5]) << 24)
            for i in 0..<9 {
                let bpm = Int(b[6 + i])
                if (30...240).contains(bpm) { samples[i] = bpm }
            }
            return nil
        }
        guard expectedPackets > 0, pktIdx < expectedPackets, QoreCommandFrames.verifyFrame16(data) else { return nil }
        let base = 9 + (pktIdx - 2) * 13
        for i in 0..<13 {
            let slot = base + i
            if slot >= 288 { break }
            let bpm = Int(b[2 + i])
            if (30...240).contains(bpm) { samples[slot] = bpm }
        }
        if pktIdx == expectedPackets - 1, let epoch = echoedLocalEpochSec {
            return QoreHeartRateLogBatch(localEpochSeconds: epoch, samplesByFiveMinSlot: samples)
        }
        return nil
    }
}

final class QoreHalfHourSeriesAssembler {
    private let commandId: Int
    private var values: [Int: Int] = [:]
    private var expectedPackets = 0
    private var dayOffset: Int?

    init(commandId: Int) { self.commandId = commandId }

    func reset() {
        values.removeAll()
        expectedPackets = 0
        dayOffset = nil
    }

    func acceptBatch(_ data: Data) -> QoreHalfHourSeriesBatch? {
        let b = [UInt8](data)
        guard b.count == 16, Int(b[0]) == commandId, QoreCommandFrames.verifyFrame16(data) else { return nil }
        let pktIdx = Int(b[1])
        if pktIdx == 0xFF { reset(); return nil }
        if pktIdx == 0x00 {
            values.removeAll(); dayOffset = nil; expectedPackets = Int(b[2]); return nil
        }
        if pktIdx == 0x01 {
            guard expectedPackets > 0 else { return nil }
            dayOffset = Int(b[2])
            for i in 0..<12 {
                let v = Int(b[3 + i])
                if v > 0 { values[i] = v }
            }
            return nil
        }
        guard expectedPackets > 0, pktIdx < expectedPackets else { return nil }
        let base = 12 + (pktIdx - 2) * 13
        for i in 0..<13 {
            let slot = base + i
            if slot >= 48 { break }
            let v = Int(b[2 + i])
            if v > 0 { values[slot] = v }
        }
        if pktIdx == expectedPackets - 1, let offset = dayOffset {
            return QoreHalfHourSeriesBatch(dayOffset: offset, valuesByHalfHourSlot: values)
        }
        return nil
    }
}

final class BigDataFrameAssembler {
    private var buffer: [UInt8] = []
    private let maxPayload = 16_384

    func reset() { buffer.removeAll() }

    func append(_ chunk: Data) -> [BigDataFrame] {
        var completed: [BigDataFrame] = []
        for byte in chunk {
            if buffer.isEmpty && Int(byte) != QoreCommandFrames.bigDataMagic { continue }
            buffer.append(byte)
            if buffer.count >= 6 {
                let len = Int(buffer[2]) | (Int(buffer[3]) << 8)
                if len > maxPayload { buffer.removeAll(); continue }
                let needed = 6 + len
                if buffer.count >= needed {
                    let slice = Data(buffer[0..<needed])
                    buffer.removeFirst(needed)
                    if let frame = QoreCommandFrames.parseBigDataFrame(slice) {
                        completed.append(frame)
                    }
                }
            }
        }
        return completed
    }
}
