import Foundation

enum HealthMath {
    static func alignHourlyStepsTo24(_ hourly: [HourlySteps]) -> [Int] {
        var bins = Array(repeating: 0, count: 24)
        for entry in hourly where (0..<24).contains(entry.hour) && entry.steps > 0 {
            bins[entry.hour] += entry.steps
        }
        return bins
    }

    static func twoHourStepBuckets(_ hourly: [HourlySteps]) -> [(startHour: Int, steps: Int)] {
        let full = alignHourlyStepsTo24(hourly)
        return stride(from: 0, to: 24, by: 2).map { h in
            (startHour: h, steps: full[h] + full[h + 1])
        }
    }

    static func activityCalendarWindow(
        activities: [ActivityRecord],
        endDateIso: String,
        days: Int
    ) -> [(dateIso: String, record: ActivityRecord?)] {
        let merged = mergeActivitiesByDate(activities)
        let byDate = Dictionary(uniqueKeysWithValues: merged.map { ($0.dateIso, $0) })
        return (0..<days).reversed().compactMap { offset in
            guard let iso = DateUtils.offsetIsoDate(endDateIso, byDays: -offset) else { return nil }
            return (iso, byDate[iso])
        }
    }

    static func sleepCalendarWindow(
        sessions: [SleepSession],
        endDateIso: String,
        days: Int
    ) -> [(dateIso: String, session: SleepSession?)] {
        let grouped = Dictionary(grouping: sessions, by: \.dateIso)
        return (0..<days).reversed().compactMap { offset in
            guard let iso = DateUtils.offsetIsoDate(endDateIso, byDays: -offset) else { return nil }
            return (iso, selectBestSleepSession(grouped[iso] ?? []))
        }
    }

    static func vitalsCalendarWindow(
        summaries: [VitalsSummary],
        endDateIso: String,
        days: Int
    ) -> [(dateIso: String, summary: VitalsSummary?)] {
        let byDate = Dictionary(grouping: summaries, by: \.dateIso).compactMapValues { list in
            list.sorted { lhs, rhs in
                sourcePriority(lhs.source) < sourcePriority(rhs.source)
            }.first
        }
        return (0..<days).reversed().compactMap { offset in
            guard let iso = DateUtils.offsetIsoDate(endDateIso, byDays: -offset) else { return nil }
            return (iso, byDate[iso])
        }
    }

    private static func sourcePriority(_ source: DataSource) -> Int {
        switch source {
        case .deviceBLE: return 0
        case .appleHealth: return 1
        case .manual: return 2
        case .demoFixture: return 3
        }
    }

    static func vitalsRangeStats(_ summaries: [VitalsSummary]) -> (min: Int?, avg: Int?, max: Int?) {
        let mins = summaries.compactMap(\.minHeartRateBpm)
        let avgs = summaries.compactMap(\.avgHeartRateBpm)
        let maxs = summaries.compactMap(\.maxHeartRateBpm)
        let avg = avgs.isEmpty ? nil : Int((Double(avgs.reduce(0, +)) / Double(avgs.count)).rounded())
        return (mins.min(), avg, maxs.max())
    }

    /// Estimates resting HR from real samples (prefers sleep-window median >= 3 samples,
    /// otherwise lowest 20% mean when >= 6 day samples exist). Never fabricates a value.
    static func estimateRestingHeartRate(
        samples: [HeartRateSample],
        sleepSession: SleepSession? = nil
    ) -> Int? {
        let valid = samples.filter { (30...220).contains($0.bpm) }
        guard !valid.isEmpty else { return nil }

        if let sleep = sleepSession {
            let sleepBpms = valid
                .filter { $0.timestampEpochMs >= sleep.startEpochMs && $0.timestampEpochMs <= sleep.endEpochMs }
                .map(\.bpm)
                .sorted()
            if sleepBpms.count >= 3 {
                let mid = sleepBpms.count / 2
                if sleepBpms.count % 2 == 1 { return sleepBpms[mid] }
                return Int((Double(sleepBpms[mid - 1] + sleepBpms[mid]) / 2.0).rounded())
            }
        }

        guard valid.count >= 6 else { return nil }
        let sorted = valid.map(\.bpm).sorted()
        let takeCount = max(2, min(sorted.count, Int((Double(sorted.count) * 0.20).rounded())))
        let slice = sorted.prefix(takeCount)
        return Int((Double(slice.reduce(0, +)) / Double(slice.count)).rounded())
    }

