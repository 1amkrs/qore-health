import Foundation

enum CompositionRating: String, Codable, Sendable {
    case low = "Low"
    case optimal = "Optimal"
    case standard = "Standard"
    case excellent = "Excellent"
    case high = "High"

    var label: String { rawValue }
}

struct BodyCompositionInput: Sendable {
    var weightKg: Double
    var heightCm: Double
    var ageYears: Int
    var isMale: BooleanLiteralType
    var impedanceOhm: Int? = nil
    var knownBodyFatPercent: Double? = nil
    var targetWeightKg: Double? = nil
}

enum BodyTrainingGoal: String, CaseIterable, Identifiable, Codable, Sendable {
    case fatLoss = "FAT_LOSS"
    case muscleGain = "MUSCLE_GAIN"
    case recomp = "RECOMP"
    case maintain = "MAINTAIN"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .fatLoss: return "Fat Loss"
        case .muscleGain: return "Build Muscle"
        case .recomp: return "Lean & Tone"
        case .maintain: return "Stay Balanced"
        }
    }
}

struct BodyWorkoutRecommendation: Sendable {
    let goal: BodyTrainingGoal
    let headline: String
    let summary: String
    let currentWeightKg: Double
    let targetWeightKg: Double
    let weightDeltaKg: Double
    let isCustomTarget: Bool
    let recommendedRoutineId: String?
    let recommendedRoutineName: String?
    let recommendedRoutineReason: String?
    let recommendedCardioCategory: WorkoutCategory
    let recommendedCardioMinutes: Int
    let recommendedCardioLabel: String
    let suggestedMuscles: Set<MuscleGroup>
    let weeklyCardioSessions: Int
    let weeklyStrengthSessions: Int
    let dailyProteinGrams: Int
    let isManualGoal: Bool
    let recommendedProgramIds: [String]
}

enum BodyTipTone: Sendable {
    case focus, boost, good
}

struct BodyImprovementTip: Identifiable, Sendable {
    let id = UUID()
    let title: String
    let message: String
    let tone: BodyTipTone
}

struct BodyCompositionReport: Sendable {
    let weightKg: Double
    let heightCm: Double
    let ageYears: Int
    let isMale: Bool
    let impedanceOhm: Int?
    let isImpedanceDerived: Bool
    let isDirectBodyFatInput: Bool
    let bodyScore: Int
    let bodyScoreLabel: String
    let bmi: Double
    let bmiCategory: String
    let obesityCode: String
    let bodyAge: Int
    let bodyAgeDeltaYears: Int
    let bodyFatPercent: Double
    let bodyFatRating: CompositionRating
    let fatMassKg: Double
    let subcutaneousFatPercent: Double
    let subcutaneousFatRating: CompositionRating
    let visceralFat: Double
    let visceralFatRating: CompositionRating
    let muscleMassKg: Double
    let muscleMassRating: CompositionRating
    let muscleRatePercent: Double
    let skeletalMusclePercent: Double
    let skeletalMuscleMassKg: Double
    let skeletalMuscleRating: CompositionRating
    let boneMassKg: Double
    let boneMassRating: CompositionRating
    let leanBodyMassKg: Double
    let bodyWaterPercent: Double
    let bodyWaterRating: CompositionRating
    let waterWeightKg: Double
    let proteinPercent: Double
    let proteinMassKg: Double
    let proteinRating: CompositionRating
    let bmrKcal: Int
    let bmrRating: CompositionRating
    let idealBodyWeightKg: Double
    let recommendedTargetWeightKg: Double
    let weightControlKg: Double
    let fatControlKg: Double
    let muscleControlKg: Double
    let dailyProteinGrams: Int
    let dailyCarbsGrams: Int
    let dailyFatsGrams: Int
    let isCustomTargetWeight: Bool
}

