import XCTest
@testable import QoreHealth

final class QoreCoreTests: XCTestCase {
    func testBatteryCommandAndChecksum() {
        let req = QoreCommandFrames.buildBatteryRequest()
        XCTAssertEqual(req.count, 16)
        XCTAssertTrue(QoreCommandFrames.verifyFrame16(req))

        let rx = Data([0x03, 0x64, 0x00, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0x67])
        let reading = QoreCommandFrames.parseBatteryResponse(rx)
        XCTAssertEqual(reading?.percent, 100)
        XCTAssertEqual(reading?.isCharging, false)
    }

    func testActivityNoDataChecksumRule() {
        // Verified on real PFB94: (0x43 + 0xFF) & 0xFF = 0x42
        let frame = Data([0x43, 0xFF, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0x42])
        XCTAssertTrue(QoreCommandFrames.isActivityNoDataResponse(frame))
    }

    func testTodayTotalParser() {
        let frame = Data([0x48, 0x00, 0x07, 0x24, 0x00, 0x00, 0x00, 0x00, 0xDD, 0x68, 0x00, 0x04, 0x7F, 0x00, 0x2E, 0x69])
        let total = QoreCommandFrames.parseTodayTotal(frame)
        XCTAssertEqual(total?.steps, 1828)
        XCTAssertEqual(total?.caloriesCal, 56_680)
        XCTAssertEqual(total?.distanceMeters, 1151)
    }

    func testCrc16ModbusEmptySleepReply() {
        let crc = QoreCommandFrames.crc16Modbus([0x00])
        XCTAssertEqual(crc, 0x40BF)
    }

    func testStandardSigHeartRateParser() {
        // Flags: 0x10 (RR present), 8-bit BPM = 72, 2 RR intervals
        let data = Data([0x10, 72, 0x00, 0x04, 0x00, 0x04])
        let parsed = StandardSigParsers.parseHeartRateMeasurement(data)
        XCTAssertEqual(parsed?.bpm, 72)
        XCTAssertEqual(parsed?.rrMs.count, 2)
    }

    func testEpley1RmAndPlateLoader() {
        let e1 = GymMath.estimate1RmKg(weightKg: 100, reps: 5)
        XCTAssertEqual(e1, 116.67, accuracy: 0.1)

        let plates = GymMath.computePlatesPerSide(targetWeight: 100, barWeight: 20, unit: .kg)
        XCTAssertEqual(plates, [25, 15])
    }

    func testBatteryEstimatorDischargingSegment() {
        let base: Int64 = 1_700_000_000_000
        let samples = [
            BatterySample(timestampEpochMs: base, percent: 80, isCharging: false),
            BatterySample(timestampEpochMs: base + 10 * 3_600_000, percent: 70, isCharging: false)
        ]
        let est = BatteryEstimator.estimate(samples: samples, currentPercent: 70, isCharging: false, nowEpochMs: base + 10 * 3_600_000)
        if case let .remaining(hours, rate, _, _, _, drop) = est {
            XCTAssertEqual(drop, 10)
            XCTAssertEqual(rate, 1.0, accuracy: 0.01)
            XCTAssertEqual(hours, 70.0, accuracy: 0.5)
        } else {
            XCTFail("Expected .remaining estimate")
        }
    }

    func testCalculatorsSuite() {
        let bmi = GymCalculators.bmi(weightKg: 70, heightCm: 175)
        XCTAssertEqual(bmi.value, 22.86, accuracy: 0.1)
        let tdee = GymCalculators.tdee(isMale: true, weightKg: 75, heightCm: 180, ageYears: 26)
        XCTAssertGreaterThan(tdee.maintenanceKcal, tdee.bmrKcal)
    }

