import Foundation

enum DistanceUnit: String, Sendable {
    case km
    case mi
    var label: String { rawValue }
}

enum GymMath {
    private static let kgToLb = 2.2046226218
    private static let kmToMi = 0.6213711922
    private static let kgPlates: [Double] = [25, 20, 15, 10, 5, 2.5, 1.25]
    private static let lbPlates: [Double] = [45, 35, 25, 10, 5, 2.5]

    static func distanceUnit(for weightUnit: WeightUnit) -> DistanceUnit {
        weightUnit == .lb ? .mi : .km
    }

    static func metersToDisplay(_ meters: Double, weightUnit: WeightUnit) -> Double {
        let km = max(0, meters) / 1000.0
        return weightUnit == .lb ? km * kmToMi : km
    }

    static func displayToMeters(_ value: Double, weightUnit: WeightUnit) -> Double {
        let km = weightUnit == .lb ? value / kmToMi : value
        return max(0, km) * 1000.0
    }

    static func formatDistance(_ meters: Double, weightUnit: WeightUnit, decimals: Int = 1) -> String {
        let val = metersToDisplay(meters, weightUnit: weightUnit)
        let unit = distanceUnit(for: weightUnit).label
        return String(format: "%.\(decimals)f %@", val, unit)
    }

    static func formatPace(secPerKm: Int, weightUnit: WeightUnit) -> String {
        guard secPerKm > 0 else { return "--:--/\(distanceUnit(for: weightUnit).label)" }
        let secPerUnit = weightUnit == .lb ? Int((Double(secPerKm) / kmToMi).rounded()) : secPerKm
        let m = secPerUnit / 60
        let s = secPerUnit % 60
        return String(format: "%d:%02d/%@", m, s, distanceUnit(for: weightUnit).label)
    }

    static func snapWeightKg(_ weightKg: Double, unit: WeightUnit) -> Double {
        guard weightKg > 0 else { return 0 }
        let display = kgToDisplay(weightKg, unit: unit)
        let snapped = (display / unit.step).rounded() * unit.step
        return displayToKg(snapped, unit: unit)
    }

    static func kgToDisplay(_ weightKg: Double, unit: WeightUnit) -> Double {
        unit == .kg ? weightKg : weightKg * kgToLb
    }

    static func displayToKg(_ displayWeight: Double, unit: WeightUnit) -> Double {
        unit == .kg ? displayWeight : displayWeight / kgToLb
    }

    static func formatWeight(_ weight: Double) -> String {
        let rounded = (weight * 100.0).rounded() / 100.0
        if rounded.truncatingRemainder(dividingBy: 1.0) == 0 {
            return "\(Int(rounded))"
        } else if (rounded * 10.0).truncatingRemainder(dividingBy: 1.0) == 0 {
            return String(format: "%.1f", rounded)
        }
        return String(format: "%.2f", rounded)
    }

    static func formatWeightValueForUnit(_ weightKg: Double, unit: WeightUnit) -> String {
        let value = kgToDisplay(weightKg, unit: unit)
        let rounded = unit == .lb ? (value * 2.0).rounded() / 2.0 : (value * 10.0).rounded() / 10.0
        return rounded.truncatingRemainder(dividingBy: 1.0) == 0 ? "\(Int(rounded))" : "\(rounded)"
    }

    static func formatWeightWithUnit(_ weightKg: Double, unit: WeightUnit) -> String {
        "\(formatWeightValueForUnit(weightKg, unit: unit)) \(unit.label)"
    }

    static func formatSetCount(_ count: Int) -> String {
        count == 1 ? "1 set" : "\(count) sets"
    }

    static func formatVolumeShort(_ volumeKg: Double, unit: WeightUnit = .kg) -> String {
        let converted = kgToDisplay(volumeKg, unit: unit)
        if unit == .kg && converted >= 1_000 {
            let tons = (converted / 100.0).rounded() / 10.0
            return "\(tons) t"
        } else if unit == .lb && converted >= 10_000 {
            let k = (converted / 100.0).rounded() / 10.0
            return "\(k)k lb"
        }
        return "\(Int(converted.rounded()).formatted(.number)) \(unit.label)"
    }