    static func sleepStageTotalMinutes(_ session: SleepSession) -> Int {
        let sum = (session.deepMinutes ?? 0)
            + (session.lightMinutes ?? 0)
            + (session.remMinutes ?? 0)
            + (session.awakeMinutes ?? 0)
        return sum > 0 ? sum : max(1, session.totalDurationMinutes)
    }

    static func sleepStageFraction(minutes: Int, session: SleepSession) -> Double {
        let denom = Double(max(1, sleepStageTotalMinutes(session)))
        return min(1.0, max(0.0, Double(minutes) / denom))
    }

    static func sleepStagePercent(minutes: Int, session: SleepSession) -> Int {
        Int((sleepStageFraction(minutes: minutes, session: session) * 100.0).rounded())
    }

    static func averageSleepMinutes(_ sessions: [SleepSession]) -> Int? {
        guard !sessions.isEmpty else { return nil }
        let total = sessions.reduce(0) { $0 + $1.totalDurationMinutes }
        return Int((Double(total) / Double(sessions.count)).rounded())
    }

    static func selectBestSleepSession(_ candidates: [SleepSession]) -> SleepSession? {
        guard let longest = candidates.max(by: { $0.totalDurationMinutes < $1.totalDurationMinutes }) else {
            return nil
        }
        let threshold = Int(Double(longest.totalDurationMinutes) * 0.75)
        let bestStaged = candidates
            .filter { $0.hasStageBreakdown && $0.totalDurationMinutes >= threshold }
            .max(by: { $0.totalDurationMinutes < $1.totalDurationMinutes })
        return bestStaged ?? longest
    }

    /// Merges multiple ActivityRecords for the same day (e.g. BLE wearable + manual quick log).
    static func mergeActivitiesByDate(_ records: [ActivityRecord]) -> [ActivityRecord] {
        guard !records.isEmpty else { return [] }
        return Dictionary(grouping: records, by: \.dateIso)
            .sorted { $0.key > $1.key }
            .compactMap { _, rawDayRecords in
                guard !rawDayRecords.isEmpty else { return nil }
                // Never inflate real records with demo fixtures for the same date.
                let realRecords = rawDayRecords.filter { $0.source != .demoFixture }
                let dayRecords = realRecords.isEmpty ? rawDayRecords : realRecords
                if dayRecords.count == 1 { return dayRecords[0] }
                let sorted = dayRecords.sorted { sourcePriority($0.source) < sourcePriority($1.source) }
                let primary = sorted[0]
                let extras = sorted.dropFirst()
                var hourlyMap: [Int: Int] = [:]
                for h in primary.hourlyBreakdown + extras.flatMap(\.hourlyBreakdown) {
                    hourlyMap[h.hour, default: 0] += h.steps
                }
                let mergedHourly = hourlyMap.sorted { $0.key < $1.key }.map { HourlySteps(hour: $0.key, steps: $0.value) }
                return ActivityRecord(
                    id: primary.id,
                    timestampEpochMs: primary.timestampEpochMs,
                    timeZoneId: primary.timeZoneId,
                    dateIso: primary.dateIso,
                    steps: primary.steps + extras.reduce(0) { $0 + $1.steps },
                    distanceMeters: primary.distanceMeters + extras.reduce(0) { $0 + $1.distanceMeters },
                    caloriesKcal: primary.caloriesKcal + extras.reduce(0) { $0 + $1.caloriesKcal },
                    activeMinutes: primary.activeMinutes + extras.reduce(0) { $0 + $1.activeMinutes },
                    hourlyBreakdown: mergedHourly,
                    source: primary.source
                )
            }
    }