    func testDrTrustSsw526FramesAndImpedance() {
        let cases: [(String, Double)] = [
            ("ac2700691e40000000000000000000000003d51f", 73.30),
            ("ac2700691d5a000000000000000000000003d518", 73.05),
            ("ac2700691d3c000000000000000000000003d51a", 73.00),
            ("ac2700691bb6000000000000000000000003d512", 72.65)
        ]
        for (hex, expected) in cases {
            let data = SmartScaleUuids.dataFromHex(hex)!
            let parsed = SmartScaleUuids.parseDrTrustSsw526Frame(data, timestampEpochMs: 1_700_000_000_000)
            XCTAssertNotNil(parsed)
            XCTAssertEqual(parsed!.weightKg, expected, accuracy: 0.001)
        }

        let locked = SmartScaleUuids.parseDrTrustSsw526Frame(
            SmartScaleUuids.dataFromHex("ac2780691ddc000000000000000000000003d51a")!,
            timestampEpochMs: 2_000
        )!
        XCTAssertTrue(locked.isStabilized)
        XCTAssertEqual(locked.weightKg, 73.20, accuracy: 0.001)

        let liveD6 = SmartScaleUuids.dataFromHex("ac2701000214000000000000000000000003d610")!
        XCTAssertEqual(SmartScaleUuids.parseDrTrustSsw526ImpedanceFrame(liveD6, currentWeightKg: 73.20), 532)

        // CoreBluetooth returns uppercase 4-char short UUIDs for 16-bit services.
        XCTAssertTrue(SmartScaleUuids.looksLikeSmartScale(name: nil, serviceUuids: ["FFB0"]))
        XCTAssertTrue(SmartScaleUuids.looksLikeSmartScale(name: nil, serviceUuids: ["181D"]))
        XCTAssertTrue(SmartScaleUuids.looksLikeSmartScale(name: "SSW526", serviceUuids: []))
        XCTAssertFalse(SmartScaleUuids.looksLikeSmartScale(name: "Pebble Qore", serviceUuids: ["FEE0"]))

        let cfg = SmartScaleUuids.buildDrTrustSsw526ConfigFrame(epochSeconds: 1_700_000_000, heightCm: 171, ageYears: 25, isMale: true, initialWeightKg: 73.0)
        XCTAssertEqual(cfg.count, 20)
        XCTAssertEqual(cfg[0], 0xAC)
        XCTAssertEqual(cfg[1], 0x27)
        XCTAssertEqual(cfg[18], 0xD0)
        var sum = 0
        for i in 2...16 { sum += Int(cfg[i]) }
        XCTAssertEqual(cfg[19], UInt8(sum & 0xFF))
    }

    func testSegal1988BodyCompositionAndStrictFiltering() {
        let ref = BodyCompositionMath.calculate(BodyCompositionInput(weightKg: 73.0, heightCm: 171.0, ageYears: 25, isMale: true, impedanceOhm: 532))!
        XCTAssertEqual(ref.bodyFatPercent, 17.45, accuracy: 0.25)
        XCTAssertEqual(ref.leanBodyMassKg, 60.26, accuracy: 0.3)
        XCTAssertEqual(ref.muscleMassKg, 57.25, accuracy: 0.3)
        XCTAssertEqual(ref.boneMassKg, 3.01, accuracy: 0.1)
        XCTAssertEqual(ref.bodyAge, 25)
        XCTAssertTrue(BodyCompositionMath.isDerivedBodyFatNote("BIA from 532 Ω"))
        XCTAssertFalse(BodyCompositionMath.isDerivedBodyFatNote("Logged via Body Composition"))

        let maxHr = HealthMath.estimateMaxHeartRate(ageYears: 30)
        XCTAssertEqual(maxHr, 190)
        XCTAssertEqual(HealthMath.heartRateZoneFor(bpm: 105, maxHrBpm: maxHr), .warmUp)
        XCTAssertEqual(HealthMath.heartRateZoneFor(bpm: 120, maxHrBpm: maxHr), .easy)
        XCTAssertEqual(HealthMath.heartRateZoneFor(bpm: 142, maxHrBpm: maxHr), .aerobic)
        XCTAssertEqual(HealthMath.heartRateZoneFor(bpm: 160, maxHrBpm: maxHr), .threshold)
        XCTAssertEqual(HealthMath.heartRateZoneFor(bpm: 175, maxHrBpm: maxHr), .peak)

        let gymOnly = [ExerciseDef(id: "e1", name: "Bench", primaryMuscle: .chest, equipment: .barbell)]
        XCTAssertTrue(GymMath.buildMuscleFocusExercises(selectedMuscles: [.chest], catalog: gymOnly, allowedEquipment: EquipmentPlace.bodyweight.allowed).isEmpty)
    }

