import Foundation

/// Opt-in demo data generator so users can preview every chart, ring, muscle map,
/// body composition report, route polyline, and 3D medal without real hardware.
/// Every record is strictly tagged with `.demoFixture` or a `demo-` ID prefix
/// so disabling Demo Mode removes 100% of demo data without touching real records.
enum DemoFixtureProvider {
    struct FixtureSet {
        let activities: [ActivityRecord]
        let workouts: [WorkoutSession]
        let workoutDetails: [String: WorkoutDetail]
        let heartRates: [HeartRateSample]
        let vitals: [VitalsSummary]
        let sleepSessions: [SleepSession]
        let gymSessions: [GymSessionRecord]
        let bodyMeasures: [BodyMeasureEntry]
        let recoverySessions: [RecoverySessionRecord]
        let journalEntries: [JournalEntry]
    }

    static func generate(now: Date = Date()) -> FixtureSet {
        let cal = Calendar.current
        let tzId = TimeZone.current.identifier
        let todayStart = cal.startOfDay(for: now)

        func dateAt(daysAgo: Int, hour: Int, minute: Int = 0) -> Date {
            let day = cal.date(byAdding: .day, value: -daysAgo, to: todayStart) ?? todayStart
            return cal.date(bySettingHour: hour, minute: minute, second: 0, of: day) ?? day
        }

        func ms(_ d: Date) -> Int64 { Int64(d.timeIntervalSince1970 * 1000.0) }

        // 14 days of activity
        let stepsSeries = [8_290, 9_310, 6_420, 10_855, 11_420, 7_180, 10_240, 6_100, 7_450, 9_820, 5_340, 8_640, 11_050, 6_890]
        let activities: [ActivityRecord] = stepsSeries.enumerated().map { daysAgo, steps in
            let d = dateAt(daysAgo: daysAgo, hour: 20)
            let iso = DateUtils.isoDateString(from: d)
            return ActivityRecord(
                id: "demo-activity-\(iso)",
                timestampEpochMs: ms(d),
                timeZoneId: tzId,
                dateIso: iso,
                steps: steps,
                distanceMeters: Double(steps) * 0.74,
                caloriesKcal: Int((Double(steps) * 0.041).rounded()),
                activeMinutes: max(18, steps / 108),
                hourlyBreakdown: buildHourlyDistribution(totalSteps: steps, seed: daysAgo),
                source: .demoFixture
            )
        }

        // 3 Cardio workouts (run includes GPS route & 1 km splits)
        let runStart = dateAt(daysAgo: 2, hour: 6, minute: 40)
        let runId = "demo-workout-run"
        let runRoute = buildLoopRoute(startEpochMs: ms(runStart), baseLat: 12.9716, baseLon: 77.5946, points: 28)
        let workouts: [WorkoutSession] = [
            WorkoutSession(
                id: "demo-workout-walk", title: "Morning Walk", category: WorkoutCategory.walk.rawValue,
                startEpochMs: ms(dateAt(daysAgo: 0, hour: 7, minute: 15)), durationMinutes: 38,
                distanceMeters: 2_900, caloriesKcal: 168, avgHeartRateBpm: 102, timeZoneId: tzId, source: .demoFixture
            ),
            WorkoutSession(
                id: "demo-workout-yoga", title: "Evening Mobility", category: WorkoutCategory.yoga.rawValue,
                startEpochMs: ms(dateAt(daysAgo: 1, hour: 19, minute: 0)), durationMinutes: 25,
                distanceMeters: nil, caloriesKcal: 82, avgHeartRateBpm: 88, timeZoneId: tzId, source: .demoFixture
            ),
            WorkoutSession(
                id: runId, title: "Park 5K Run", category: WorkoutCategory.run.rawValue,
                startEpochMs: ms(runStart), durationMinutes: 28,
                distanceMeters: 5_000, caloriesKcal: 364, avgHeartRateBpm: 151, timeZoneId: tzId, source: .demoFixture
            )
        ]
        let workoutDetails: [String: WorkoutDetail] = [
            runId: WorkoutDetail(
                workoutId: runId,
                steps: 5_420,
                avgPaceSecPerKm: 336,
                splits: [
                    WorkoutSplit(index: 1, durationMs: 342_000, distanceMeters: 1_000, avgPaceSecPerKm: 342, isAutoKm: true),
                    WorkoutSplit(index: 2, durationMs: 334_000, distanceMeters: 1_000, avgPaceSecPerKm: 334, isAutoKm: true),
                    WorkoutSplit(index: 3, durationMs: 338_000, distanceMeters: 1_000, avgPaceSecPerKm: 338, isAutoKm: true),
                    WorkoutSplit(index: 4, durationMs: 332_000, distanceMeters: 1_000, avgPaceSecPerKm: 332, isAutoKm: true),
                    WorkoutSplit(index: 5, durationMs: 334_000, distanceMeters: 1_000, avgPaceSecPerKm: 334, isAutoKm: true)
                ],
                routePoints: runRoute
            )
        ]

        // 7-day vitals + today's 24h HR curve
        let restingArr = [54, 55, 53, 56, 54, 57, 55]
        let avgArr = [72, 74, 70, 76, 73, 75, 71]
        let maxArr = [118, 134, 151, 121, 129, 138, 116]
        let hrvArr = [68, 64, 71, 61, 66, 59, 69]
        let spo2Arr = [97, 98, 96, 97, 98, 96, 97]
        let stressArr = [18, 24, 16, 29, 21, 27, 19]

        let vitals: [VitalsSummary] = (0..<7).map { daysAgo in
            let d = dateAt(daysAgo: daysAgo, hour: 21)
            let iso = DateUtils.isoDateString(from: d)
            return VitalsSummary(
                id: "demo-vitals-\(iso)", dateIso: iso, timestampEpochMs: ms(d), timeZoneId: tzId,
                avgHeartRateBpm: avgArr[daysAgo], restingHeartRateBpm: restingArr[daysAgo],
                minHeartRateBpm: restingArr[daysAgo] - 4, maxHeartRateBpm: maxArr[daysAgo],
                hrvMs: hrvArr[daysAgo], spo2Percent: spo2Arr[daysAgo], stressScore: stressArr[daysAgo],
                source: .demoFixture
            )
        }

        let todayIso = DateUtils.isoDateString(from: now)
        let hrCurve = [58, 55, 54, 56, 59, 64, 78, 96, 88, 76, 74, 79, 84, 77, 72, 75, 81, 118, 94, 76, 68, 64, 60, 56]
        let heartRates: [HeartRateSample] = hrCurve.enumerated().map { hour, bpm in
            HeartRateSample(
                id: "demo-hr-\(todayIso)-\(hour)",
                dateIso: todayIso,
                timestampEpochMs: ms(dateAt(daysAgo: 0, hour: hour)),
                timeZoneId: tzId,
                bpm: bpm,
                source: .demoFixture
            )
        }

        // 7 nights of Sleep with Deep / Core / REM / Awake breakdown
        let sleepMins = [448, 412, 468, 395, 452, 430, 421]
        let sleepScores = [87, 79, 91, 74, 86, 82, 80]
        let sleepSessions: [SleepSession] = sleepMins.enumerated().map { daysAgo, totalMin in
            let wakeDate = dateAt(daysAgo: daysAgo, hour: 6, minute: 30)
            let wakeIso = DateUtils.isoDateString(from: wakeDate)
            let start = dateAt(daysAgo: daysAgo + 1, hour: 22, minute: 50)
            let end = start.addingTimeInterval(TimeInterval(totalMin * 60))
            let deep = Int(Double(totalMin) * 0.23)
            let rem = Int(Double(totalMin) * 0.21)
            let awake = Int(Double(totalMin) * 0.04)
            let light = max(30, totalMin - deep - rem - awake)
            return SleepSession(
                id: "demo-sleep-\(wakeIso)",
                dateIso: wakeIso,
                startEpochMs: ms(start),
                endEpochMs: ms(end),
                timeZoneId: tzId,
                totalDurationMinutes: totalMin - awake,
                deepMinutes: deep,
                lightMinutes: light,
                remMinutes: rem,
                awakeMinutes: awake,
                sleepScore: sleepScores[daysAgo],
                stages: [],
                source: .demoFixture
            )
        }

        // 7 Strength sessions across the trailing 4 weeks for heatmap, 7d muscle load & PR curve
        let benchWeights: [(Int, Double)] = [(1, 80), (5, 77.5), (9, 75), (14, 72.5), (20, 70)]
        var gymSessions: [GymSessionRecord] = benchWeights.enumerated().map { idx, pair in
            let (daysAgo, weight) = pair
            let startMs = ms(dateAt(daysAgo: daysAgo, hour: 18, minute: 0))
            let benchEntry = ExerciseLogEntry(
                exerciseId: "ex-bench-barbell", exerciseName: "Barbell Bench Press", primaryMuscle: .chest,
                sets: [
                    WorkoutSetLog(setNumber: 1, type: .warmup, reps: 10, weightKg: 40, completed: true),
                    WorkoutSetLog(setNumber: 2, type: .working, reps: 8, weightKg: weight, completed: true, isPr: idx == 0, rpe: 8),
                    WorkoutSetLog(setNumber: 3, type: .working, reps: 8, weightKg: weight, completed: true, rpe: 8.5),
                    WorkoutSetLog(setNumber: 4, type: .working, reps: 7, weightKg: weight, completed: true, rpe: 9)
                ]
            )
            let ohpEntry = ExerciseLogEntry(
                exerciseId: "ex-ohp-db", exerciseName: "Seated Dumbbell Press", primaryMuscle: .shoulders,
                sets: [
                    WorkoutSetLog(setNumber: 1, type: .working, reps: 10, weightKg: 20, completed: true),
                    WorkoutSetLog(setNumber: 2, type: .working, reps: 10, weightKg: 20, completed: true),
                    WorkoutSetLog(setNumber: 3, type: .working, reps: 9, weightKg: 20, completed: true)
                ]
            )
            let triEntry = ExerciseLogEntry(
                exerciseId: "ex-tricep-pushdown", exerciseName: "Cable Rope Pushdown", primaryMuscle: .triceps,
                sets: [
                    WorkoutSetLog(setNumber: 1, type: .working, reps: 12, weightKg: 25, completed: true),
                    WorkoutSetLog(setNumber: 2, type: .working, reps: 12, weightKg: 25, completed: true)
                ]
            )
            let entries = [benchEntry, ohpEntry, triEntry]
            return GymSessionRecord(
                workoutId: "demo-gym-push-\(idx)", title: "Push",
                startedAtEpochMs: startMs, durationMinutes: 52,
                entries: entries, totalVolumeKg: GymMath.sessionVolumeKg(entries),
                totalSets: GymMath.completedWorkingSets(entries), prCount: idx == 0 ? 1 : 0, routineId: "routine-push"
            )
        }

        // Pull + Legs sessions in the last 7 days so Muscle Map lights up evenly
        let pullEntries = [
            ExerciseLogEntry(exerciseId: "ex-lat-pulldown", exerciseName: "Lat Pulldown", primaryMuscle: .back, sets: (1...4).map { WorkoutSetLog(setNumber: $0, reps: 10, weightKg: 55, completed: true) }),
            ExerciseLogEntry(exerciseId: "ex-barbell-row", exerciseName: "Barbell Bent-Over Row", primaryMuscle: .back, sets: (1...3).map { WorkoutSetLog(setNumber: $0, reps: 8, weightKg: 65, completed: true) }),
            ExerciseLogEntry(exerciseId: "ex-db-curl", exerciseName: "Alternating Dumbbell Curl", primaryMuscle: .biceps, sets: (1...3).map { WorkoutSetLog(setNumber: $0, reps: 12, weightKg: 14, completed: true) })
        ]
        gymSessions.append(GymSessionRecord(
            workoutId: "demo-gym-pull-1", title: "Pull",
            startedAtEpochMs: ms(dateAt(daysAgo: 2, hour: 18, minute: 30)), durationMinutes: 48,
            entries: pullEntries, totalVolumeKg: GymMath.sessionVolumeKg(pullEntries),
            totalSets: GymMath.completedWorkingSets(pullEntries), prCount: 0, routineId: "routine-pull"
        ))

        let legEntries = [
            ExerciseLogEntry(exerciseId: "ex-back-squat", exerciseName: "Barbell Back Squat", primaryMuscle: .quads, sets: (1...4).map { WorkoutSetLog(setNumber: $0, reps: 6, weightKg: 100, completed: true, isPr: $0 == 1) }),
            ExerciseLogEntry(exerciseId: "ex-rdl", exerciseName: "Romanian Deadlift", primaryMuscle: .hamstrings, sets: (1...3).map { WorkoutSetLog(setNumber: $0, reps: 10, weightKg: 80, completed: true) }),
            ExerciseLogEntry(exerciseId: "ex-standing-calf", exerciseName: "Standing Calf Raise", primaryMuscle: .calves, sets: (1...3).map { WorkoutSetLog(setNumber: $0, reps: 15, weightKg: 60, completed: true) })
        ]
        gymSessions.append(GymSessionRecord(
            workoutId: "demo-gym-legs-1", title: "Legs",
            startedAtEpochMs: ms(dateAt(daysAgo: 4, hour: 17, minute: 45)), durationMinutes: 55,
            entries: legEntries, totalVolumeKg: GymMath.sessionVolumeKg(legEntries),
            totalSets: GymMath.completedWorkingSets(legEntries), prCount: 1, routineId: "routine-legs"
        ))

        // Body Composition trend (latest verified Dr Trust SSW526-style 532 Ω weigh-in)
        let weightPoints: [(Int, Double, String)] = [
            (0, 73.0, "Demo SSW526 · 532 Ω"),
            (4, 73.3, "Demo SSW526 · 534 Ω"),
            (8, 73.6, "Demo SSW526 · 536 Ω"),
            (13, 73.9, "Demo weigh-in"),
            (18, 74.2, "Demo weigh-in"),
            (24, 74.7, "Demo weigh-in")
        ]
        let bodyMeasures: [BodyMeasureEntry] = weightPoints.map { daysAgo, w, note in
            BodyMeasureEntry(id: "demo-bm-\(daysAgo)", dateEpochMs: ms(dateAt(daysAgo: daysAgo, hour: 7, minute: 30)), key: .weight, value: w, note: note)
        }

        let recoverySessions = [
            RecoverySessionRecord(id: "demo-rec-1", kind: .sauna, title: "Sauna 15 min", startedAtEpochMs: ms(dateAt(daysAgo: 1, hour: 19, minute: 30)), durationSeconds: 900),
            RecoverySessionRecord(id: "demo-rec-2", kind: .breathwork, title: "Box Breathing (4-4-4-4)", startedAtEpochMs: ms(dateAt(daysAgo: 3, hour: 22, minute: 15)), durationSeconds: 180)
        ]

        let journalEntries = [
            JournalEntry(id: "demo-j-1", epochMs: ms(dateAt(daysAgo: 1, hour: 20, minute: 0)), title: "Strong Push Session", body: "Bench felt snappy at 80 kg. Kept rests tight at 2 minutes and sleep quality helped a lot.", tags: ["strength", "pr"]),
            JournalEntry(id: "demo-j-2", epochMs: ms(dateAt(daysAgo: 3, hour: 8, minute: 0)), title: "Early Park 5K", body: "Cool morning air, even splits around 5:35/km. Legs recovered cleanly after stretching.", tags: ["run", "cardio"])
        ]

        return FixtureSet(
            activities: activities,
            workouts: workouts,
            workoutDetails: workoutDetails,
            heartRates: heartRates,
            vitals: vitals,
            sleepSessions: sleepSessions,
            gymSessions: gymSessions.sorted { $0.startedAtEpochMs > $1.startedAtEpochMs },
            bodyMeasures: bodyMeasures,
            recoverySessions: recoverySessions,
            journalEntries: journalEntries
        )
    }

