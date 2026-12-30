import Foundation
import Observation

struct PersistedAppState: Codable {
    var hasCompletedOnboarding: Bool = false
    var goals: UserGoals = UserGoals()
    var reminders: ReminderPrefs = ReminderPrefs()
    var themeMode: ThemeMode = .system
    var weightUnit: WeightUnit = .kg
    var equipmentPlace: EquipmentPlace = .all
    var trainingScheduleMode: TrainingScheduleMode = .fixedWeek
    var effortScale: EffortScale = .rpe
    var deloadPercent: Int = 15
    var voiceCoachEnabled: Bool = false
    var calcHeightCm: Int = 175
    var calcAge: Int = 26
    var calcIsMale: Bool = true
    var targetWeightKg: Double?
    var manualTrainingGoal: BodyTrainingGoal?
    var pairedScaleAddress: String?
    var pairedScaleName: String?
    var demoModeEnabled: Bool?
    var activePlaceId: String?
    var pairedDevice: PairedDeviceInfo?
    var batteryHistory: [BatterySample] = []

    var activities: [ActivityRecord] = []
    var workouts: [WorkoutSession] = []
    var workoutDetails: [String: WorkoutDetail] = [:]
    var heartRateSamples: [HeartRateSample] = []
    var vitalsSummaries: [VitalsSummary] = []
    var sleepSessions: [SleepSession] = []
    var syncCheckpoints: [SyncCheckpoint] = []

    var customExercises: [ExerciseDef] = []
    var favouriteExerciseIds: Set<String> = []
    var routines: [RoutineDef] = GymProgramsCatalog.starterRoutines
    var weeklyPlan: [Weekday: String] = [:]
    var gymSessions: [GymSessionRecord] = []
    var customPlaces: [CustomPlace] = []
    var circuits: [CircuitDef] = GymProgramsCatalog.starterCircuits
    var recoverySessions: [RecoverySessionRecord] = []
    var bodyMeasures: [BodyMeasureEntry] = []
    var progressPhotos: [ProgressPhotoEntry] = []
    var journalEntries: [JournalEntry] = []

    var backgroundSyncEnabled: Bool = true
    var nutritionLogs: [NutritionFoodLog] = []
    var waterMlByDate: [String: Int] = [:]
    var supplements: [SupplementDef] = []
    var supplementsLastResetDateIso: String?
    var fastingStartEpochMs: Int64?

    var activeGymDraft: LiveGymSessionState?
    var activeWorkoutDraft: LiveWorkoutState?

    init() {}

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        hasCompletedOnboarding = try c.decodeIfPresent(Bool.self, forKey: .hasCompletedOnboarding) ?? false
        goals = try c.decodeIfPresent(UserGoals.self, forKey: .goals) ?? UserGoals()
        reminders = try c.decodeIfPresent(ReminderPrefs.self, forKey: .reminders) ?? ReminderPrefs()
        themeMode = try c.decodeIfPresent(ThemeMode.self, forKey: .themeMode) ?? .system
        weightUnit = try c.decodeIfPresent(WeightUnit.self, forKey: .weightUnit) ?? .kg
        equipmentPlace = try c.decodeIfPresent(EquipmentPlace.self, forKey: .equipmentPlace) ?? .all
        trainingScheduleMode = try c.decodeIfPresent(TrainingScheduleMode.self, forKey: .trainingScheduleMode) ?? .fixedWeek
        effortScale = try c.decodeIfPresent(EffortScale.self, forKey: .effortScale) ?? .rpe
        deloadPercent = try c.decodeIfPresent(Int.self, forKey: .deloadPercent) ?? 15
        voiceCoachEnabled = try c.decodeIfPresent(Bool.self, forKey: .voiceCoachEnabled) ?? false
        calcHeightCm = try c.decodeIfPresent(Int.self, forKey: .calcHeightCm) ?? 175
        calcAge = try c.decodeIfPresent(Int.self, forKey: .calcAge) ?? 26
        calcIsMale = try c.decodeIfPresent(Bool.self, forKey: .calcIsMale) ?? true
        targetWeightKg = try c.decodeIfPresent(Double.self, forKey: .targetWeightKg)
        manualTrainingGoal = try c.decodeIfPresent(BodyTrainingGoal.self, forKey: .manualTrainingGoal)
        pairedScaleAddress = try c.decodeIfPresent(String.self, forKey: .pairedScaleAddress)
        pairedScaleName = try c.decodeIfPresent(String.self, forKey: .pairedScaleName)
        demoModeEnabled = try c.decodeIfPresent(Bool.self, forKey: .demoModeEnabled)
        activePlaceId = try c.decodeIfPresent(String.self, forKey: .activePlaceId)
        pairedDevice = try c.decodeIfPresent(PairedDeviceInfo.self, forKey: .pairedDevice)
        batteryHistory = try c.decodeIfPresent([BatterySample].self, forKey: .batteryHistory) ?? []

        activities = try c.decodeIfPresent([ActivityRecord].self, forKey: .activities) ?? []
        workouts = try c.decodeIfPresent([WorkoutSession].self, forKey: .workouts) ?? []
        workoutDetails = try c.decodeIfPresent([String: WorkoutDetail].self, forKey: .workoutDetails) ?? [:]
        heartRateSamples = try c.decodeIfPresent([HeartRateSample].self, forKey: .heartRateSamples) ?? []
        vitalsSummaries = try c.decodeIfPresent([VitalsSummary].self, forKey: .vitalsSummaries) ?? []
        sleepSessions = try c.decodeIfPresent([SleepSession].self, forKey: .sleepSessions) ?? []
        syncCheckpoints = try c.decodeIfPresent([SyncCheckpoint].self, forKey: .syncCheckpoints) ?? []

