import Foundation

enum WearableCapability: String, CaseIterable, Identifiable, Sendable {
    case battery
    case heartRate
    case hrv
    case spo2
    case running
    case cycling
    case fullSync

    var id: String { rawValue }

    var label: String {
        switch self {
        case .battery: return "Battery"
        case .heartRate: return "Heart Rate"
        case .hrv: return "HRV"
        case .spo2: return "Blood Oxygen"
        case .running: return "Running"
        case .cycling: return "Cycling"
        case .fullSync: return "Full Sync"
        }
    }

    var sfSymbol: String {
        switch self {
        case .battery: return "battery.75percent"
        case .heartRate: return "heart.fill"
        case .hrv: return "waveform.path.ecg"
        case .spo2: return "drop.fill"
        case .running: return "figure.run"
        case .cycling: return "figure.outdoor.cycle"
        case .fullSync: return "arrow.triangle.2.circlepath"
        }
    }
}

struct LiveFitnessTelemetry: Equatable, Sendable {
    var sourceProtocol: String?
    var lastHrBpm: Int?
    var lastHrEpochMs: Int64?
    var sensorContact: Bool?
    var lastHrvRmssdMs: Int?
    var lastSpo2Percent: Int?
    var lastSpo2EpochMs: Int64?
    var runningSpeedMps: Double?
    var runningCadenceSpm: Int?
    var cyclingCadenceRpm: Int?
}

enum StandardSigParsers {
    static let svcBattery = "0000180f-0000-1000-8000-00805f9b34fb"
    static let svcHeartRate = "0000180d-0000-1000-8000-00805f9b34fb"
    static let svcRunningSC = "00001814-0000-1000-8000-00805f9b34fb"
    static let svcCyclingSC = "00001816-0000-1000-8000-00805f9b34fb"
    static let svcPulseOx = "00001822-0000-1000-8000-00805f9b34fb"
    static let svcDeviceInfo = "0000180a-0000-1000-8000-00805f9b34fb"

    static let chrBatteryLevel = "00002a19-0000-1000-8000-00805f9b34fb"
    static let chrHeartRateMeas = "00002a37-0000-1000-8000-00805f9b34fb"
    static let chrRscMeas = "00002a53-0000-1000-8000-00805f9b34fb"
    static let chrCscMeas = "00002a5b-0000-1000-8000-00805f9b34fb"
    static let chrPlxSpotCheck = "00002a5e-0000-1000-8000-00805f9b34fb"
    static let chrPlxContinuous = "00002a5f-0000-1000-8000-00805f9b34fb"
    static let chrModelNumber = "00002a24-0000-1000-8000-00805f9b34fb"
    static let chrFirmwareRev = "00002a26-0000-1000-8000-00805f9b34fb"
    static let chrHardwareRev = "00002a27-0000-1000-8000-00805f9b34fb"

    static func parseBatteryLevel(_ data: Data) -> QoreBatteryReading? {
        guard let first = data.first else { return nil }
        let pct = Int(first)
        guard (0...100).contains(pct) else { return nil }
        return QoreBatteryReading(percent: pct, isCharging: false)
    }

    static func parseHeartRateMeasurement(_ data: Data) -> (bpm: Int, contact: Bool?, rrMs: [Int])? {
        let b = [UInt8](data)
        guard b.count >= 2 else { return nil }
        let flags = Int(b[0])
        let is16Bit = (flags & 0x01) != 0
        let contactBits = (flags & 0x06) >> 1
        let contact: Bool? = contactBits == 0x02 ? false : (contactBits == 0x03 ? true : nil)
        let energyPresent = (flags & 0x08) != 0
        let rrPresent = (flags & 0x10) != 0

        var idx = 1
        let bpm: Int
        if is16Bit {
            guard b.count >= idx + 2 else { return nil }
            bpm = Int(b[idx]) | (Int(b[idx + 1]) << 8)
            idx += 2
        } else {
            bpm = Int(b[idx])
            idx += 1
        }
        guard (25...260).contains(bpm) else { return nil }
        if energyPresent && b.count >= idx + 2 { idx += 2 }

        var rrMs: [Int] = []
        if rrPresent {
            while b.count >= idx + 2 {
                let raw = Int(b[idx]) | (Int(b[idx + 1]) << 8)
                idx += 2
                let ms = Int((Double(raw) * 1000.0 / 1024.0).rounded())
                if (300...2000).contains(ms) { rrMs.append(ms) }
            }
        }
        return (bpm, contact, rrMs)
    }

    static func parsePlxMeasurement(_ data: Data) -> (spo2: Int, pulseBpm: Int?)? {
        let b = [UInt8](data)
        guard b.count >= 5, let spo2Raw = decodeSfloat(b, 1) else { return nil }
        let spo2 = Int(spo2Raw.rounded())
        guard (70...100).contains(spo2) else { return nil }
        let pr = decodeSfloat(b, 3).map { Int($0.rounded()) }.flatMap { (25...260).contains($0) ? $0 : nil }
        return (spo2, pr)
    }

    static func parseRscMeasurement(_ data: Data) -> (speedMps: Double, cadenceSpm: Int)? {
        let b = [UInt8](data)
        guard b.count >= 4 else { return nil }
        let speed = Double(Int(b[1]) | (Int(b[2]) << 8)) / 256.0
        return (speed, Int(b[3]))
    }

    static func decodeSfloat(_ b: [UInt8], _ offset: Int) -> Double? {
        let raw = Int(b[offset]) | (Int(b[offset + 1]) << 8)
        if [0x07FF, 0x0800, 0x07FE, 0x0802, 0x0801].contains(raw) { return nil }
        let rawMant = raw & 0x0FFF
        let mant = rawMant >= 0x0800 ? rawMant - 0x1000 : rawMant
        let rawExp = (raw >> 12) & 0x0F
        let exp = rawExp >= 0x08 ? rawExp - 0x10 : rawExp
        return Double(mant) * pow(10.0, Double(exp))
    }

    static func computeRmssdMs(_ rrIntervalsMs: [Int]) -> Int? {
        guard rrIntervalsMs.count >= 4 else { return nil }
        var sumSq = 0.0
        var count = 0
        for i in 0..<(rrIntervalsMs.count - 1) {
            let diff = Double(rrIntervalsMs[i + 1] - rrIntervalsMs[i])
            sumSq += diff * diff
            count += 1
        }
        guard count > 0 else { return nil }
        let rmssd = Int(sqrt(sumSq / Double(count)).rounded())
        return (5...300).contains(rmssd) ? rmssd : nil
    }

    static func capabilities(for serviceUuids: Set<String>) -> Set<WearableCapability> {
        let lower = Set(serviceUuids.map { $0.lowercased() })
        var caps = Set<WearableCapability>()
        if lower.contains(QoreCommandFrames.commandServiceUUID) {
            caps.formUnion([.fullSync, .battery, .heartRate, .hrv])
        }
        if lower.contains(QoreCommandFrames.bigDataServiceUUID) {
            caps.insert(.spo2)
        }
        if lower.contains(svcBattery) { caps.insert(.battery) }
        if lower.contains(svcHeartRate) { caps.insert(.heartRate) }
        if lower.contains(svcPulseOx) { caps.insert(.spo2) }
        if lower.contains(svcRunningSC) { caps.insert(.running) }
        if lower.contains(svcCyclingSC) { caps.insert(.cycling) }
        return caps
    }
}