    static func computePlatesPerSide(targetWeight: Double, barWeight: Double, unit: WeightUnit) -> [Double] {
        guard targetWeight.isFinite, barWeight.isFinite, targetWeight > barWeight else { return [] }
        var perSide = (targetWeight - barWeight) / 2.0
        let plates = unit == .kg ? kgPlates : lbPlates
        var result: [Double] = []
        for plate in plates {
            while perSide + 0.01 >= plate {
                result.append(plate)
                perSide -= plate
            }
        }
        return result
    }

    static func estimate1RmKg(weightKg: Double, reps: Int) -> Double {
        guard weightKg.isFinite, weightKg > 0, reps > 0 else { return 0 }
        if reps == 1 { return weightKg }
        return weightKg * (1.0 + Double(reps) / 30.0)
    }

    static func entryVolumeKg(_ entry: ExerciseLogEntry) -> Double {
        entry.sets
            .filter { $0.completed && $0.type != .warmup && $0.weightKg > 0 && $0.reps > 0 }
            .reduce(0.0) { $0 + $1.weightKg * Double($1.reps) }
    }

    static func sessionVolumeKg(_ entries: [ExerciseLogEntry]) -> Double {
        entries.reduce(0.0) { $0 + entryVolumeKg($1) }
    }

    static func completedWorkingSets(_ entries: [ExerciseLogEntry]) -> Int {
        entries.reduce(0) { acc, entry in
            acc + entry.sets.filter { $0.completed && $0.type != .warmup }.count
        }
    }

    static func isNewPersonalRecord(candidate: WorkoutSetLog, priorBest1RmKg: Double?) -> Bool {
        guard let prior = priorBest1RmKg, prior > 0, candidate.completed, candidate.type != .warmup else {
            return false
        }
        return estimate1RmKg(weightKg: candidate.weightKg, reps: candidate.reps) > prior + 0.05
    }

    static func computeExerciseStats(
        exerciseId: String,
        sessions: [GymSessionRecord],
        unit: WeightUnit = .kg
    ) -> ExerciseStats {
        let matching = sessions
            .sorted { $0.startedAtEpochMs > $1.startedAtEpochMs }
            .compactMap { s -> (GymSessionRecord, ExerciseLogEntry)? in
                guard let e = s.entries.first(where: { $0.exerciseId == exerciseId }) else { return nil }
                return (s, e)
            }
        guard !matching.isEmpty else {
            return ExerciseStats(exerciseId: exerciseId, sessionCount: 0, bestWeightKg: nil, bestEstimated1RmKg: nil, totalVolumeKg: 0, lastPerformedSummary: nil)
        }
        var bestWeight = 0.0
        var best1Rm = 0.0
        var totalVol = 0.0
        for (_, entry) in matching {
            for set in entry.sets where set.completed && set.type != .warmup {
                bestWeight = max(bestWeight, set.weightKg)
                best1Rm = max(best1Rm, estimate1RmKg(weightKg: set.weightKg, reps: set.reps))
                totalVol += set.weightKg * Double(set.reps)
            }
        }
        let latestSets = matching[0].1.sets.filter(\.completed)
        let summary: String? = latestSets.isEmpty ? nil : latestSets.prefix(4).map { set in
            set.weightKg > 0 ? "\(formatWeightWithUnit(set.weightKg, unit: unit))×\(set.reps)" : "\(set.reps) reps"
        }.joined(separator: " · ")

        return ExerciseStats(
            exerciseId: exerciseId,
            sessionCount: matching.count,
            bestWeightKg: bestWeight > 0 ? bestWeight : nil,
            bestEstimated1RmKg: best1Rm > 0 ? best1Rm : nil,
            totalVolumeKg: totalVol,
            lastPerformedSummary: summary
        )
    }

