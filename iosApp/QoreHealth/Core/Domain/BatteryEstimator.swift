import Foundation

struct BatterySample: Codable, Equatable, Sendable {
    var timestampEpochMs: Int64
    var percent: Int
    var isCharging: Bool
}

enum BatteryEstimate: Equatable, Sendable {
    case unknown
    case charging
    case estimating(sampleCount: Int, trackedHours: Double, observedDropPercent: Int)
    case remaining(hoursLeft: Double, drainPercentPerHour: Double, label: String, sampleCount: Int, trackedHours: Double, observedDropPercent: Int)
}

/// Estimates remaining wearable battery life strictly from real discharging samples.
enum BatteryEstimator {
    private static let hourMs: Double = 3_600_000.0
    private static let minSpanStandardMs: Int64 = 2 * 3_600_000
    private static let minDropStandardPct = 2
    private static let minSpanEarlyMs: Int64 = 4 * 3_600_000
    private static let minDropEarlyPct = 1
    private static let minRatePctPerHr = 0.05
    private static let maxRatePctPerHr = 25.0
    private static let chargeResetRisePct = 2
    private static let maxAgeMs: Int64 = 30 * 24 * 3_600_000

    static func estimate(
        samples: [BatterySample],
        currentPercent: Int?,
        isCharging: Bool,
        nowEpochMs: Int64? = nil
    ) -> BatteryEstimate {
        guard let currentPercent, (0...100).contains(currentPercent) else { return .unknown }
        if isCharging { return .charging }
        if currentPercent == 0 {
            return .remaining(hoursLeft: 0, drainPercentPerHour: 0, label: "<1h left", sampleCount: samples.count, trackedHours: 0, observedDropPercent: 0)
        }

        let now = nowEpochMs ?? samples.map(\.timestampEpochMs).max() ?? 0
        let sorted = samples
            .filter { (0...100).contains($0.percent) && now - $0.timestampEpochMs <= maxAgeMs }
            .sorted { $0.timestampEpochMs < $1.timestampEpochMs }

        guard sorted.count >= 2 else {
            return .estimating(sampleCount: sorted.count, trackedHours: 0, observedDropPercent: 0)
        }

        // Isolate the latest uninterrupted discharging segment.
        var segment: [BatterySample] = []
        for s in sorted.reversed() {
            if s.isCharging { break }
            if let newer = segment.last, newer.percent - s.percent >= chargeResetRisePct {
                break
            }
            segment.append(s)
        }
        segment.reverse()

        guard segment.count >= 2, let start = segment.first, let end = segment.last else {
            return .estimating(sampleCount: max(1, segment.count), trackedHours: 0, observedDropPercent: 0)
        }

        let spanMs = max(0, end.timestampEpochMs - start.timestampEpochMs)
        let trackedHours = Double(spanMs) / hourMs
        let drop = max(0, start.percent - end.percent)

        let meetsStandard = spanMs >= minSpanStandardMs && drop >= minDropStandardPct
        let meetsEarly = spanMs >= minSpanEarlyMs && drop >= minDropEarlyPct
        guard meetsStandard || meetsEarly else {
            return .estimating(sampleCount: segment.count, trackedHours: trackedHours, observedDropPercent: drop)
        }

        let ratePctPerHr = Double(drop) / trackedHours
        guard ratePctPerHr >= minRatePctPerHr && ratePctPerHr <= maxRatePctPerHr else {
            return .estimating(sampleCount: segment.count, trackedHours: trackedHours, observedDropPercent: drop)
        }

        let hoursLeft = Double(currentPercent) / ratePctPerHr
        return .remaining(
            hoursLeft: hoursLeft,
            drainPercentPerHour: ratePctPerHr,
            label: formatRemaining(hoursLeft: hoursLeft),
            sampleCount: segment.count,
            trackedHours: trackedHours,
            observedDropPercent: drop
        )
    }

    static func formatRemaining(hoursLeft: Double) -> String {
        if hoursLeft < 1.0 { return "<1h left" }
        let totalHours = max(1, Int(hoursLeft.rounded()))
        if totalHours >= 48 {
            return "~\(Int((Double(totalHours) / 24.0).rounded()))d left"
        } else if totalHours >= 24 {
            let rem = totalHours - 24
            return rem == 0 ? "~1d left" : "~1d \(rem)h left"
        }
        return "~\(totalHours)h left"
    }
}