/// Pure offline body composition engine using Segal et al. (1988) BIA equations
/// smoothly blended across subgroups, Deurenberg fallback, and strict workout matching.
enum BodyCompositionMath {
    private static let impedanceRegex = try! NSRegularExpression(pattern: #"(\d+)\s*Ω"#)

    static func parseImpedanceFromNote(_ note: String?) -> Int? {
        guard let note, !note.isEmpty else { return nil }
        let range = NSRange(note.startIndex..<note.endIndex, in: note)
        guard let match = impedanceRegex.firstMatch(in: note, range: range),
              match.numberOfRanges >= 2,
              let r = Range(match.range(at: 1), in: note),
              let val = Int(note[r]),
              (100...1500).contains(val) else {
            return nil
        }
        return val
    }

    static func isDerivedBodyFatNote(_ note: String?) -> Bool {
        guard let note else { return false }
        return note.trimmingCharacters(in: .whitespacesAndNewlines).lowercased().hasPrefix("bia from ")
    }

    static func calculate(_ input: BodyCompositionInput) -> BodyCompositionReport? {
        let w = input.weightKg
        let hCm = input.heightCm
        let age = min(100, max(10, input.ageYears))
        guard w.isFinite, hCm.isFinite, (20.0...300.0).contains(w), (100.0...240.0).contains(hCm) else {
            return nil
        }

        let hM = hCm / 100.0
        let bmi = w / (hM * hM)
        let sexInt = input.isMale ? 1.0 : 0.0

        let directBf = input.knownBodyFatPercent.flatMap { ($0.isFinite && (3.0...65.0).contains($0)) ? $0 : nil }
        let validImp = input.impedanceOhm.flatMap { (100...1500).contains($0) ? $0 : nil }

        let rawBfPercent: Double
        if let directBf {
            rawBfPercent = directBf
        } else if let validImp {
            rawBfPercent = estimateBodyFatFromImpedance(weightKg: w, heightCm: hCm, ageYears: age, isMale: input.isMale, impedanceOhm: validImp)
        } else {
            rawBfPercent = (1.20 * bmi) + (0.23 * Double(age)) - (10.8 * sexInt) - 5.4
        }

        let bfPct = min(60.0, max(4.0, rawBfPercent))
        let fatMassKg = w * (bfPct / 100.0)
        let leanMassKg = max(w * 0.35, w - fatMassKg)

        let boneMassKg = input.isMale
            ? min(5.0, max(1.5, 0.050 * leanMassKg))
            : min(4.2, max(1.2, 0.048 * leanMassKg))
        let muscleMassKg = max(w * 0.30, leanMassKg - boneMassKg)
        let muscleRatePct = (muscleMassKg / w) * 100.0

        let skeletalFactor = input.isMale ? 0.68 : 0.63
        let skeletalMassKg = max(w * 0.20, muscleMassKg * skeletalFactor)
        let skeletalPct = (skeletalMassKg / w) * 100.0

        let waterFractionOfLean = input.isMale ? 0.722 : 0.715
        let waterWeightKg = leanMassKg * waterFractionOfLean
        let bodyWaterPct = (waterWeightKg / w) * 100.0
        let proteinMassKg = max(w * 0.08, leanMassKg - waterWeightKg - boneMassKg)
        let proteinPct = (proteinMassKg / w) * 100.0

        let subcRatio = input.isMale ? 0.86 : 0.88
        let subcutaneousFatPct = min(bfPct, max(3.0, bfPct * subcRatio))
        let visceralBase = input.isMale
            ? (bmi - 16.0) * 0.55 + (bfPct - 12.0) * 0.28 + Double(age - 20) * 0.08
            : (bmi - 16.5) * 0.48 + (bfPct - 19.0) * 0.24 + Double(age - 20) * 0.07
        let visceralFat = min(30.0, max(1.0, visceralBase))

        let bmr = max(900, Int((10.0 * w + 6.25 * hCm - 5.0 * Double(age) + (input.isMale ? 5.0 : -161.0)).rounded()))

        let idealWeight = 22.0 * hM * hM
        let targetBmi = bmi > 24.0 ? 23.8 : (bmi < 18.5 ? 20.5 : bmi)
        let autoTarget = targetBmi * hM * hM
        let customTarget = input.targetWeightKg.flatMap { ($0.isFinite && (25.0...250.0).contains($0)) ? $0 : nil }
        let isCustomTarget = customTarget != nil
        let recommendedTarget = customTarget ?? autoTarget
        let weightControl = recommendedTarget - w

        let idealBfPct = input.isMale ? 15.0 : 23.0
        let targetFatMass = recommendedTarget * (idealBfPct / 100.0)
        let fatControl: Double
        if bfPct > idealBfPct + 2.0 || (isCustomTarget && weightControl < -0.5) {
            fatControl = -max(0.0, fatMassKg - targetFatMass)
        } else if bfPct < idealBfPct - 4.0 {
            fatControl = max(0.0, targetFatMass - fatMassKg)
        } else {
            fatControl = 0.0
        }

        let minMuscleRate = input.isMale ? 72.0 : 64.0
        let muscleControl = muscleRatePct < minMuscleRate ? max(0.0, (minMuscleRate / 100.0) * w - muscleMassKg) : 0.0

        let (bmiCategory, obesityCode): (String, String) = {
            if bmi < 18.5 { return ("Underweight", "UW") }
            if bmi < 25.0 { return ("Standard", "STD") }
            if bmi < 30.0 { return ("Overweight", "OWT") }
            return ("Obese", "OB")
        }()

        let bfRating: CompositionRating = input.isMale
            ? (bfPct < 10.0 ? .low : (bfPct <= 18.0 ? .optimal : (bfPct <= 23.0 ? .standard : .high)))
            : (bfPct < 18.0 ? .low : (bfPct <= 25.0 ? .optimal : (bfPct <= 31.0 ? .standard : .high)))

        let subcRating: CompositionRating = input.isMale
            ? (subcutaneousFatPct < 8.5 ? .low : (subcutaneousFatPct <= 16.5 ? .standard : .high))
            : (subcutaneousFatPct < 16.0 ? .low : (subcutaneousFatPct <= 26.5 ? .standard : .high))

        let visceralRating: CompositionRating = visceralFat <= 9.0 ? .standard : .high

        let waterRating: CompositionRating = input.isMale
            ? (bodyWaterPct < 52.0 ? .low : (bodyWaterPct <= 58.0 ? .standard : (bodyWaterPct <= 66.0 ? .excellent : .optimal)))
            : (bodyWaterPct < 45.0 ? .low : (bodyWaterPct <= 52.0 ? .standard : (bodyWaterPct <= 60.0 ? .excellent : .optimal)))

        let muscleRating: CompositionRating = input.isMale
            ? (muscleRatePct < 68.0 ? .low : (muscleRatePct < 75.0 ? .standard : .excellent))
            : (muscleRatePct < 60.0 ? .low : (muscleRatePct < 68.0 ? .standard : .excellent))

        let skeletalRating: CompositionRating = input.isMale
            ? (skeletalPct < 44.0 ? .low : (skeletalPct <= 52.0 ? .standard : .high))
            : (skeletalPct < 36.0 ? .low : (skeletalPct <= 44.0 ? .standard : .high))

        let boneLow = input.isMale ? (w < 65 ? 2.5 : (w < 85 ? 3.1 : 3.4)) : (w < 50 ? 1.9 : (w < 70 ? 2.3 : 2.6))
        let boneRating: CompositionRating = boneMassKg < boneLow ? .low : .standard
        let proteinRating: CompositionRating = proteinPct < 15.0 ? .low : (proteinPct < 17.5 ? .standard : .excellent)
        let bmrRating: CompositionRating = bmr >= (input.isMale ? 1550 : 1300) ? .excellent : .standard

        let bmiPenalty = max(0.0, abs(bmi - 22.0) - 2.0) * 3.0
        let bfPenalty = max(0.0, abs(bfPct - idealBfPct) - 2.0) * 1.4
        let visPenalty = max(0.0, visceralFat - 9.0) * 2.5
        let bodyScore = min(100, max(40, Int((96.0 - bmiPenalty - bfPenalty - visPenalty).rounded())))
        let scoreLabel = bodyScore >= 88 ? "Excellent" : (bodyScore >= 76 ? "Good" : (bodyScore >= 62 ? "Fair" : "Needs focus"))

        let ageOffset = min(15, max(-8, Int((((bfPct - idealBfPct) * 0.42) + ((bmi - 22.0) * 0.38) + (muscleRatePct > (input.isMale ? 76.0 : 68.0) ? -2.5 : 0.0)).rounded())))
        let bodyAge = min(90, max(18, age + ageOffset))

        return BodyCompositionReport(
            weightKg: w, heightCm: hCm, ageYears: age, isMale: input.isMale,
            impedanceOhm: validImp,
            isImpedanceDerived: validImp != nil && directBf == nil,
            isDirectBodyFatInput: directBf != nil,
            bodyScore: bodyScore, bodyScoreLabel: scoreLabel,
            bmi: bmi, bmiCategory: bmiCategory, obesityCode: obesityCode,
            bodyAge: bodyAge, bodyAgeDeltaYears: bodyAge - age,
            bodyFatPercent: bfPct, bodyFatRating: bfRating, fatMassKg: fatMassKg,
            subcutaneousFatPercent: subcutaneousFatPct, subcutaneousFatRating: subcRating,
            visceralFat: visceralFat, visceralFatRating: visceralRating,
            muscleMassKg: muscleMassKg, muscleMassRating: muscleRating, muscleRatePercent: muscleRatePct,
            skeletalMusclePercent: skeletalPct, skeletalMuscleMassKg: skeletalMassKg, skeletalMuscleRating: skeletalRating,
            boneMassKg: boneMassKg, boneMassRating: boneRating,
            leanBodyMassKg: leanMassKg,
            bodyWaterPercent: bodyWaterPct, bodyWaterRating: waterRating, waterWeightKg: waterWeightKg,
            proteinPercent: proteinPct, proteinMassKg: proteinMassKg, proteinRating: proteinRating,
            bmrKcal: bmr, bmrRating: bmrRating,
            idealBodyWeightKg: idealWeight, recommendedTargetWeightKg: recommendedTarget,
            weightControlKg: weightControl, fatControlKg: fatControl, muscleControlKg: muscleControl,
            dailyProteinGrams: Int(((Double(bmr) * 0.245) / 4.0).rounded()),
            dailyCarbsGrams: Int(((Double(bmr) * 0.455) / 4.0).rounded()),
            dailyFatsGrams: Int(((Double(bmr) * 0.300) / 9.0).rounded()),
            isCustomTargetWeight: isCustomTarget
        )
    }

    /// Segal et al. (1988) fatness-specific BIA FFM equations blended smoothly across subgroups.
    private static func estimateBodyFatFromImpedance(
        weightKg: Double, heightCm: Double, ageYears: Int, isMale: Bool, impedanceOhm: Int
    ) -> Double {
        let h2 = heightCm * heightCm
        let r = Double(impedanceOhm)
        let age = Double(ageYears)
        let ffmKg: Double
        if isMale {
            let ffmLean = 0.00066360 * h2 - 0.02117 * r + 0.62854 * weightKg - 0.12380 * age + 9.33285
            let ffmHigh = 0.00088580 * h2 - 0.02999 * r + 0.42688 * weightKg - 0.07002 * age + 14.52435
            let bfLean = ((weightKg - ffmLean) / weightKg) * 100.0
            let t = min(1.0, max(0.0, (bfLean - 20.0) / 5.0))
            ffmKg = ffmLean * (1.0 - t) + ffmHigh * t
        } else {
            let ffmLean = 0.00064602 * h2 - 0.01397 * r + 0.42087 * weightKg + 10.43485
            let ffmHigh = 0.00091186 * h2 - 0.01466 * r + 0.29990 * weightKg - 0.07012 * age + 9.37938
            let bfLean = ((weightKg - ffmLean) / weightKg) * 100.0
            let t = min(1.0, max(0.0, (bfLean - 30.0) / 5.0))
            ffmKg = ffmLean * (1.0 - t) + ffmHigh * t
        }
        let bounded = min(weightKg * 0.96, max(weightKg * 0.40, ffmKg))
        return min(60.0, max(4.0, ((weightKg - bounded) / weightKg) * 100.0))
    }

    static func buildImprovementTips(_ report: BodyCompositionReport) -> [BodyImprovementTip] {
        var tips: [BodyImprovementTip] = []
        let targetFatLossKg = abs(report.fatControlKg)

        if report.bmi < 18.5 || (report.isCustomTargetWeight && report.weightControlKg >= 1.0 && report.bodyFatRating != .high) {
            let goalText = String(format: "%.1f kg", report.recommendedTargetWeightKg)
            tips.append(BodyImprovementTip(
                title: "Add steady fuel",
                message: "Aim for 250–350 extra calories a day with \(report.dailyProteinGrams) g protein to build toward \(goalText).",
                tone: .focus
            ))
        } else if report.bodyFatRating == .high || targetFatLossKg >= 2.0 || (report.isCustomTargetWeight && report.weightControlKg <= -1.0) {
            let delta = (report.isCustomTargetWeight && report.weightControlKg <= -0.5) ? abs(report.weightControlKg) : targetFatLossKg
            let amount = delta >= 0.5 ? String(format: "around %.1f kg ", delta) : ""
            tips.append(BodyImprovementTip(
                title: "Gradually trim body fat",
                message: "Shifting \(amount)down with a mild 300–400 kcal daily deficit and \(report.dailyProteinGrams) g protein protects muscle.",
                tone: .focus
            ))
        }

        if report.visceralFatRating == .high {
            tips.append(BodyImprovementTip(title: "Bring down core fat", message: "Daily brisk walks, steady sleep, and fewer sugary drinks are the fastest levers for visceral fat.", tone: .focus))
        }
        if report.muscleMassRating == .low || report.muscleControlKg >= 0.5 {
            tips.append(BodyImprovementTip(title: "Build lean muscle", message: "Add 2–3 strength sessions per week focusing on progressive lifts and enough protein daily.", tone: .boost))
        }
        if report.bodyWaterRating == .low {
            tips.append(BodyImprovementTip(title: "Drink a bit more water", message: "Hydration reads slightly low. Sip steadily across the day, especially around workouts.", tone: .boost))
        }
        if report.boneMassRating == .low {
            tips.append(BodyImprovementTip(title: "Support bone strength", message: "Weight-bearing walks, lifting, and calcium/vitamin D-rich meals help support bone density.", tone: .boost))
        }
        if report.proteinRating == .low {
            tips.append(BodyImprovementTip(title: "Prioritize protein", message: "Aim for roughly \(report.dailyProteinGrams) g of protein per day split across meals.", tone: .boost))
        }
        if tips.isEmpty {
            tips.append(BodyImprovementTip(title: "Strong balance right now", message: "Keep your routine steady with regular movement, good sleep, and morning weigh-ins.", tone: .good))
        } else if (report.bodyFatRating == .optimal || report.muscleMassRating == .excellent) && tips.count < 3 {
            tips.append(BodyImprovementTip(title: "Keep what is working", message: "Your baseline looks solid. Track consistent morning trends rather than daily swings.", tone: .good))
        }
        return Array(tips.prefix(3))
    }

    static func isRoutineDoable(_ routine: RoutineDef, exerciseMap: [String: ExerciseDef], equipmentPlace: EquipmentPlace) -> Bool {
        if equipmentPlace == .all { return !routine.exercises.isEmpty }
        guard !routine.exercises.isEmpty else { return false }
        return routine.exercises.allSatisfy { target in
            guard let eq = exerciseMap[target.exerciseId]?.equipment else { return false }
            return equipmentPlace.allowed.contains(eq)
        }
    }

    static func isProgramDoable(_ template: ProgramTemplate, exerciseMap: [String: ExerciseDef], equipmentPlace: EquipmentPlace) -> Bool {
        if equipmentPlace == .all { return true }
        let ids = template.days.flatMap { $0.exercises.map(\.exerciseId) }
        guard !ids.isEmpty else { return false }
        return ids.allSatisfy { id in
            guard let eq = exerciseMap[id]?.equipment else { return false }
            return equipmentPlace.allowed.contains(eq)
        }
    }

    static func programFitsGoal(_ template: ProgramTemplate, goal: BodyTrainingGoal) -> Bool {
        switch goal {
        case .fatLoss: return ["tpl-express-30", "tpl-bw-basics", "tpl-fullbody-3", "tpl-minimal-2", "tpl-athlete", "tpl-home-db-3"].contains(template.id)
        case .muscleGain: return ["tpl-ppl-6", "tpl-upper-lower-4", "tpl-strength-5x5", "tpl-phul", "tpl-bro-5", "tpl-home-db-3", "tpl-cali-ppl", "tpl-powerbuild"].contains(template.id)
        case .recomp: return ["tpl-upper-lower-4", "tpl-fullbody-3", "tpl-phul", "tpl-glute-lower", "tpl-home-db-3", "tpl-express-30", "tpl-bw-basics", "tpl-cali-ppl"].contains(template.id)
        case .maintain: return ["tpl-fullbody-3", "tpl-minimal-2", "tpl-upper-lower-4", "tpl-home-db-3", "tpl-express-30", "tpl-bw-basics"].contains(template.id)
        }
    }

    static func routineMatchesGoal(_ routine: RoutineDef, goal: BodyTrainingGoal, exerciseMap: [String: ExerciseDef]) -> Bool {
        guard !routine.exercises.isEmpty else { return false }
        let name = routine.name.lowercased()
        let folder = routine.folder.lowercased()
        let muscleCount = Set(routine.exercises.compactMap { exerciseMap[$0.exerciseId]?.primaryMuscle }).count
        switch goal {
        case .fatLoss:
            return name.contains("full") || name.contains("express") || name.contains("circuit") || name.contains("bodyweight") || name.contains("minimal") || name.contains("hiit") || folder.contains("condition") || muscleCount >= 3
        case .muscleGain:
            return name.contains("push") || name.contains("pull") || name.contains("leg") || name.contains("upper") || name.contains("lower") || name.contains("full") || name.contains("5×5") || name.contains("5x5") || name.contains("strength") || name.contains("hyper") || folder.contains("ppl") || routine.exercises.count >= 3
        case .recomp:
            return name.contains("full") || name.contains("upper") || name.contains("lower") || name.contains("push") || name.contains("pull") || name.contains("bodyweight") || name.contains("express") || muscleCount >= 2
        case .maintain:
            return name.contains("full") || name.contains("upper") || name.contains("lower") || name.contains("minimal") || name.contains("bodyweight") || name.contains("express") || (2...6).contains(routine.exercises.count)
        }
    }

    static func recommendPrograms(goal: BodyTrainingGoal, equipmentPlace: EquipmentPlace, exercises: [ExerciseDef]) -> [ProgramTemplate] {
        let map = Dictionary(uniqueKeysWithValues: exercises.map { ($0.id, $0) })
        return GymProgramsCatalog.templates.filter { isProgramDoable($0, exerciseMap: map, equipmentPlace: equipmentPlace) && programFitsGoal($0, goal: goal) }
    }

    static func recommendForGoalOnly(
        goal: BodyTrainingGoal, routines: [RoutineDef], exercises: [ExerciseDef], equipmentPlace: EquipmentPlace, todayRoutine: RoutineDef? = nil
    ) -> BodyWorkoutRecommendation {
        let map = Dictionary(uniqueKeysWithValues: exercises.map { ($0.id, $0) })
        let candidates = routines.filter { isRoutineDoable($0, exerciseMap: map, equipmentPlace: equipmentPlace) && routineMatchesGoal($0, goal: goal, exerciseMap: map) }
        let picked = pickBestRoutine(candidates: candidates, goal: goal, exerciseMap: map, todayRoutine: todayRoutine)
        let cardio = defaultCardioForGoal(goal, bmi: 22.0, visceralHigh: false)
        let programIds = recommendPrograms(goal: goal, equipmentPlace: equipmentPlace, exercises: exercises).prefix(3).map(\.id)
        let headline: String = {
            switch goal {
            case .fatLoss: return "\(cardio.label) + full-body lifts"
            case .muscleGain: return "Progressive lifts + easy walks"
            case .recomp: return "Strength + steady conditioning"
            case .maintain: return "Balanced weekly split"
            }
        }()
        return BodyWorkoutRecommendation(
            goal: goal, headline: headline,
            summary: "\(cardio.weeklyStrength) strength + \(cardio.weeklyCardio) cardio / wk · \(equipmentPlace.label)",
            currentWeightKg: 0, targetWeightKg: 0, weightDeltaKg: 0, isCustomTarget: false,
            recommendedRoutineId: picked?.id, recommendedRoutineName: picked?.name, recommendedRoutineReason: picked.map { _ in reasonForGoal(goal) },
            recommendedCardioCategory: cardio.category, recommendedCardioMinutes: cardio.minutes, recommendedCardioLabel: cardio.label,
            suggestedMuscles: defaultMusclesForGoal(goal, visceralHigh: false),
            weeklyCardioSessions: cardio.weeklyCardio, weeklyStrengthSessions: cardio.weeklyStrength,
            dailyProteinGrams: 0, isManualGoal: true, recommendedProgramIds: Array(programIds)
        )
    }

    static func recommendWorkout(
        report: BodyCompositionReport, routines: [RoutineDef], exercises: [ExerciseDef],
        equipmentPlace: EquipmentPlace = .all, todayRoutine: RoutineDef? = nil, goalOverride: BodyTrainingGoal? = nil,
        weightUnit: WeightUnit = .kg
    ) -> BodyWorkoutRecommendation {
        let delta = report.weightControlKg
        let goal: BodyTrainingGoal = goalOverride ?? {
            if delta <= -1.0 { return .fatLoss }
            if !report.isCustomTargetWeight && report.bmi >= 25.0 { return .fatLoss }
            if report.bodyFatRating == .high && delta <= 0.5 { return .fatLoss }
            if report.bmi < 18.5 { return .muscleGain }
            if delta >= 1.0 && report.bodyFatRating != .high { return .muscleGain }
            if report.bodyFatRating == .high && delta > 0.5 { return .recomp }
            if report.muscleMassRating == .low || report.visceralFatRating == .high { return .recomp }
            return .maintain
        }()

        let visceralHigh = report.visceralFatRating == .high
        let cardio = defaultCardioForGoal(goal, bmi: report.bmi, visceralHigh: visceralHigh)
        let map = Dictionary(uniqueKeysWithValues: exercises.map { ($0.id, $0) })
        let candidates = routines.filter { isRoutineDoable($0, exerciseMap: map, equipmentPlace: equipmentPlace) && routineMatchesGoal($0, goal: goal, exerciseMap: map) }
        let picked = pickBestRoutine(candidates: candidates, goal: goal, exerciseMap: map, todayRoutine: todayRoutine)
        let programIds = recommendPrograms(goal: goal, equipmentPlace: equipmentPlace, exercises: exercises).prefix(3).map(\.id)
        let goalUnit: WeightUnit = weightUnit
        let targetVal = GymMath.kgToDisplay(report.recommendedTargetWeightKg, unit: goalUnit)
        let targetStr = String(format: "%.1f %@", targetVal, goalUnit.label)
        let headline: String = {
            switch goal {
            case .fatLoss: return "\(cardio.label) + lifts"
            case .muscleGain: return "Progressive lifts + walks"
            case .recomp: return "Tone up + conditioning"
            case .maintain: return "Steady weekly balance"
            }
        }()
        let summary = goal == .maintain
            ? "\(cardio.weeklyStrength) lifts + \(cardio.weeklyCardio) cardio/wk · hold ~\(targetStr)"
            : "\(cardio.weeklyStrength) lifts + \(cardio.weeklyCardio) \(goal == .muscleGain ? "walks" : "cardio")/wk · \(report.dailyProteinGrams)g protein"

        return BodyWorkoutRecommendation(
            goal: goal, headline: headline, summary: summary,
            currentWeightKg: report.weightKg, targetWeightKg: report.recommendedTargetWeightKg, weightDeltaKg: report.weightControlKg,
            isCustomTarget: report.isCustomTargetWeight,
            recommendedRoutineId: picked?.id, recommendedRoutineName: picked?.name, recommendedRoutineReason: picked.map { _ in reasonForGoal(goal) },
            recommendedCardioCategory: cardio.category, recommendedCardioMinutes: cardio.minutes, recommendedCardioLabel: cardio.label,
            suggestedMuscles: defaultMusclesForGoal(goal, visceralHigh: visceralHigh),
            weeklyCardioSessions: cardio.weeklyCardio, weeklyStrengthSessions: cardio.weeklyStrength,
            dailyProteinGrams: report.dailyProteinGrams, isManualGoal: goalOverride != nil, recommendedProgramIds: Array(programIds)
        )
    }

    private struct CardioPlan {
        let category: WorkoutCategory
        let minutes: Int
        let label: String
        let weeklyCardio: Int
        let weeklyStrength: Int
    }

    private static func defaultCardioForGoal(_ goal: BodyTrainingGoal, bmi: Double, visceralHigh: Bool) -> CardioPlan {
        switch goal {
        case .fatLoss:
            return (bmi >= 27.0 || visceralHigh) ? CardioPlan(category: .walk, minutes: 30, label: "30 min walk", weeklyCardio: 3, weeklyStrength: 3) : CardioPlan(category: .run, minutes: 25, label: "25 min run", weeklyCardio: 3, weeklyStrength: 3)
        case .muscleGain:
            return CardioPlan(category: .walk, minutes: 15, label: "15 min walk", weeklyCardio: 2, weeklyStrength: 4)
        case .recomp:
            return visceralHigh ? CardioPlan(category: .walk, minutes: 25, label: "25 min walk", weeklyCardio: 2, weeklyStrength: 3) : CardioPlan(category: .hiit, minutes: 20, label: "20 min HIIT", weeklyCardio: 2, weeklyStrength: 3)
        case .maintain:
            return CardioPlan(category: .run, minutes: 20, label: "20 min run", weeklyCardio: 2, weeklyStrength: 3)
        }
    }

    private static func defaultMusclesForGoal(_ goal: BodyTrainingGoal, visceralHigh: Bool) -> Set<MuscleGroup> {
        switch goal {
        case .fatLoss: return visceralHigh ? [.core, .back, .quads] : [.quads, .back, .chest]
        case .muscleGain: return [.chest, .back, .shoulders]
        case .recomp: return [.glutes, .back, .core]
        case .maintain: return [.quads, .back, .shoulders]
        }
    }

    private static func reasonForGoal(_ goal: BodyTrainingGoal) -> String {
        switch goal {
        case .fatLoss: return "Full-body lifts protect muscle while leaning out"
        case .muscleGain: return "Compound lifts for strength and size"
        case .recomp: return "Balanced lifting to tone up"
        case .maintain: return "Steady strength work to stay sharp"
        }
    }

    private static func pickBestRoutine(candidates: [RoutineDef], goal: BodyTrainingGoal, exerciseMap: [String: ExerciseDef], todayRoutine: RoutineDef?) -> RoutineDef? {
        candidates.max { lhs, rhs in
            routineScore(lhs, goal: goal, exerciseMap: exerciseMap, todayRoutine: todayRoutine) <
                routineScore(rhs, goal: goal, exerciseMap: exerciseMap, todayRoutine: todayRoutine)
        }
    }

    private static func routineScore(_ r: RoutineDef, goal: BodyTrainingGoal, exerciseMap: [String: ExerciseDef], todayRoutine: RoutineDef?) -> Double {
        let uniqueMuscles = Set(r.exercises.compactMap { exerciseMap[$0.exerciseId]?.primaryMuscle }).count
        var score: Double = {
            switch goal {
            case .fatLoss, .recomp: return Double(uniqueMuscles) * 1.2
            case .muscleGain: return Double(min(8, r.exercises.count)) * 0.7 + Double(uniqueMuscles) * 0.4
            case .maintain: return Double(uniqueMuscles) * 0.9
            }
        }()
        let lower = r.name.lowercased()
        switch goal {
        case .fatLoss: score += (lower.contains("full") || lower.contains("express") || lower.contains("bodyweight")) ? 3.0 : 0.5
        case .muscleGain: score += (lower.contains("push") || lower.contains("pull") || lower.contains("upper") || lower.contains("strength")) ? 2.5 : 1.0
        case .recomp: score += (lower.contains("full") || lower.contains("upper") || lower.contains("lower")) ? 2.5 : 1.0
        case .maintain: score += (lower.contains("full") || lower.contains("minimal")) ? 2.5 : 1.0
        }
        if todayRoutine?.id == r.id { score += 2.0 }
        return score
    }
}
