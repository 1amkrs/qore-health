import Foundation

enum ScaleStatus: String, Codable, Sendable {
    case idle
    case scanning
    case connecting
    case connected
    case disconnected
    case error

    var label: String {
        switch self {
        case .idle: return "Ready"
        case .scanning: return "Scanning…"
        case .connecting: return "Connecting…"
        case .connected: return "Connected"
        case .disconnected: return "Ready"
        case .error: return "Error"
        }
    }
}

struct SmartScaleReading: Equatable, Sendable {
    let weightKg: Double
    let impedanceOhm: Int?
    let isStabilized: Bool
    let timestampEpochMs: Int64
    let sourceProtocol: String
    let rawHex: String?
}

/// Verified Bluetooth SIG and Dr Trust SSW526-family service/characteristic UUIDs & parsers.
enum SmartScaleUuids {
    static let sigWeightScaleService = "0000181d-0000-1000-8000-00805f9b34fb"
    static let sigWeightMeasurementChar = "00002a9d-0000-1000-8000-00805f9b34fb"
    static let sigBodyCompositionService = "0000181b-0000-1000-8000-00805f9b34fb"
    static let sigBodyCompositionChar = "00002a9c-0000-1000-8000-00805f9b34fb"

    static let drTrustVendorService = "0000ffb0-0000-1000-8000-00805f9b34fb"
    static let drTrustWriteChar = "0000ffb1-0000-1000-8000-00805f9b34fb"
    static let drTrustNotifyChar = "0000ffb2-0000-1000-8000-00805f9b34fb"

    static let drTrustMagic0: UInt8 = 0xAC
    static let drTrustMagic1: UInt8 = 0x27
    static let drTrustTypeWeight: UInt8 = 0xD5
    static let drTrustTypeImpedance: UInt8 = 0xD6

    static func looksLikeSmartScale(name: String?, serviceUuids: [String]) -> Bool {
        let lowerName = (name ?? "").lowercased()
        if lowerName.hasPrefix("ssw526")
            || lowerName.hasPrefix("ssw532")
            || lowerName.contains("dr trust")
            || lowerName.contains("drtrust")
            || lowerName.contains("scale")
            || lowerName.contains("icomon") {
            return true
        }
        return serviceUuids.contains { uuid in
            let l = uuid.lowercased()
            return l == sigWeightScaleService
                || l == sigBodyCompositionService
                || l == drTrustVendorService
                || l.hasPrefix("0000ffb0")
                || l.hasPrefix("0000181d")
                || l.hasPrefix("0000181b")
                || l == "ffb0" || l == "181d" || l == "181b"
        }
    }

    static func hexString(_ data: Data) -> String {
        data.map { String(format: "%02x", $0) }.joined()
    }