        customExercises = try c.decodeIfPresent([ExerciseDef].self, forKey: .customExercises) ?? []
        favouriteExerciseIds = try c.decodeIfPresent(Set<String>.self, forKey: .favouriteExerciseIds) ?? []
        routines = try c.decodeIfPresent([RoutineDef].self, forKey: .routines) ?? GymProgramsCatalog.starterRoutines
        weeklyPlan = try c.decodeIfPresent([Weekday: String].self, forKey: .weeklyPlan) ?? [:]
        gymSessions = try c.decodeIfPresent([GymSessionRecord].self, forKey: .gymSessions) ?? []
        customPlaces = try c.decodeIfPresent([CustomPlace].self, forKey: .customPlaces) ?? []
        circuits = try c.decodeIfPresent([CircuitDef].self, forKey: .circuits) ?? GymProgramsCatalog.starterCircuits
        recoverySessions = try c.decodeIfPresent([RecoverySessionRecord].self, forKey: .recoverySessions) ?? []
        bodyMeasures = try c.decodeIfPresent([BodyMeasureEntry].self, forKey: .bodyMeasures) ?? []
        progressPhotos = try c.decodeIfPresent([ProgressPhotoEntry].self, forKey: .progressPhotos) ?? []
        journalEntries = try c.decodeIfPresent([JournalEntry].self, forKey: .journalEntries) ?? []

        backgroundSyncEnabled = try c.decodeIfPresent(Bool.self, forKey: .backgroundSyncEnabled) ?? true
        nutritionLogs = try c.decodeIfPresent([NutritionFoodLog].self, forKey: .nutritionLogs) ?? []
        waterMlByDate = try c.decodeIfPresent([String: Int].self, forKey: .waterMlByDate) ?? [:]
        supplements = try c.decodeIfPresent([SupplementDef].self, forKey: .supplements) ?? []
        supplementsLastResetDateIso = try c.decodeIfPresent(String.self, forKey: .supplementsLastResetDateIso)
        fastingStartEpochMs = try c.decodeIfPresent(Int64.self, forKey: .fastingStartEpochMs)

        activeGymDraft = try c.decodeIfPresent(LiveGymSessionState.self, forKey: .activeGymDraft)
        activeWorkoutDraft = try c.decodeIfPresent(LiveWorkoutState.self, forKey: .activeWorkoutDraft)
    }
}

@MainActor
@Observable
final class QoreStore {
    var state = PersistedAppState()
    var bundledExercises: [ExerciseDef] = GymProgramsCatalog.starterExercises
    var todayIso: String = DateUtils.isoDateString()

    // Ephemeral UI / Navigation state
    var selectedTab: AppTab = .summary
    var toastMessage: String?
    var showActiveGymSheet: Bool = false
    var showActiveWorkoutSheet: Bool = false
    var showWorkoutSetupSheet: Bool = false
    var pendingWorkoutSummary: (session: WorkoutSession, detail: WorkoutDetail)?
    var newlyUnlockedMedal: AwardBadge?

    enum AppTab: Int, CaseIterable, Identifiable {
        case summary, activity, workouts, tools, settings
        var id: Int { rawValue }
    }

    private let fileURL: URL
    private let photosDirectoryURL: URL
    private let encoder: JSONEncoder
    private let decoder: JSONDecoder
    private var saveWorkItem: DispatchWorkItem?

    init(persistenceDirectory: URL? = nil) {
        let folder: URL
        if let persistenceDirectory {
            folder = persistenceDirectory
        } else {
            let appSupport = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
                ?? FileManager.default.temporaryDirectory
            folder = appSupport.appendingPathComponent("QoreHealth", isDirectory: true)
        }
        self.photosDirectoryURL = folder.appendingPathComponent("ProgressPhotos", isDirectory: true)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        try? FileManager.default.createDirectory(at: self.photosDirectoryURL, withIntermediateDirectories: true)
        self.fileURL = folder.appendingPathComponent("qore_store_v1.json")

        let enc = JSONEncoder()
        enc.outputFormatting = [.sortedKeys]
        self.encoder = enc
        self.decoder = JSONDecoder()

        loadFromDisk()
        ensureSupplementsRolledOver()
        loadBundledExercisesAsync()
        publishSharedSnapshot()
    }

    var allExercises: [ExerciseDef] {
        (state.customExercises + bundledExercises).sorted {
            $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending
        }
    }

    var todayActivity: ActivityRecord? {
        let merged = HealthMath.mergeActivitiesByDate(state.activities)
        return merged.first { $0.dateIso == todayIso }
    }

    var todayVitals: VitalsSummary? {
        state.vitalsSummaries.first { $0.dateIso == todayIso }
    }

    var todaySleep: SleepSession? {
        let matches = state.sleepSessions.filter { $0.dateIso == todayIso }
        return HealthMath.selectBestSleepSession(matches)
    }

    var todayHeartRateSamples: [HeartRateSample] {
        state.heartRateSamples
            .filter { $0.dateIso == todayIso }
            .sorted { $0.timestampEpochMs < $1.timestampEpochMs }
    }

    var stepStreakDays: Int {
        HealthMath.currentStepStreak(activities: state.activities, dailyGoal: state.goals.dailySteps, todayIso: todayIso)
    }