    static func computeExerciseHistoryPoints(
        exerciseId: String,
        sessions: [GymSessionRecord],
        unit: WeightUnit = .kg
    ) -> [ExerciseHistoryPoint] {
        sessions.sorted { $0.startedAtEpochMs < $1.startedAtEpochMs }.compactMap { s in
            guard let entry = s.entries.first(where: { $0.exerciseId == exerciseId }) else { return nil }
            let working = entry.sets.filter { $0.completed && $0.type != .warmup }
            guard !working.isEmpty else { return nil }
            let bestW = working.map(\.weightKg).max() ?? 0
            let best1Rm = working.map { estimate1RmKg(weightKg: $0.weightKg, reps: $0.reps) }.max() ?? 0
            let vol = working.reduce(0.0) { $0 + $1.weightKg * Double($1.reps) }
            let summary = working.prefix(4).map { set in
                set.weightKg > 0 ? "\(formatWeightWithUnit(set.weightKg, unit: unit))×\(set.reps)" : "\(set.reps) reps"
            }.joined(separator: " · ")
            return ExerciseHistoryPoint(epochMs: s.startedAtEpochMs, bestWeightKg: bestW, bestEstimated1RmKg: best1Rm, volumeKg: vol, summary: summary)
        }
    }

    static func suggestNextProgression(
        exerciseId: String,
        sessions: [GymSessionRecord],
        unit: WeightUnit
    ) -> ProgressionSuggestion? {
        guard let recent = sessions
            .sorted(by: { $0.startedAtEpochMs > $1.startedAtEpochMs })
            .compactMap({ $0.entries.first(where: { $0.exerciseId == exerciseId }) })
            .first(where: { $0.sets.contains(where: { $0.completed && $0.type != .warmup }) }) else {
            return nil
        }
        let working = recent.sets.filter { $0.completed && $0.type != .warmup }
        guard !working.isEmpty else { return nil }
        let topWeightKg = working.map(\.weightKg).max() ?? 0
        let minReps = working.map(\.reps).min() ?? 0
        let maxReps = working.map(\.reps).max() ?? 0

        if topWeightKg <= 0 {
            return ProgressionSuggestion(
                headline: "Try \(maxReps + 1) reps",
                detail: "Last session hit \(working.count) sets up to \(maxReps) reps.",
                suggestedReps: maxReps + 1
            )
        }
        if working.count >= 2 && minReps == maxReps && working.allSatisfy({ abs($0.weightKg - topWeightKg) < 0.05 }) {
            let snappedTop = snapWeightKg(topWeightKg, unit: unit)
            let nextKg = snappedTop + displayToKg(unit.step, unit: unit)
            return ProgressionSuggestion(
                headline: "Try \(formatWeightWithUnit(nextKg, unit: unit)) × \(maxReps)",
                detail: "All \(working.count) working sets hit \(maxReps) reps cleanly.",
                suggestedWeightKg: nextKg,
                suggestedReps: maxReps
            )
        }
        let snappedTop = snapWeightKg(topWeightKg, unit: unit)
        return ProgressionSuggestion(
            headline: "Hold \(formatWeightWithUnit(snappedTop, unit: unit)) × \(minReps + 1)",
            detail: "Aim to match your top rep count across every working set.",
            suggestedWeightKg: snappedTop,
            suggestedReps: minReps + 1
        )
    }

    static func computeMuscleSetLoadLast7Days(
        sessions: [GymSessionRecord],
        today: Date = Date()
    ) -> [MuscleGroup: Int] {
        let cal = Calendar.current
        let startOfToday = cal.startOfDay(for: today)
        guard let cutoff = cal.date(byAdding: .day, value: -6, to: startOfToday) else { return [:] }
        var counts: [MuscleGroup: Int] = [:]
        for s in sessions {
            let d = cal.startOfDay(for: DateUtils.date(fromEpochMs: s.startedAtEpochMs))
            if d < cutoff || d > startOfToday { continue }
            for entry in s.entries {
                let completed = entry.sets.filter { $0.completed && $0.type != .warmup }.count
                if completed > 0 {
                    counts[entry.primaryMuscle, default: 0] += completed
                }
            }
        }
        return counts
    }

    static func resolveNextRotationRoutine(
        routines: [RoutineDef],
        sessions: [GymSessionRecord]
    ) -> RoutineDef? {
        guard !routines.isEmpty else { return nil }
        guard let last = sessions.max(by: { $0.startedAtEpochMs < $1.startedAtEpochMs }) else {
            return routines[0]
        }
        let lastIdx: Int? = {
            if let rid = last.routineId, let idx = routines.firstIndex(where: { $0.id == rid }) {
                return idx
            }
            return routines.firstIndex { $0.name.caseInsensitiveCompare(last.title) == .orderedSame }
        }()
        guard let idx = lastIdx else { return routines[0] }
        return routines[(idx + 1) % routines.count]
    }