    static func currentStepStreak(activities: [ActivityRecord], dailyGoal: Int, todayIso: String) -> Int {
        guard dailyGoal > 0 else { return 0 }
        let metDates = Set(mergeActivitiesByDate(activities).filter { $0.steps >= dailyGoal }.map(\.dateIso))
        guard !metDates.isEmpty else { return 0 }
        guard var cursor = metDates.contains(todayIso) ? todayIso : DateUtils.offsetIsoDate(todayIso, byDays: -1),
              metDates.contains(cursor) else {
            return 0
        }
        var streak = 0
        while metDates.contains(cursor) {
            streak += 1
            guard let prev = DateUtils.offsetIsoDate(cursor, byDays: -1) else { break }
            cursor = prev
        }
        return streak
    }

    static func currentSleepStreak(sessions: [SleepSession], goalMinutes: Int, todayIso: String) -> Int {
        guard goalMinutes > 0 else { return 0 }
        let metDates = Set(sessions.filter { $0.totalDurationMinutes >= goalMinutes }.map(\.dateIso))
        guard !metDates.isEmpty else { return 0 }
        guard var cursor = metDates.contains(todayIso) ? todayIso : DateUtils.offsetIsoDate(todayIso, byDays: -1),
              metDates.contains(cursor) else {
            return 0
        }
        var streak = 0
        while metDates.contains(cursor) {
            streak += 1
            guard let prev = DateUtils.offsetIsoDate(cursor, byDays: -1) else { break }
            cursor = prev
        }
        return streak
    }

    static func personalBestSteps(activities: [ActivityRecord]) -> Int {
        mergeActivitiesByDate(activities).map(\.steps).max() ?? 0
    }

    // MARK: - Live Workout GPS & Pace Helpers

    private static let earthRadiusMeters = 6_371_000.0