    var sleepStreakDays: Int {
        HealthMath.currentSleepStreak(sessions: state.sleepSessions, goalMinutes: state.goals.dailySleepMinutes, todayIso: todayIso)
    }

    var personalBestSteps: Int {
        HealthMath.personalBestSteps(activities: state.activities)
    }

    var plannedRestDays: Set<Weekday> {
        guard state.trainingScheduleMode == .fixedWeek, !state.weeklyPlan.isEmpty else { return [] }
        return Set(Weekday.allCases.filter { state.weeklyPlan[$0] == nil })
    }

    var batteryEstimate: BatteryEstimate {
        BatteryEstimator.estimate(
            samples: state.batteryHistory,
            currentPercent: state.pairedDevice?.batteryPercent,
            isCharging: state.pairedDevice?.isCharging ?? false,
            nowEpochMs: DateUtils.nowEpochMs()
        )
    }

    var activePlace: CustomPlace? {
        guard let id = state.activePlaceId else { return nil }
        return state.customPlaces.first { $0.id == id }
    }

    var activeEquipmentFilter: Set<EquipmentType>? {
        if let place = activePlace { return place.allowedEquipment }
        return state.equipmentPlace == .all ? nil : state.equipmentPlace.allowed
    }

    var todayRoutine: RoutineDef? {
        if state.trainingScheduleMode == .rotation {
            return GymMath.resolveNextRotationRoutine(routines: state.routines, sessions: state.gymSessions)
        }
        let today = Weekday.from(date: Date())
        if let rid = state.weeklyPlan[today] {
            return state.routines.first { $0.id == rid }
        }
        return state.routines.first
    }

    var latestWeightEntry: BodyMeasureEntry? {
        state.bodyMeasures
            .filter { $0.key == .weight }
            .max(by: { $0.dateEpochMs < $1.dateEpochMs })
    }

    var latestDirectBodyFatPercent: Double? {
        state.bodyMeasures
            .filter { $0.key == .bodyFat && !BodyCompositionMath.isDerivedBodyFatNote($0.note) }
            .max(by: { $0.dateEpochMs < $1.dateEpochMs })?.value
    }

    func latestBodyCompositionReport() -> BodyCompositionReport? {
        guard let weightEntry = latestWeightEntry else { return nil }
        let imp = BodyCompositionMath.parseImpedanceFromNote(weightEntry.note)
        return BodyCompositionMath.calculate(BodyCompositionInput(
            weightKg: weightEntry.value,
            heightCm: Double(state.calcHeightCm),
            ageYears: state.calcAge,
            isMale: state.calcIsMale,
            impedanceOhm: imp,
            knownBodyFatPercent: imp == nil ? latestDirectBodyFatPercent : nil,
            targetWeightKg: state.targetWeightKg
        ))
    }

    func workoutRecommendation() -> BodyWorkoutRecommendation? {
        if let report = latestBodyCompositionReport() {
            return BodyCompositionMath.recommendWorkout(
                report: report,
                routines: state.routines,
                exercises: allExercises,
                equipmentPlace: state.equipmentPlace,
                todayRoutine: todayRoutine,
                goalOverride: state.manualTrainingGoal,
                weightUnit: state.weightUnit
            )
        }
        if let goal = state.manualTrainingGoal {
            return BodyCompositionMath.recommendForGoalOnly(
                goal: goal,
                routines: state.routines,
                exercises: allExercises,
                equipmentPlace: state.equipmentPlace,
                todayRoutine: todayRoutine
            )
        }
        return nil
    }

    func recordSmartScaleReading(_ reading: SmartScaleReading) {
        let note = reading.impedanceOhm.map { "SSW526 · \($0) Ω" } ?? reading.sourceProtocol
        let entry = BodyMeasureEntry(
            id: "scale-\(reading.timestampEpochMs)",
            dateEpochMs: reading.timestampEpochMs,
            key: .weight,
            value: reading.weightKg,
            note: note
        )
        state.bodyMeasures.removeAll {
            $0.key == .weight && abs($0.dateEpochMs - reading.timestampEpochMs) < 90_000 && $0.note.contains("SSW526")
        }
        state.bodyMeasures.insert(entry, at: 0)
        state.bodyMeasures.sort { $0.dateEpochMs > $1.dateEpochMs }
        save()
        let wDisplay = String(format: "%.2f %@", GymMath.kgToDisplay(reading.weightKg, unit: state.weightUnit), state.weightUnit.label)
        showToast("Weigh-in saved: \(wDisplay)")
    }

    // MARK: - Persistence