    private static func buildHourlyDistribution(totalSteps: Int, seed: Int) -> [HourlySteps] {
        let weights = [0.0, 0.0, 0.0, 0.0, 0.0, 0.01, 0.04, 0.11, 0.10, 0.06, 0.05, 0.06, 0.08, 0.07, 0.05, 0.05, 0.07, 0.12, 0.07, 0.04, 0.02, 0.0, 0.0, 0.0]
        return weights.enumerated().compactMap { hour, w in
            guard w > 0 else { return nil }
            let jitter = 1.0 + Double(((hour + seed) % 3) - 1) * 0.08
            let count = max(0, Int((Double(totalSteps) * w * jitter).rounded()))
            return count > 0 ? HourlySteps(hour: hour, steps: count) : nil
        }
    }

    private static func buildLoopRoute(startEpochMs: Int64, baseLat: Double, baseLon: Double, points: Int) -> [RoutePoint] {
        (0..<points).map { i in
            let theta = (Double(i) / Double(points - 1)) * 2.0 * .pi
            let lat = baseLat + 0.0045 * sin(theta) + 0.0012 * sin(2 * theta)
            let lon = baseLon + 0.0055 * (1.0 - cos(theta)) * 0.5
            return RoutePoint(latitude: lat, longitude: lon, epochMs: startEpochMs + Int64(i * 60_000), accuracyMeters: 6.0)
        }
    }
}