    static func computeGymProgressStats(
        sessions: [GymSessionRecord],
        today: Date = Date()
    ) -> GymProgressStats {
        guard !sessions.isEmpty else {
            return GymProgressStats(
                totalSessions: 0, totalSets: 0, totalVolumeKg: 0, totalPrs: 0,
                weeklySessions: 0, weeklySets: 0, weeklyVolumeKg: 0, weeklyPrs: 0,
                streakDays: 0, activeWeekdaysThisWeek: [], dailyIntensityMap: [:]
            )
        }
        let cal = Calendar.current
        let todayStart = cal.startOfDay(for: today)
        let daysSinceMonday = Weekday.from(date: todayStart, calendar: cal).rawValue - 1
        let weekStart = cal.date(byAdding: .day, value: -daysSinceMonday, to: todayStart) ?? todayStart

        let dated = sessions.map { (cal.startOfDay(for: DateUtils.date(fromEpochMs: $0.startedAtEpochMs)), $0) }
        let thisWeek = dated.filter { $0.0 >= weekStart && $0.0 <= todayStart }
        let activeDates = Set(dated.map { DateUtils.isoDateString(from: $0.0) })

        let todayIso = DateUtils.isoDateString(from: todayStart)
        var cursor = activeDates.contains(todayIso) ? todayIso : DateUtils.offsetIsoDate(todayIso, byDays: -1)
        var streak = 0
        while let c = cursor, activeDates.contains(c) {
            streak += 1
            cursor = DateUtils.offsetIsoDate(c, byDays: -1)
        }

        var intensity: [String: Int] = [:]
        for (date, s) in dated {
            let iso = DateUtils.isoDateString(from: date)
            let prevSets = (intensity[iso] ?? 0)
            intensity[iso] = prevSets + s.totalSets
        }
        let tiers = intensity.mapValues { sets -> Int in
            if sets >= 16 { return 3 }
            if sets >= 8 { return 2 }
            return 1
        }

        return GymProgressStats(
            totalSessions: sessions.count,
            totalSets: sessions.reduce(0) { $0 + $1.totalSets },
            totalVolumeKg: sessions.reduce(0) { $0 + $1.totalVolumeKg },
            totalPrs: sessions.reduce(0) { $0 + $1.prCount },
            weeklySessions: thisWeek.count,
            weeklySets: thisWeek.reduce(0) { $0 + $1.1.totalSets },
            weeklyVolumeKg: thisWeek.reduce(0) { $0 + $1.1.totalVolumeKg },
            weeklyPrs: thisWeek.reduce(0) { $0 + $1.1.prCount },
            streakDays: streak,
            activeWeekdaysThisWeek: Set(thisWeek.map { Weekday.from(date: $0.0, calendar: cal) }),
            dailyIntensityMap: tiers
        )
    }

    static func buildMuscleFocusExercises(
        selectedMuscles: Set<MuscleGroup>,
        catalog: [ExerciseDef],
        maxExercises: Int = 6,
        allowedEquipment: Set<EquipmentType>? = nil
    ) -> [ExerciseDef] {
        guard !selectedMuscles.isEmpty else { return [] }
        let eligible = allowedEquipment.map { allowed in catalog.filter { allowed.contains($0.equipment) } } ?? catalog
        guard !eligible.isEmpty else { return [] }
        var picked: [ExerciseDef] = []
        let muscles = MuscleGroup.allCases.filter { selectedMuscles.contains($0) }
        var round = 0
        while picked.count < maxExercises {
            var added = false
            for m in muscles {
                if picked.count >= maxExercises { break }
                if let next = eligible.first(where: { $0.primaryMuscle == m && !picked.contains($0) }) {
                    picked.append(next)
                    added = true
                }
            }
            round += 1
            if !added || round > maxExercises { break }
        }
        return picked
    }
}