    private func loadFromDisk() {
        guard let data = try? Data(contentsOf: fileURL),
              let decoded = try? decoder.decode(PersistedAppState.self, from: data) else {
            return
        }
        self.state = decoded
        #if !DEBUG
        let hadDemo = state.demoModeEnabled == true
            || state.activities.contains { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
            || state.workouts.contains { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
            || state.gymSessions.contains { $0.workoutId.hasPrefix("demo-") }
            || state.bodyMeasures.contains { $0.id.hasPrefix("demo-") }
            || state.sleepSessions.contains { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
            || state.vitalsSummaries.contains { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
        if hadDemo {
            removeDemoFixtures()
            state.demoModeEnabled = nil
            save()
        }
        #endif
    }

    func save() {
        saveWorkItem?.cancel()
        let snapshot = self.state
        let url = self.fileURL
        let enc = self.encoder
        let shared = makeSharedSnapshot()
        let item = DispatchWorkItem {
            if let data = try? enc.encode(snapshot) {
                try? data.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
            }
            QoreSharedSnapshotStore.save(shared, reloadWidgets: true)
        }
        saveWorkItem = item
        DispatchQueue.global(qos: .utility).asyncAfter(deadline: .now() + 0.12, execute: item)
        WatchConnectivityManager.shared.pushSnapshot(shared)
    }

    func makeSharedSnapshot() -> QoreSharedSnapshot {
        let act = todayActivity
        let vit = todayVitals
        let slp = todaySleep
        return QoreSharedSnapshot(
            updatedAtEpochMs: DateUtils.nowEpochMs(),
            dateIso: todayIso,
            steps: act?.steps ?? 0,
            stepGoal: max(1, state.goals.dailySteps),
            caloriesKcal: act?.caloriesKcal ?? 0,
            calorieGoal: max(1, state.goals.dailyCaloriesKcal),
            sleepMinutes: slp?.totalDurationMinutes,
            sleepGoalMinutes: max(1, state.goals.dailySleepMinutes),
            avgHeartRateBpm: vit?.avgHeartRateBpm,
            restingHeartRateBpm: vit?.restingHeartRateBpm,
            spo2Percent: vit?.spo2Percent,
            hrvMs: vit?.hrvMs,
            batteryPercent: state.pairedDevice?.batteryPercent,
            isCharging: state.pairedDevice?.isCharging ?? false,
            deviceName: state.pairedDevice?.name,
            streakDays: stepStreakDays
        )
    }

    func publishSharedSnapshot() {
        let shared = makeSharedSnapshot()
        QoreSharedSnapshotStore.save(shared, reloadWidgets: true)
        WatchConnectivityManager.shared.pushSnapshot(shared)
    }

    func refreshTodayDate() {
        let nowIso = DateUtils.isoDateString()
        if nowIso != todayIso {
            todayIso = nowIso
            ensureSupplementsRolledOver()
            publishSharedSnapshot()
        }
    }

    // MARK: - Nutrition (Beta)

    var todayNutritionLogs: [NutritionFoodLog] {
        state.nutritionLogs.filter { $0.dateIso == todayIso }
    }

    var todayWaterMl: Int {
        state.waterMlByDate[todayIso] ?? 0
    }

    var todayNutritionSummary: NutritionSummary {
        let logs = todayNutritionLogs
        return NutritionSummary(
            dateIso: todayIso,
            caloriesKcal: logs.reduce(0) { $0 + $1.caloriesKcal },
            proteinGrams: logs.reduce(0) { $0 + $1.proteinGrams },
            carbsGrams: logs.reduce(0) { $0 + $1.carbsGrams },
            fatGrams: logs.reduce(0) { $0 + $1.fatGrams },
            waterMl: todayWaterMl
        )
    }

    func ensureSupplementsRolledOver() {
        guard state.supplementsLastResetDateIso != todayIso else { return }
        if state.supplementsLastResetDateIso != nil {
            for idx in state.supplements.indices {
                state.supplements[idx].takenToday = false
            }
        }
        state.supplementsLastResetDateIso = todayIso
    }

    func addNutritionFood(
        name: String,
        slot: MealSlot,
        caloriesKcal: Int,
        proteinGrams: Double,
        carbsGrams: Double,
        fatGrams: Double
    ) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, caloriesKcal > 0 else { return }
        let entry = NutritionFoodLog(
            id: "food-\(DateUtils.nowEpochMs())-\(UUID().uuidString.prefix(6))",
            dateIso: todayIso,
            slot: slot,
            name: trimmed,
            caloriesKcal: caloriesKcal,
            proteinGrams: max(0, proteinGrams),
            carbsGrams: max(0, carbsGrams),
            fatGrams: max(0, fatGrams)
        )
        state.nutritionLogs.insert(entry, at: 0)
        save()
        showToast("Added \(trimmed)")
    }

    func deleteNutritionFood(_ id: String) {
        state.nutritionLogs.removeAll { $0.id == id }
        save()
    }

    func parseAndAddMealText(_ rawText: String, slot: MealSlot) {
        let items = NutritionParser.parseMealTextOffline(rawText)
        guard !items.isEmpty else {
            showToast("No calories found — e.g. 'Bowl: 540 kcal, 45g protein'")
            return
        }
        for item in items {
            let entry = NutritionFoodLog(
                id: "food-\(DateUtils.nowEpochMs())-\(UUID().uuidString.prefix(6))",
                dateIso: todayIso,
                slot: slot,
                name: item.name,
                caloriesKcal: item.caloriesKcal,
                proteinGrams: item.proteinGrams,
                carbsGrams: item.carbsGrams,
                fatGrams: item.fatGrams
            )
            state.nutritionLogs.insert(entry, at: 0)
        }
        save()
        showToast("Added \(items.count) item\(items.count == 1 ? "" : "s")")
    }

    func addWater(ml: Int) {
        let updated = max(0, todayWaterMl + ml)
        state.waterMlByDate[todayIso] = updated
        save()
    }

    func saveSupplement(name: String, doseLabel: String, stockCount: Int = 30) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let dose = doseLabel.trimmingCharacters(in: .whitespacesAndNewlines)
        let def = SupplementDef(
            id: "supp-\(DateUtils.nowEpochMs())-\(UUID().uuidString.prefix(6))",
            name: trimmed,
            doseLabel: dose.isEmpty ? "1 serving" : dose,
            stockCount: max(0, stockCount),
            takenToday: false
        )
        state.supplements.append(def)
        save()
    }

    func toggleSupplement(_ id: String) {
        ensureSupplementsRolledOver()
        guard let idx = state.supplements.firstIndex(where: { $0.id == id }) else { return }
        let next = !state.supplements[idx].takenToday
        state.supplements[idx].takenToday = next
        if next && state.supplements[idx].stockCount > 0 {
            state.supplements[idx].stockCount -= 1
        } else if !next {
            state.supplements[idx].stockCount += 1
        }
        save()
    }

    func deleteSupplement(_ id: String) {
        state.supplements.removeAll { $0.id == id }
        save()
    }

    func setFastingStart(_ epochMs: Int64?) {
        state.fastingStartEpochMs = epochMs
        save()
    }

    private func loadBundledExercisesAsync() {
        Task.detached(priority: .userInitiated) {
            guard let url = Bundle.main.url(forResource: "exercises", withExtension: "json"),
                  let data = try? Data(contentsOf: url),
                  let loaded = try? JSONDecoder().decode([ExerciseDef].self, from: data),
                  !loaded.isEmpty else {
                return
            }
            var byId: [String: ExerciseDef] = [:]
            for ex in GymProgramsCatalog.starterExercises { byId[ex.id] = ex }
            for ex in loaded {
                if byId[ex.id] == nil { byId[ex.id] = ex }
            }
            let merged = Array(byId.values).sorted { $0.name.localizedCaseInsensitiveCompare($1.name) == .orderedAscending }
            await MainActor.run {
                self.bundledExercises = merged
            }
        }
    }

    // MARK: - Data Mutations

    func showToast(_ message: String) {
        toastMessage = message
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: 2_800_000_000)
            if self.toastMessage == message {
                self.toastMessage = nil
            }
        }
    }