    #if DEBUG
    func testDemoFixturesAreTaggedAndCleanlyRemovable() async {
        let fixtures = DemoFixtureProvider.generate()
        XCTAssertEqual(fixtures.activities.count, 14)
        XCTAssertTrue(fixtures.activities.allSatisfy { $0.source == .demoFixture && $0.id.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.workouts.allSatisfy { $0.source == .demoFixture && $0.id.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.workoutDetails.keys.allSatisfy { $0.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.heartRates.allSatisfy { $0.source == .demoFixture && $0.id.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.vitals.allSatisfy { $0.source == .demoFixture && $0.id.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.sleepSessions.allSatisfy { $0.source == .demoFixture && $0.id.hasPrefix("demo-") })
        XCTAssertEqual(fixtures.gymSessions.count, 7)
        XCTAssertTrue(fixtures.gymSessions.allSatisfy { $0.workoutId.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.bodyMeasures.allSatisfy { $0.id.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.recoverySessions.allSatisfy { $0.id.hasPrefix("demo-") })
        XCTAssertTrue(fixtures.journalEntries.allSatisfy { $0.id.hasPrefix("demo-") })

        await MainActor.run {
            let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("qore-test-\(UUID().uuidString)", isDirectory: true)
            defer { try? FileManager.default.removeItem(at: tempDir) }
            let store = QoreStore(persistenceDirectory: tempDir)
            let realActivity = ActivityRecord(
                id: "real-activity-1",
                timestampEpochMs: 1_700_000_000_000,
                timeZoneId: TimeZone.current.identifier,
                dateIso: "2023-11-14",
                steps: 4_200,
                distanceMeters: 3_100,
                caloriesKcal: 180,
                activeMinutes: 35,
                hourlyBreakdown: [],
                source: .manual
            )
            store.state.activities = [realActivity]
            store.setDemoMode(true)
            XCTAssertTrue(store.isDemoModeEnabled)
            XCTAssertEqual(store.state.activities.count, 15)
            XCTAssertEqual(store.state.gymSessions.count, 7)
            store.setDemoMode(false)
            XCTAssertFalse(store.isDemoModeEnabled)
            XCTAssertEqual(store.state.activities, [realActivity])
            XCTAssertTrue(store.state.gymSessions.isEmpty)
            XCTAssertTrue(store.state.workoutDetails.isEmpty)
        }
    }
    #endif

    func testRealActivityTakesPrecedenceOverDemoFixture() {
        let real = ActivityRecord(
            id: "ble-1",
            timestampEpochMs: 1_700_000_000_000,
            timeZoneId: TimeZone.current.identifier,
            dateIso: "2026-12-30",
            steps: 5_000,
            distanceMeters: 3_700,
            caloriesKcal: 210,
            activeMinutes: 42,
            hourlyBreakdown: [],
            source: .deviceBLE
        )
        let demo = ActivityRecord(
            id: "demo-1",
            timestampEpochMs: 1_700_000_000_100,
            timeZoneId: TimeZone.current.identifier,
            dateIso: "2026-12-30",
            steps: 8_290,
            distanceMeters: 6_100,
            caloriesKcal: 340,
            activeMinutes: 76,
            hourlyBreakdown: [],
            source: .demoFixture
        )
        let merged = HealthMath.mergeActivitiesByDate([demo, real])
        XCTAssertEqual(merged.count, 1)
        XCTAssertEqual(merged.first?.source, .deviceBLE)
        XCTAssertEqual(merged.first?.steps, 5_000)
    }

    func testNutritionParserOfflineAndSharedSnapshot() throws {
        let raw = """
        - Chicken bowl: 540 kcal, 45g protein, 50g carbs, 16g fat
        • Greek yogurt - 180 cal, 18g P, 14g C, 4g F
        Ignore lines without calories
        """
        let parsed = NutritionParser.parseMealTextOffline(raw)
        XCTAssertEqual(parsed.count, 2)
        XCTAssertEqual(parsed[0].name, "Chicken bowl")
        XCTAssertEqual(parsed[0].caloriesKcal, 540)
        XCTAssertEqual(parsed[0].proteinGrams, 45, accuracy: 0.01)
        XCTAssertEqual(parsed[0].carbsGrams, 50, accuracy: 0.01)
        XCTAssertEqual(parsed[0].fatGrams, 16, accuracy: 0.01)
        XCTAssertEqual(parsed[1].caloriesKcal, 180)
        XCTAssertEqual(parsed[1].proteinGrams, 18, accuracy: 0.01)

        // Legacy persisted JSON missing newly added keys must decode cleanly.
        let legacyJson = Data(#"{"hasCompletedOnboarding":true,"deloadPercent":20}"#.utf8)
        let decodedLegacy = try JSONDecoder().decode(PersistedAppState.self, from: legacyJson)
        XCTAssertTrue(decodedLegacy.hasCompletedOnboarding)
        XCTAssertEqual(decodedLegacy.deloadPercent, 20)
        XCTAssertTrue(decodedLegacy.backgroundSyncEnabled)
        XCTAssertTrue(decodedLegacy.nutritionLogs.isEmpty)

        // Shared snapshot round-trip encoding for WidgetKit & Watch.
        let snapshot = QoreSharedSnapshot(
            updatedAtEpochMs: 1_700_000_000_000,
            dateIso: "2026-12-30",
            steps: 7_450,
            stepGoal: 10_000,
            caloriesKcal: 320,
            calorieGoal: 500,
            sleepMinutes: 430,
            sleepGoalMinutes: 480,
            avgHeartRateBpm: 68,
            restingHeartRateBpm: 58,
            spo2Percent: 98,
            hrvMs: 42,
            batteryPercent: 74,
            isCharging: false,
            deviceName: "Pebble Qore",
            streakDays: 5
        )
        let data = try JSONEncoder().encode(snapshot)
        let roundTrip = try JSONDecoder().decode(QoreSharedSnapshot.self, from: data)
        XCTAssertEqual(roundTrip, snapshot)
    }
}