    static func haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double) -> Double {
        let dLat = (lat2 - lat1) * .pi / 180.0
        let dLon = (lon2 - lon1) * .pi / 180.0
        let rLat1 = lat1 * .pi / 180.0
        let rLat2 = lat2 * .pi / 180.0
        let sinLat = sin(dLat / 2.0)
        let sinLon = sin(dLon / 2.0)
        let a = (sinLat * sinLat) + cos(rLat1) * cos(rLat2) * (sinLon * sinLon)
        let c = 2.0 * asin(sqrt(min(1.0, max(0.0, a))))
        return earthRadiusMeters * c
    }

    static func isPlausibleRouteStep(
        prev: RoutePoint?,
        next: RoutePoint,
        maxAccuracyMeters: Double = 25.0,
        maxSpeedMps: Double = 15.0,
        minMoveMeters: Double = 3.0
    ) -> Bool {
        guard next.latitude.isFinite, next.longitude.isFinite,
              (-90.0...90.0).contains(next.latitude),
              (-180.0...180.0).contains(next.longitude),
              next.accuracyMeters.isFinite,
              next.accuracyMeters > 0,
              next.accuracyMeters <= maxAccuracyMeters else {
            return false
        }
        guard let prev else { return true }
        let dtSec = Double(next.epochMs - prev.epochMs) / 1000.0
        guard dtSec > 0 else { return false }
        let dist = haversineMeters(lat1: prev.latitude, lon1: prev.longitude, lat2: next.latitude, lon2: next.longitude)
        if dist < minMoveMeters { return false }
        return (dist / dtSec) <= maxSpeedMps
    }

    static func computePaceSecPerKm(distanceMeters: Double, durationMs: Int64) -> Int? {
        guard distanceMeters.isFinite, distanceMeters >= 50.0, durationMs >= 5_000 else { return nil }
        let secondsPerKm = (Double(durationMs) / 1000.0) / (distanceMeters / 1000.0)
        let rounded = Int(secondsPerKm.rounded())
        return (60...3_600).contains(rounded) ? rounded : nil
    }

    static func computeRecentPaceSecPerKm(points: [RoutePoint], windowMs: Int64 = 20_000) -> Int? {
        guard points.count >= 2, let last = points.last else { return nil }
        let cutoff = last.epochMs - windowMs
        let recent = points.filter { $0.epochMs >= cutoff }
        guard recent.count >= 2 else { return nil }
        var dist = 0.0
        for i in 1..<recent.count {
            dist += haversineMeters(
                lat1: recent[i - 1].latitude, lon1: recent[i - 1].longitude,
                lat2: recent[i].latitude, lon2: recent[i].longitude
            )
        }
        let dt = recent.last!.epochMs - recent.first!.epochMs
        return computePaceSecPerKm(distanceMeters: dist, durationMs: dt)
    }

    static func formatPace(_ secPerKm: Int?) -> String {
        guard let s = secPerKm, s > 0 else { return "--:--" }
        return "\(s / 60):\(String(format: "%02d", s % 60))"
    }

    static func formatTimer(_ elapsedMs: Int64) -> String {
        let totalSec = max(0, elapsedMs) / 1000
        let h = totalSec / 3600
        let m = (totalSec % 3600) / 60
        let s = totalSec % 60
        if h > 0 {
            return String(format: "%d:%02d:%02d", h, m, s)
        }
        return String(format: "%02d:%02d", m, s)
    }

    static func workoutGoalProgress(goal: WorkoutGoal, elapsedMs: Int64, distanceMeters: Double) -> Double? {
        switch goal {
        case .none: return nil
        case .time(let min):
            let target = Double(max(1, min)) * 60_000.0
            return Swift.min(1.0, Swift.max(0.0, Double(elapsedMs) / target))
        case .distance(let m):
            return Swift.min(1.0, Swift.max(0.0, distanceMeters / max(1.0, m)))
        }
    }

    /// Standard Fox formula max HR estimate bounded to safe human range.
    static func estimateMaxHeartRate(ageYears: Int) -> Int {
        min(210, max(120, 220 - min(100, max(10, ageYears))))
    }

    /// Maps a real heart rate reading into a 5-zone %MaxHR training zone.
    static func heartRateZoneFor(bpm: Int, maxHrBpm: Int) -> HeartRateZone {
        let ratio = Double(bpm) / Double(max(120, maxHrBpm))
        if ratio < 0.60 { return .warmUp }
        if ratio < 0.70 { return .easy }
        if ratio < 0.80 { return .aerobic }
        if ratio < 0.90 { return .threshold }
        return .peak
    }

    static func generateInsights(
        todayActivity: ActivityRecord?,
        todaySleep: SleepSession?,
        todayVitals: VitalsSummary?,
        goals: UserGoals,
        stepStreak: Int
    ) -> [HealthInsight] {
        var list: [HealthInsight] = []
        if let act = todayActivity {
            let pct = Int((Double(act.steps) / Double(max(1, goals.dailySteps))) * 100.0)
            if act.steps >= goals.dailySteps {
                list.append(HealthInsight(
                    id: "steps-goal-met",
                    title: "Daily step goal reached",
                    message: "You hit \(DateUtils.formatSteps(act.steps)) steps (\(pct)% of goal).",
                    tone: .positive,
                    source: act.source
                ))
            } else if stepStreak >= 2 {
                let remaining = goals.dailySteps - act.steps
                list.append(HealthInsight(
                    id: "steps-streak",
                    title: "\(stepStreak)-day streak active",
                    message: "\(DateUtils.formatSteps(remaining)) steps left to keep your streak going.",
                    tone: .info,
                    source: act.source
                ))
            }
        }
        if let sleep = todaySleep {
            if sleep.totalDurationMinutes >= goals.dailySleepMinutes {
                list.append(HealthInsight(
                    id: "sleep-met",
                    title: "Solid rest logged",
                    message: "\(DateUtils.formatDurationMinutes(sleep.totalDurationMinutes)) meets your sleep goal.",
                    tone: .positive,
                    source: sleep.source
                ))
            } else if sleep.totalDurationMinutes < 360 {
                list.append(HealthInsight(
                    id: "sleep-short",
                    title: "Shorter night logged",
                    message: "\(DateUtils.formatDurationMinutes(sleep.totalDurationMinutes)) recorded. Prioritize lighter recovery if fatigued.",
                    tone: .caution,
                    source: sleep.source
                ))
            }
        }
        if let spo2 = todayVitals?.spo2Percent {
            if spo2 < 94 {
                list.append(HealthInsight(
                    id: "spo2-low",
                    title: "Lower SpO₂ reading",
                    message: "Latest blood oxygen reading was \(spo2)%. Retake while resting calmly.",
                    tone: .caution,
                    source: todayVitals!.source
                ))
            }
        }
        return list
    }
}