    func logManualSteps(steps: Int, dateIso: String? = nil) {
        guard steps > 0 else { return }
        let targetDate = dateIso ?? todayIso
        let existingIdx = state.activities.firstIndex { $0.dateIso == targetDate && $0.source == .manual }
        let hour = Calendar.current.component(.hour, from: Date())
        let estDistance = Double(steps) * 0.72
        let estKcal = Int((Double(steps) * 0.04).rounded())
        let estActive = max(1, steps / 110)

        if let idx = existingIdx {
            var rec = state.activities[idx]
            rec.steps += steps
            rec.distanceMeters += estDistance
            rec.caloriesKcal += estKcal
            rec.activeMinutes += estActive
            if let hIdx = rec.hourlyBreakdown.firstIndex(where: { $0.hour == hour }) {
                rec.hourlyBreakdown[hIdx].steps += steps
            } else {
                rec.hourlyBreakdown.append(HourlySteps(hour: hour, steps: steps))
            }
            state.activities[idx] = rec
        } else {
            let rec = ActivityRecord(
                id: "manual-\(targetDate)",
                timestampEpochMs: DateUtils.nowEpochMs(),
                timeZoneId: TimeZone.current.identifier,
                dateIso: targetDate,
                steps: steps,
                distanceMeters: estDistance,
                caloriesKcal: estKcal,
                activeMinutes: estActive,
                hourlyBreakdown: [HourlySteps(hour: hour, steps: steps)],
                source: .manual
            )
            state.activities.append(rec)
        }
        save()
        showToast("Added \(DateUtils.formatSteps(steps)) steps")
    }

    func logWorkout(_ session: WorkoutSession, detail: WorkoutDetail? = nil) {
        state.workouts.removeAll { $0.id == session.id }
        state.workouts.insert(session, at: 0)
        state.workouts.sort { $0.startEpochMs > $1.startEpochMs }
        if let detail {
            state.workoutDetails[session.id] = detail
        }
        save()
    }

    func upsertBleActivitySlots(_ slots: [QoreActivitySlot], todayTotal: QoreTodayTotal?) {
        guard !slots.isEmpty || todayTotal != nil else { return }
        let grouped = Dictionary(grouping: slots, by: \.dateIso)
        for (dateIso, daySlots) in grouped {
            var hourly: [Int: Int] = [:]
            var totalSteps = 0
            var totalCal = 0
            var totalDist = 0
            for s in daySlots {
                hourly[s.hour, default: 0] += s.steps
                totalSteps += s.steps
                totalCal += s.caloriesCal
                totalDist += s.distanceMeters
            }
            let activeMinutes = daySlots.filter { $0.steps >= 10 }.count * 15
            let rec = ActivityRecord(
                id: "ble-act-\(dateIso)",
                timestampEpochMs: DateUtils.nowEpochMs(),
                timeZoneId: TimeZone.current.identifier,
                dateIso: dateIso,
                steps: totalSteps,
                distanceMeters: Double(totalDist),
                caloriesKcal: totalCal / 1000,
                activeMinutes: activeMinutes,
                hourlyBreakdown: hourly.sorted { $0.key < $1.key }.map { HourlySteps(hour: $0.key, steps: $0.value) },
                source: .deviceBLE
            )
            state.activities.removeAll { $0.dateIso == dateIso && $0.source == .deviceBLE }
            state.activities.append(rec)
        }

        if let total = todayTotal {
            if let idx = state.activities.firstIndex(where: { $0.dateIso == todayIso && $0.source == .deviceBLE }) {
                state.activities[idx].steps = max(state.activities[idx].steps, total.steps)
                state.activities[idx].distanceMeters = max(state.activities[idx].distanceMeters, Double(total.distanceMeters))
                state.activities[idx].caloriesKcal = max(state.activities[idx].caloriesKcal, total.caloriesCal / 1000)
            } else {
                state.activities.append(ActivityRecord(
                    id: "ble-act-\(todayIso)",
                    timestampEpochMs: DateUtils.nowEpochMs(),
                    timeZoneId: TimeZone.current.identifier,
                    dateIso: todayIso,
                    steps: total.steps,
                    distanceMeters: Double(total.distanceMeters),
                    caloriesKcal: total.caloriesCal / 1000,
                    activeMinutes: 0,
                    hourlyBreakdown: [],
                    source: .deviceBLE
                ))
            }
        }
        save()
    }

