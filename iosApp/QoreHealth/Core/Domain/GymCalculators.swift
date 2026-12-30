import Foundation

struct OneRmBreakdown: Sendable {
    let epleyKg: Double
    let brzyckiKg: Double
    let lombardiKg: Double
    let averageKg: Double
    let percentages: [(percent: Int, weightKg: Double)]
}

struct WarmupSetPlan: Identifiable, Sendable {
    let id = UUID()
    let label: String
    let weightKg: Double
    let reps: Int
}

struct PlateLoadResult: Sendable {
    let perSide: [Double]
    let achievedTotal: Double
    let remainder: Double
}

struct TdeeResult: Sendable {
    let bmrKcal: Int
    let maintenanceKcal: Int
    let cutKcal: Int
    let bulkKcal: Int
}

/// Complete suite of 12 strength, body-composition, and nutrition calculators.
enum GymCalculators {
    // 1. Estimated 1RM (Epley, Brzycki, Lombardi + % table)
    static func oneRepMax(weightKg: Double, reps: Int) -> OneRmBreakdown {
        let safeW = max(0, weightKg)
        let safeR = min(30, max(1, reps))
        guard safeW > 0 else {
            return OneRmBreakdown(epleyKg: 0, brzyckiKg: 0, lombardiKg: 0, averageKg: 0, percentages: [])
        }
        let epley = safeR == 1 ? safeW : safeW * (1.0 + Double(safeR) / 30.0)
        let brzycki = safeR == 1 ? safeW : safeW * (36.0 / Double(37 - min(35, safeR)))
        let lombardi = safeR == 1 ? safeW : safeW * pow(Double(safeR), 0.10)
        let avg = (epley + brzycki + lombardi) / 3.0
        let table = [100, 95, 90, 85, 80, 75, 70, 65, 60, 50].map { ($0, avg * Double($0) / 100.0) }
        return OneRmBreakdown(epleyKg: epley, brzyckiKg: brzycki, lombardiKg: lombardi, averageKg: avg, percentages: table)
    }

    // 2. Inventory-aware Plate Loader
    static func loadPlatesWithInventory(
        targetTotal: Double,
        barWeight: Double,
        unit: WeightUnit,
        ownedPlateCounts: [Double: Int]? = nil
    ) -> PlateLoadResult {
        guard targetTotal > barWeight else {
            return PlateLoadResult(perSide: [], achievedTotal: barWeight, remainder: 0)
        }
        var perSideNeeded = (targetTotal - barWeight) / 2.0
        let stdPlates: [Double] = unit == .kg ? [25, 20, 15, 10, 5, 2.5, 1.25] : [45, 35, 25, 10, 5, 2.5]
        let denoms = ownedPlateCounts.map { $0.keys.sorted(by: >) } ?? stdPlates
        var picked: [Double] = []
        for plate in denoms where plate > 0 {
            let maxPairs = ownedPlateCounts?[plate].map { $0 / 2 } ?? Int.max
            var used = 0
            while used < maxPairs && perSideNeeded + 0.01 >= plate {
                picked.append(plate)
                perSideNeeded -= plate
                used += 1
            }
        }
        let achieved = barWeight + picked.reduce(0, +) * 2.0
        return PlateLoadResult(perSide: picked, achievedTotal: achieved, remainder: max(0, targetTotal - achieved))
    }

    // 3. Smart Warm-up Ramp
    static func warmupRamp(workingWeightKg: Double, barWeightKg: Double = 20.0) -> [WarmupSetPlan] {
        guard workingWeightKg > barWeightKg + 2.5 else {
            return [WarmupSetPlan(label: "Warm-up", weightKg: barWeightKg, reps: 10)]
        }
        func roundStep(_ w: Double) -> Double {
            max(barWeightKg, (w / 2.5).rounded() * 2.5)
        }
        let raw = [
            WarmupSetPlan(label: "Bar", weightKg: barWeightKg, reps: 10),
            WarmupSetPlan(label: "50%", weightKg: roundStep(workingWeightKg * 0.50), reps: 6),
            WarmupSetPlan(label: "70%", weightKg: roundStep(workingWeightKg * 0.70), reps: 4),
            WarmupSetPlan(label: "85%", weightKg: roundStep(workingWeightKg * 0.85), reps: 2)
        ]
        var seen = Set<Double>()
        return raw.filter { seen.insert($0.weightKg).inserted }
    }

    // 4. RPE / RIR %1RM estimate
    static func rpePercentOf1Rm(reps: Int, rpe: Double) -> Double {
        let safeReps = min(15, max(1, reps))
        let safeRpe = min(10, max(6, rpe))
        let effectiveReps = Double(safeReps) + (10.0 - safeRpe)
        return min(100.0, max(40.0, (1.0 / (1.0 + (effectiveReps - 1.0) / 30.0)) * 100.0))
    }

    static func rpeToRir(_ rpe: Double) -> Double { min(4, max(0, 10 - rpe)) }
    static func rirToRpe(_ rir: Double) -> Double { min(10, max(6, 10 - rir)) }