    static func dataFromHex(_ hex: String) -> Data? {
        let clean = hex.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: " ", with: "")
        guard !clean.isEmpty, clean.count % 2 == 0 else { return nil }
        var bytes: [UInt8] = []
        bytes.reserveCapacity(clean.count / 2)
        var idx = clean.startIndex
        while idx < clean.endIndex {
            let next = clean.index(idx, offsetBy: 2)
            guard let byte = UInt8(clean[idx..<next], radix: 16) else { return nil }
            bytes.append(byte)
            idx = next
        }
        return Data(bytes)
    }

    /// Official Bluetooth SIG Weight Measurement (`0x2A9D`) parser.
    static func parseSigWeightMeasurement(_ data: Data, timestampEpochMs: Int64) -> SmartScaleReading? {
        let b = [UInt8](data)
        guard b.count >= 3 else { return nil }
        let isImperial = (b[0] & 0x01) != 0
        let rawWeight = Int(b[1]) | (Int(b[2]) << 8)
        guard rawWeight > 0 else { return nil }
        let kg = isImperial ? Double(rawWeight) * 0.01 * 0.45359237 : Double(rawWeight) * 0.005
        guard (2.0...300.0).contains(kg) else { return nil }
        return SmartScaleReading(
            weightKg: kg,
            impedanceOhm: nil,
            isStabilized: true,
            timestampEpochMs: timestampEpochMs,
            sourceProtocol: "Bluetooth Weight Scale (0x2A9D)",
            rawHex: hexString(data)
        )
    }

    /// Verified 20-byte Dr Trust `SSW526` (`0xAC 0x27`) live weight frame (`0xD5`).
    static func parseDrTrustSsw526Frame(_ data: Data, timestampEpochMs: Int64) -> SmartScaleReading? {
        let b = [UInt8](data)
        guard b.count == 20, b[0] == drTrustMagic0, b[1] == drTrustMagic1, b[18] == drTrustTypeWeight else {
            return nil
        }
        var sum = 0
        for i in 2...18 { sum += Int(b[i]) }
        guard (sum & 0x1F) == Int(b[19]) else { return nil }

        let u24 = (Int(b[3]) << 16) | (Int(b[4]) << 8) | Int(b[5])
        let grams18 = u24 & 0x3FFFF
        guard (2_000...300_000).contains(grams18) else { return nil }

        let rawKg = Double(grams18) / 1000.0
        let displayKg = (rawKg * 20.0).rounded() / 20.0
        let hardwareStabilized = (b[2] & 0x80) != 0

        return SmartScaleReading(
            weightKg: displayKg,
            impedanceOhm: nil,
            isStabilized: hardwareStabilized,
            timestampEpochMs: timestampEpochMs,
            sourceProtocol: "Dr Trust SSW526 (0xFFB2)",
            rawHex: hexString(data)
        )
    }

    /// Builds the 20-byte `0xD0` user profile config frame sent to `0xFFB1` so SSW526 runs BIA (`0xD6`).
    static func buildDrTrustSsw526ConfigFrame(
        epochSeconds: Int64,
        heightCm: Int,
        ageYears: Int,
        isMale: Bool,
        initialWeightKg: Double = 70.0,
        targetWeightKg: Double? = nil,
        unitCode: UInt8 = 0
    ) -> Data {
        let h = UInt8(min(240, max(100, heightCm)))
        let a = UInt8(min(100, max(10, ageYears)))
        let g: UInt8 = isMale ? 0x01 : 0x02
        let initW = min(0xFFFF, max(0, Int(ceil(min(250.0, max(20.0, initialWeightKg)) * 100.0))))
        let targetSrc = targetWeightKg ?? initialWeightKg
        let targetW = min(0xFFFF, max(0, Int(ceil(min(250.0, max(20.0, targetSrc)) * 100.0))))

        var frame = [UInt8](repeating: 0, count: 20)
        frame[0] = drTrustMagic0
        frame[1] = drTrustMagic1
        frame[2] = UInt8((epochSeconds >> 24) & 0xFF)
        frame[3] = UInt8((epochSeconds >> 16) & 0xFF)
        frame[4] = UInt8((epochSeconds >> 8) & 0xFF)
        frame[5] = UInt8(epochSeconds & 0xFF)
        frame[6] = 0x04
        frame[7] = unitCode
        frame[8] = 0x01
        frame[9] = h
        frame[10] = UInt8((initW >> 8) & 0xFF)
        frame[11] = UInt8(initW & 0xFF)
        frame[12] = a
        frame[13] = g
        frame[14] = UInt8((targetW >> 8) & 0xFF)
        frame[15] = UInt8(targetW & 0xFF)
        frame[16] = 0x03
        frame[17] = 0x00
        frame[18] = 0xD0

        var sum = 0
        for i in 2...16 { sum += Int(frame[i]) }
        frame[19] = UInt8(sum & 0xFF)
        return Data(frame)
    }

    /// Parses verified 20-byte `0xD6` bioelectrical impedance frame (`100..1500 Ω`).
    static func parseDrTrustSsw526ImpedanceFrame(_ data: Data, currentWeightKg: Double) -> Int? {
        let b = [UInt8](data)
        guard b.count == 20, b[0] == drTrustMagic0, b[1] == drTrustMagic1,
              b[18] == drTrustTypeImpedance, b[2] == 0x01 else {
            return nil
        }
        var sum = 0
        for i in 2...18 { sum += Int(b[i]) }
        guard (sum & 0x1F) == Int(b[19]) else { return nil }

        let rawAdc = (Int(b[4]) << 8) | Int(b[5])
        guard rawAdc > 0 else { return nil }
        let ohm: Double
        if rawAdc >= 1500 && currentWeightKg > 10.0 {
            ohm = (((Double(rawAdc) - 1000.0) + (currentWeightKg * 10.0 * -0.4)) / 0.6) / 10.0
        } else {
            ohm = Double(rawAdc)
        }
        let rounded = Int(ohm.rounded())
        return (100...1500).contains(rounded) ? rounded : nil
    }
}