    func upsertBleHeartRateLog(dateIso: String, samplesByFiveMinSlot: [Int: Int]) {
        guard let midnight = DateUtils.date(fromIso: dateIso) else { return }
        let baseMs = Int64(midnight.timeIntervalSince1970 * 1000.0)
        state.heartRateSamples.removeAll { $0.dateIso == dateIso && $0.source == .deviceBLE && $0.id.hasPrefix("ble-hr-log-") }

        var bpms: [Int] = []
        for (slot, bpm) in samplesByFiveMinSlot.sorted(by: { $0.key < $1.key }) {
            let ts = baseMs + Int64(slot * 5 * 60 * 1000)
            bpms.append(bpm)
            state.heartRateSamples.append(HeartRateSample(
                id: "ble-hr-log-\(dateIso)-\(slot)",
                dateIso: dateIso,
                timestampEpochMs: ts,
                timeZoneId: TimeZone.current.identifier,
                bpm: bpm,
                source: .deviceBLE
            ))
        }
        if !bpms.isEmpty {
            let avg = Int((Double(bpms.reduce(0, +)) / Double(bpms.count)).rounded())
            let sleep = state.sleepSessions.first { $0.dateIso == dateIso }
            let daySamples = state.heartRateSamples.filter { $0.dateIso == dateIso }
            let resting = HealthMath.estimateRestingHeartRate(samples: daySamples, sleepSession: sleep)
            upsertVitals(dateIso: dateIso, source: .deviceBLE) { v in
                v.avgHeartRateBpm = avg
                v.minHeartRateBpm = bpms.min()
                v.maxHeartRateBpm = bpms.max()
                if let resting { v.restingHeartRateBpm = resting }
            }
        }
        save()
    }

    func upsertBleVitalsSeries(dateIso: String, hrvAvg: Int?, stressAvg: Int?, spo2Avg: Int?) {
        upsertVitals(dateIso: dateIso, source: .deviceBLE) { v in
            if let hrvAvg { v.hrvMs = hrvAvg }
            if let stressAvg { v.stressScore = stressAvg }
            if let spo2Avg { v.spo2Percent = spo2Avg }
        }
        save()
    }

    func appendLiveHeartRateSample(bpm: Int, source: DataSource) {
        let nowMs = DateUtils.nowEpochMs()
        state.heartRateSamples.append(HeartRateSample(
            id: "live-hr-\(nowMs)",
            dateIso: todayIso,
            timestampEpochMs: nowMs,
            timeZoneId: TimeZone.current.identifier,
            bpm: bpm,
            source: source
        ))
        let dayBpms = state.heartRateSamples
            .filter { $0.dateIso == todayIso && $0.source == source }
            .map(\.bpm)
        let runningAvg = dayBpms.isEmpty ? bpm : Int((Double(dayBpms.reduce(0, +)) / Double(dayBpms.count)).rounded())
        upsertVitals(dateIso: todayIso, source: source) { v in
            v.avgHeartRateBpm = runningAvg
            v.minHeartRateBpm = min(v.minHeartRateBpm ?? bpm, bpm)
            v.maxHeartRateBpm = max(v.maxHeartRateBpm ?? bpm, bpm)
        }
        save()
    }

    func recordBatteryReading(percent: Int, isCharging: Bool) {
        let now = DateUtils.nowEpochMs()
        state.pairedDevice?.batteryPercent = percent
        state.pairedDevice?.isCharging = isCharging
        if let last = state.batteryHistory.last, now - last.timestampEpochMs < 60_000, last.percent == percent, last.isCharging == isCharging {
            return
        }
        state.batteryHistory.append(BatterySample(timestampEpochMs: now, percent: percent, isCharging: isCharging))
        if state.batteryHistory.count > 500 {
            state.batteryHistory.removeFirst(state.batteryHistory.count - 500)
        }
        save()
    }