    // 5. BMI
    static func bmi(weightKg: Double, heightCm: Double) -> (value: Double, label: String) {
        guard weightKg > 0, heightCm > 0 else { return (0, "Enter height & weight") }
        let hm = heightCm / 100.0
        let val = weightKg / (hm * hm)
        let label: String
        if val < 18.5 { label = "Underweight" }
        else if val < 25.0 { label = "Standard range" }
        else if val < 30.0 { label = "Above standard" }
        else { label = "Elevated" }
        return (val, label)
    }

    // 6. U.S. Navy Body Fat %
    static func bodyFatNavy(isMale: Bool, heightCm: Double, waistCm: Double, neckCm: Double, hipCm: Double = 0) -> Double? {
        guard heightCm > 0, waistCm > neckCm, neckCm > 0 else { return nil }
        let pct: Double
        if isMale {
            pct = 495.0 / (1.0324 - 0.19077 * log10(waistCm - neckCm) + 0.15456 * log10(heightCm)) - 450.0
        } else {
            guard waistCm + hipCm > neckCm, hipCm > 0 else { return nil }
            pct = 495.0 / (1.29579 - 0.35004 * log10(waistCm + hipCm - neckCm) + 0.22100 * log10(heightCm)) - 450.0
        }
        return (pct.isFinite && (2.0...70.0).contains(pct)) ? pct : nil
    }

    // 7. Mifflin-St Jeor TDEE
    static func tdee(isMale: Bool, weightKg: Double, heightCm: Double, ageYears: Int, activityMultiplier: Double = 1.55) -> TdeeResult {
        let base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * Double(min(100, max(14, ageYears))) + (isMale ? 5.0 : -161.0)
        let maint = max(1_000, Int((base * min(2.2, max(1.2, activityMultiplier))).rounded()))
        return TdeeResult(
            bmrKcal: max(800, Int(base.rounded())),
            maintenanceKcal: maint,
            cutKcal: max(1_200, maint - 400),
            bulkKcal: maint + 300
        )
    }

    // 8. DOTS Score
    static func dotsScore(isMale: Bool, bodyWeightKg: Double, totalKg: Double) -> Double {
        let bw = min(210, max(40, bodyWeightKg))
        guard totalKg > 0 else { return 0 }
        let c: [Double] = isMale
            ? [-307.75076, 24.0900756, -0.1918759221, 0.0007391293, -0.000001093]
            : [-57.96288, 13.6175032, -0.1126655495, 0.0005158568, -0.0000010706]
        let denom = c[0] + c[1] * bw + c[2] * pow(bw, 2) + c[3] * pow(bw, 3) + c[4] * pow(bw, 4)
        return abs(denom) < 1e-6 ? 0 : totalKg * (500.0 / denom)
    }

    // 9. Wilks Score
    static func wilksScore(isMale: Bool, bodyWeightKg: Double, totalKg: Double) -> Double {
        let bw = min(200, max(40, bodyWeightKg))
        guard totalKg > 0 else { return 0 }
        let c: [Double] = isMale
            ? [-216.0475144, 16.2606339, -0.002388645, -0.00113732, 7.01863E-06, -1.291E-08]
            : [594.31747775582, -27.23842536447, 0.82112226871, -0.00930733913, 4.731582E-05, -9.054E-08]
        let denom = c[0] + c[1] * bw + c[2] * pow(bw, 2) + c[3] * pow(bw, 3) + c[4] * pow(bw, 4) + c[5] * pow(bw, 5)
        return abs(denom) < 1e-6 ? 0 : totalKg * (500.0 / denom)
    }

    // 10. FFMI
    static func ffmi(weightKg: Double, heightCm: Double, bodyFatPercent: Double) -> (raw: Double, normalized: Double) {
        guard weightKg > 0, heightCm > 0 else { return (0, 0) }
        let hm = heightCm / 100.0
        let leanKg = weightKg * (1.0 - min(65, max(2, bodyFatPercent)) / 100.0)
        let raw = leanKg / (hm * hm)
        let norm = raw + 6.1 * (1.8 - hm)
        return (raw, norm)
    }

    // 11. Daily Protein Range (g/day)
    static func proteinRangeGrams(weightKg: Double, goal: String = "Build") -> ClosedRange<Int> {
        let (lo, hi): (Double, Double)
        switch goal.lowercased() {
        case "cut": (lo, hi) = (1.8, 2.2)
        case "maintain": (lo, hi) = (1.4, 1.8)
        default: (lo, hi) = (1.6, 2.2)
        }
        return Int((weightKg * lo).rounded())...Int((weightKg * hi).rounded())
    }

    // 12. Daily Water Target (mL)
    static func waterTargetMl(weightKg: Double, trainingMinutes: Int = 45) -> Int {
        let base = max(30, weightKg) * 35.0
        let extra = (Double(max(0, trainingMinutes)) / 30.0) * 350.0
        return Int(((base + extra) / 100.0).rounded()) * 100
    }

    static func deloadWeightKg(_ weightKg: Double, deloadPercent: Int, unit: WeightUnit) -> Double {
        guard weightKg > 0 else { return 0 }
        let factor = 1.0 - Double(min(50, max(5, deloadPercent))) / 100.0
        let display = GymMath.kgToDisplay(weightKg * factor, unit: unit)
        let rounded = max(0, (display / unit.step).rounded() * unit.step)
        return GymMath.displayToKg(rounded, unit: unit)
    }
}
