import Foundation

enum GymAwardsEngine {
    static func computeLevel(totalSessions: Int, totalSets: Int, totalPrs: Int, streakDays: Int) -> LevelProgress {
        let xp = totalSessions * 100 + totalSets * 10 + totalPrs * 75 + streakDays * 25
        let level = (xp / 500) + 1
        let into = xp % 500
        return LevelProgress(level: level, totalXp: xp, xpIntoLevel: into, xpForNextLevel: 500)
    }

    static func computeRestDayAwareStreak(
        sessions: [GymSessionRecord],
        today: Date = Date(),
        plannedRestDays: Set<Weekday>
    ) -> Int {
        guard !sessions.isEmpty else { return 0 }
        let cal = Calendar.current
        let activeDates = Set(sessions.map { DateUtils.isoDateString(from: DateUtils.date(fromEpochMs: $0.startedAtEpochMs)) })
        var cursor = cal.startOfDay(for: today)
        var streak = 0
        var graceToday = true

        for _ in 0..<365 {
            let iso = DateUtils.isoDateString(from: cursor)
            if activeDates.contains(iso) {
                streak += 1
                graceToday = false
            } else if graceToday && cal.isDateInToday(cursor) {
                graceToday = false
            } else if plannedRestDays.contains(Weekday.from(date: cursor, calendar: cal)) {
                // Planned rest days preserve streak without inflating count.
            } else {
                return streak
            }
            guard let prev = cal.date(byAdding: .day, value: -1, to: cursor) else { break }
            cursor = prev
        }
        return streak
    }

    static func computeAwards(
        sessions: [GymSessionRecord],
        streakDays: Int,
        bodyLogCount: Int,
        recoveryCount: Int,
        journalCount: Int
    ) -> [AwardBadge] {
        let totalSessions = sessions.count
        let totalSets = sessions.reduce(0) { $0 + $1.totalSets }
        let totalVolumeTons = Int(sessions.reduce(0.0) { $0 + $1.totalVolumeKg } / 1000.0)
        let totalPrs = sessions.reduce(0) { $0 + $1.prCount }

        func b(_ id: String, _ title: String, _ desc: String, _ cat: AwardCategory, _ cur: Int, _ target: Int) -> AwardBadge {
            AwardBadge(id: id, title: title, description: desc, category: cat, current: min(cur, target), target: target, unlocked: cur >= target)
        }

        return [
            b("first-session", "First Step", "Finish 1 strength session.", .sessions, totalSessions, 1),
            b("sessions-5", "Finding Rhythm", "Finish 5 sessions.", .sessions, totalSessions, 5),
            b("sessions-25", "Steady Builder", "Finish 25 sessions.", .sessions, totalSessions, 25),
            b("sessions-50", "Half Century", "Finish 50 sessions.", .sessions, totalSessions, 50),
            b("sessions-100", "Century Club", "Finish 100 sessions.", .sessions, totalSessions, 100),
            b("sets-100", "100 Sets", "Log 100 working sets.", .volume, totalSets, 100),
            b("sets-500", "500 Sets", "Log 500 working sets.", .volume, totalSets, 500),
            b("sets-1000", "1,000 Sets", "Log 1,000 working sets.", .volume, totalSets, 1000),
            b("vol-10t", "10 Tonnes", "Lift 10 tonnes cumulative.", .volume, totalVolumeTons, 10),
            b("vol-50t", "50 Tonnes", "Lift 50 tonnes cumulative.", .volume, totalVolumeTons, 50),
            b("vol-100t", "100 Tonnes", "Lift 100 tonnes cumulative.", .volume, totalVolumeTons, 100),
            b("streak-3", "Three-Day Spark", "Hit a 3-day training streak.", .consistency, streakDays, 3),
            b("streak-7", "Full Week", "Hit a 7-day training streak.", .consistency, streakDays, 7),
            b("streak-30", "Monthly Habit", "Hit a 30-day training streak.", .consistency, streakDays, 30),
            b("pr-1", "Record Breaker", "Beat your first estimated 1RM PR.", .records, totalPrs, 1),
            b("pr-10", "Rising Curve", "Hit 10 personal records.", .records, totalPrs, 10),
            b("body-1", "Baseline Logged", "Record your first body measurement.", .explore, bodyLogCount, 1),
            b("recovery-1", "Recovery First", "Complete a guided recovery timer.", .explore, recoveryCount, 1),
            b("journal-1", "Reflective Lifter", "Write your first journal entry.", .explore, journalCount, 1)
        ]
    }

    static func computeRepRangePrs(exerciseId: String, sessions: [GymSessionRecord]) -> [RepRangePr] {
        let targets = [1, 3, 5, 8, 10, 12]
        return targets.compactMap { target in
            var best: RepRangePr?
            for s in sessions {
                guard let entry = s.entries.first(where: { $0.exerciseId == exerciseId }) else { continue }
                for set in entry.sets where set.completed && set.type != .warmup && set.weightKg > 0 && set.reps >= target {
                    if best == nil || set.weightKg > best!.weightKg {
                        best = RepRangePr(repTarget: target, label: "\(target)RM", weightKg: set.weightKg, reps: set.reps, achievedEpochMs: s.startedAtEpochMs)
                    }
                }
            }
            return best
        }
    }

    static func computeMonthlyRecap(sessions: [GymSessionRecord], today: Date = Date()) -> MonthlyRecapStats {
        let cal = Calendar.current
        let targetYear = cal.component(.year, from: today)
        let targetMonth = cal.component(.month, from: today)

        let thisMonth = sessions.filter { s in
            let d = DateUtils.date(fromEpochMs: s.startedAtEpochMs)
            return cal.component(.year, from: d) == targetYear && cal.component(.month, from: d) == targetMonth
        }

        var muscleCounts: [MuscleGroup: Int] = [:]
        var activeDays = Set<String>()
        for s in thisMonth {
            activeDays.insert(DateUtils.isoDateString(from: DateUtils.date(fromEpochMs: s.startedAtEpochMs)))
            for e in s.entries {
                muscleCounts[e.primaryMuscle, default: 0] += e.sets.filter { $0.completed && $0.type != .warmup }.count
            }
        }

        let sortedDates = activeDays.compactMap { DateUtils.date(fromIso: $0) }.sorted()
        var bestStreak = 0
        var cur = 0
        var prev: Date?
        for d in sortedDates {
            if let p = prev, let next = cal.date(byAdding: .day, value: 1, to: p), cal.isDate(next, inSameDayAs: d) {
                cur += 1
            } else {
                cur = 1
            }
            bestStreak = max(bestStreak, cur)
            prev = d
        }

        return MonthlyRecapStats(
            monthLabel: DateUtils.monthYearLabel(today),
            sessions: thisMonth.count,
            totalSets: thisMonth.reduce(0) { $0 + $1.totalSets },
            totalVolumeKg: thisMonth.reduce(0.0) { $0 + $1.totalVolumeKg },
            prCount: thisMonth.reduce(0) { $0 + $1.prCount },
            topMuscle: muscleCounts.max(by: { $0.value < $1.value })?.key,
            longestStreakDays: bestStreak,
            activeDays: activeDays.count
        )
    }
}