    func recordSleepNights(_ nights: [QoreSleepNight], baseDateIso: String) {
        for night in nights {
            guard let dateIso = DateUtils.offsetIsoDate(baseDateIso, byDays: -night.daysAgo),
                  let wakeMidnight = DateUtils.date(fromIso: dateIso) else { continue }
            let startMs = Int64(wakeMidnight.timeIntervalSince1970 * 1000.0) + Int64(night.sleepStartMin * 60_000)
            let endMs = Int64(wakeMidnight.timeIntervalSince1970 * 1000.0) + Int64(night.sleepEndMin * 60_000)
            var deep = 0, light = 0, rem = 0, awake = 0
            var cursor = startMs
            var segments: [SleepStageSegment] = []
            for block in night.stages {
                let stageType: SleepStageType
                switch block.stage {
                case .deep: stageType = .deep; deep += block.durationMinutes
                case .light: stageType = .light; light += block.durationMinutes
                case .rem: stageType = .rem; rem += block.durationMinutes
                case .awake: stageType = .awake; awake += block.durationMinutes
                }
                let segEnd = cursor + Int64(block.durationMinutes * 60_000)
                segments.append(SleepStageSegment(stage: stageType, startEpochMs: cursor, endEpochMs: segEnd))
                cursor = segEnd
            }
            let totalAsleep = deep + light + rem
            let session = SleepSession(
                id: "ble-sleep-\(dateIso)-\(night.sleepStartMin)",
                dateIso: dateIso,
                startEpochMs: startMs,
                endEpochMs: max(endMs, cursor),
                timeZoneId: TimeZone.current.identifier,
                totalDurationMinutes: totalAsleep > 0 ? totalAsleep : max(1, Int((endMs - startMs) / 60_000)),
                deepMinutes: deep > 0 ? deep : nil,
                lightMinutes: light > 0 ? light : nil,
                remMinutes: rem > 0 ? rem : nil,
                awakeMinutes: awake > 0 ? awake : nil,
                sleepScore: nil,
                stages: segments,
                source: .deviceBLE
            )
            state.sleepSessions.removeAll { $0.id == session.id }
            state.sleepSessions.append(session)
        }
        save()
    }

    private func upsertVitals(dateIso: String, source: DataSource, mutate: (inout VitalsSummary) -> Void) {
        if let idx = state.vitalsSummaries.firstIndex(where: { $0.dateIso == dateIso && $0.source == source }) {
            mutate(&state.vitalsSummaries[idx])
            state.vitalsSummaries[idx].timestampEpochMs = DateUtils.nowEpochMs()
        } else {
            var v = VitalsSummary(
                id: "\(source.rawValue)-vitals-\(dateIso)",
                dateIso: dateIso,
                timestampEpochMs: DateUtils.nowEpochMs(),
                timeZoneId: TimeZone.current.identifier,
                source: source
            )
            mutate(&v)
            state.vitalsSummaries.append(v)
        }
    }

    // MARK: - Gym / Tools Mutations

    func saveGymSession(_ record: GymSessionRecord) {
        let prevStreak = GymAwardsEngine.computeRestDayAwareStreak(sessions: state.gymSessions, plannedRestDays: plannedRestDays)
        let prevUnlocked = Set(GymAwardsEngine.computeAwards(
            sessions: state.gymSessions,
            streakDays: prevStreak,
            bodyLogCount: state.bodyMeasures.count,
            recoveryCount: state.recoverySessions.count,
            journalCount: state.journalEntries.count
        ).filter(\.unlocked).map(\.id))

        state.gymSessions.removeAll { $0.workoutId == record.workoutId }
        state.gymSessions.insert(record, at: 0)
        state.gymSessions.sort { $0.startedAtEpochMs > $1.startedAtEpochMs }

        let linkedWorkout = WorkoutSession(
            id: record.workoutId,
            title: record.title,
            category: WorkoutCategory.strength.rawValue,
            startEpochMs: record.startedAtEpochMs,
            durationMinutes: max(1, record.durationMinutes),
            timeZoneId: TimeZone.current.identifier,
            source: .manual
        )
        logWorkout(linkedWorkout)

        let newStreak = GymAwardsEngine.computeRestDayAwareStreak(sessions: state.gymSessions, plannedRestDays: plannedRestDays)
        let newAwards = GymAwardsEngine.computeAwards(
            sessions: state.gymSessions,
            streakDays: newStreak,
            bodyLogCount: state.bodyMeasures.count,
            recoveryCount: state.recoverySessions.count,
            journalCount: state.journalEntries.count
        )
        if let unlocked = newAwards.first(where: { $0.unlocked && !prevUnlocked.contains($0.id) }) {
            newlyUnlockedMedal = unlocked
        }
        save()
    }

    func toggleFavouriteExercise(_ id: String) {
        if state.favouriteExerciseIds.contains(id) {
            state.favouriteExerciseIds.remove(id)
        } else {
            state.favouriteExerciseIds.insert(id)
        }
        save()
    }

    func addCustomExercise(_ ex: ExerciseDef) {
        state.customExercises.append(ex)
        save()
        showToast("Created \(ex.name)")
    }

    func saveRoutine(_ routine: RoutineDef) {
        if let idx = state.routines.firstIndex(where: { $0.id == routine.id }) {
            state.routines[idx] = routine
        } else {
            state.routines.append(routine)
        }
        save()
    }

    func deleteRoutine(_ id: String) {
        state.routines.removeAll { $0.id == id }
        for (day, rid) in state.weeklyPlan where rid == id {
            state.weeklyPlan[day] = nil
        }
        save()
    }

    func importProgramTemplate(_ template: ProgramTemplate) {
        let newRoutines = GymProgramsCatalog.toRoutines(template)
        state.routines.append(contentsOf: newRoutines)
        save()
        showToast("Added \(newRoutines.count) routines from \(template.name)")
    }

    func saveProgressPhoto(imageData: Data, poseLabel: String, weightKg: Double?, note: String) {
        let id = UUID().uuidString
        let fileName = "\(id).jpg"
        let url = photosDirectoryURL.appendingPathComponent(fileName)
        do {
            try imageData.write(to: url, options: .atomic)
            let entry = ProgressPhotoEntry(id: id, epochMs: DateUtils.nowEpochMs(), fileName: fileName, poseLabel: poseLabel, weightKg: weightKg, note: note)
            state.progressPhotos.insert(entry, at: 0)
            save()
            showToast("Progress photo saved")
        } catch {
            showToast("Could not save photo")
        }
    }

    func progressPhotoURL(for entry: ProgressPhotoEntry) -> URL {
        photosDirectoryURL.appendingPathComponent(entry.fileName)
    }

    func deleteProgressPhoto(_ id: String) {
        if let entry = state.progressPhotos.first(where: { $0.id == id }) {
            try? FileManager.default.removeItem(at: progressPhotoURL(for: entry))
        }
        state.progressPhotos.removeAll { $0.id == id }
        save()
    }

    // MARK: - Export & Wipe

    func exportJSONString() -> String {
        let bundle = HealthExportBundle(
            exportedAtEpochMs: DateUtils.nowEpochMs(),
            activities: state.activities,
            workouts: state.workouts,
            heartRateSamples: state.heartRateSamples,
            vitalsSummaries: state.vitalsSummaries,
            sleepSessions: state.sleepSessions,
            syncCheckpoints: state.syncCheckpoints,
            gymSessions: state.gymSessions
        )
        let enc = JSONEncoder()
        enc.outputFormatting = [.prettyPrinted, .sortedKeys]
        guard let data = try? enc.encode(bundle), let str = String(data: data, encoding: .utf8) else {
            return "{}"
        }
        return str
    }

    func exportCSVString() -> String {
        var lines: [String] = ["type,date,metric1,metric2,metric3,source"]
        for a in state.activities.sorted(by: { $0.dateIso > $1.dateIso }) {
            lines.append("activity,\(a.dateIso),\(a.steps),\(Int(a.distanceMeters)),\(a.caloriesKcal),\(a.source.rawValue)")
        }
        for s in state.sleepSessions.sorted(by: { $0.dateIso > $1.dateIso }) {
            lines.append("sleep,\(s.dateIso),\(s.totalDurationMinutes),\(s.deepMinutes ?? 0),\(s.remMinutes ?? 0),\(s.source.rawValue)")
        }
        for v in state.vitalsSummaries.sorted(by: { $0.dateIso > $1.dateIso }) {
            lines.append("vitals,\(v.dateIso),\(v.avgHeartRateBpm ?? 0),\(v.hrvMs ?? 0),\(v.spo2Percent ?? 0),\(v.source.rawValue)")
        }
        for g in state.gymSessions.sorted(by: { $0.startedAtEpochMs > $1.startedAtEpochMs }) {
            let d = DateUtils.isoDateString(from: DateUtils.date(fromEpochMs: g.startedAtEpochMs))
            let src = g.workoutId.hasPrefix("demo-") ? DataSource.demoFixture.rawValue : DataSource.manual.rawValue
            lines.append("gym_session,\(d),\(g.title.replacingOccurrences(of: ",", with: " ")),\(g.totalSets),\(Int(g.totalVolumeKg)),\(src)")
        }
        return lines.joined(separator: "\n")
    }

    var isDemoModeEnabled: Bool {
        #if DEBUG
        return state.demoModeEnabled ?? false
        #else
        return false
        #endif
    }

    #if DEBUG
    func setDemoMode(_ enabled: Bool) {
        removeDemoFixtures()
        state.demoModeEnabled = enabled
        if enabled {
            let fixtures = DemoFixtureProvider.generate()
            state.activities.append(contentsOf: fixtures.activities)
            state.workouts.append(contentsOf: fixtures.workouts)
            state.workouts.sort { $0.startEpochMs > $1.startEpochMs }
            for (k, v) in fixtures.workoutDetails { state.workoutDetails[k] = v }
            state.heartRateSamples.append(contentsOf: fixtures.heartRates)
            state.vitalsSummaries.append(contentsOf: fixtures.vitals)
            state.sleepSessions.append(contentsOf: fixtures.sleepSessions)
            state.gymSessions.append(contentsOf: fixtures.gymSessions)
            state.gymSessions.sort { $0.startedAtEpochMs > $1.startedAtEpochMs }
            state.bodyMeasures.append(contentsOf: fixtures.bodyMeasures)
            state.bodyMeasures.sort { $0.dateEpochMs > $1.dateEpochMs }
            state.recoverySessions.append(contentsOf: fixtures.recoverySessions)
            state.journalEntries.append(contentsOf: fixtures.journalEntries)
            showToast("Demo data loaded")
        } else {
            showToast("Demo data removed")
        }
        save()
    }
    #endif

    private func removeDemoFixtures() {
        state.activities.removeAll { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
        state.workouts.removeAll { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
        state.workoutDetails = state.workoutDetails.filter { !$0.key.hasPrefix("demo-") }
        state.heartRateSamples.removeAll { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
        state.vitalsSummaries.removeAll { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
        state.sleepSessions.removeAll { $0.source == .demoFixture || $0.id.hasPrefix("demo-") }
        state.gymSessions.removeAll { $0.workoutId.hasPrefix("demo-") }
        state.bodyMeasures.removeAll { $0.id.hasPrefix("demo-") }
        state.recoverySessions.removeAll { $0.id.hasPrefix("demo-") }
        state.journalEntries.removeAll { $0.id.hasPrefix("demo-") }
    }

    func deleteAllData() {
        let keepOnboarding = state.hasCompletedOnboarding
        state = PersistedAppState()
        state.hasCompletedOnboarding = keepOnboarding
        if let files = try? FileManager.default.contentsOfDirectory(at: photosDirectoryURL, includingPropertiesForKeys: nil) {
            files.forEach { try? FileManager.default.removeItem(at: $0) }
        }
        QoreSharedSnapshotStore.clear()
        save()
        showToast("All local data erased")
    }
}
