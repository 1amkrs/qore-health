package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.WeightUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

data class OneRmBreakdown(
    val epleyKg: Double,
    val brzyckiKg: Double,
    val lombardiKg: Double,
    val averageKg: Double,
    val percentages: List<Pair<Int, Double>>
)

data class WarmupSetPlan(
    val label: String,
    val weightKg: Double,
    val reps: Int
)

data class PlateLoadResult(
    val perSide: List<Double>,
    val achievedTotal: Double,
    val remainder: Double
)

data class TdeeResult(
    val bmrKcal: Int,
    val maintenanceKcal: Int,
    val cutKcal: Int,
    val bulkKcal: Int
)

/**
 * Pure Kotlin suite of 12 strength, body-composition, and nutrition calculators.
 */
object GymCalculators {

    // 1. Estimated 1RM (Epley, Brzycki, Lombardi + % table)
    fun oneRepMax(weightKg: Double, reps: Int): OneRmBreakdown {
        val safeW = weightKg.coerceAtLeast(0.0)
        val safeR = reps.coerceIn(1, 30)
        if (safeW == 0.0) {
            return OneRmBreakdown(0.0, 0.0, 0.0, 0.0, emptyList())
        }
        val epley = if (safeR == 1) safeW else safeW * (1.0 + safeR / 30.0)
        val brzycki = if (safeR == 1) safeW else safeW * (36.0 / (37.0 - safeR.coerceAtMost(35)))
        val lombardi = if (safeR == 1) safeW else safeW * safeR.toDouble().pow(0.10)
        val avg = (epley + brzycki + lombardi) / 3.0
        val table = listOf(100, 95, 90, 85, 80, 75, 70, 65, 60, 50).map { pct ->
            pct to (avg * pct / 100.0)
        }
        return OneRmBreakdown(epley, brzycki, lombardi, avg, table)
    }

    // 2. Inventory-aware plate loader (respects custom place plate counts)
    fun loadPlatesWithInventory(
        targetTotal: Double,
        barWeight: Double,
        unit: WeightUnit,
        ownedPlateCounts: Map<Double, Int>? = null
    ): PlateLoadResult {
        if (targetTotal <= barWeight) {
            return PlateLoadResult(emptyList(), barWeight, 0.0)
        }
        var perSideNeeded = (targetTotal - barWeight) / 2.0
        val stdPlates = if (unit == WeightUnit.KG) {
            listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
        } else {
            listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)
        }
        val denoms = ownedPlateCounts?.keys?.sortedDescending() ?: stdPlates
        val picked = mutableListOf<Double>()
        for (plate in denoms) {
            if (plate <= 0.0) continue
            val maxPairs = ownedPlateCounts?.get(plate)?.div(2) ?: Int.MAX_VALUE
            var used = 0
            while (used < maxPairs && perSideNeeded + 0.01 >= plate) {
                picked.add(plate)
                perSideNeeded -= plate
                used++
            }
        }
        val achieved = barWeight + picked.sum() * 2.0
        val rem = (targetTotal - achieved).coerceAtLeast(0.0)
        return PlateLoadResult(picked, achieved, rem)
    }

    // 3. Smart warm-up ramp generator
    fun warmupRamp(workingWeightKg: Double, barWeightKg: Double = 20.0): List<WarmupSetPlan> {
        if (workingWeightKg <= barWeightKg + 2.5) {
            return listOf(WarmupSetPlan("Warm-up", barWeightKg, 10))
        }
        fun roundStep(w: Double): Double = ((w / 2.5).roundToInt() * 2.5).coerceAtLeast(barWeightKg)
        val raw = listOf(
            WarmupSetPlan("Bar", barWeightKg, 10),
            WarmupSetPlan("50%", roundStep(workingWeightKg * 0.50), 6),
            WarmupSetPlan("70%", roundStep(workingWeightKg * 0.70), 4),
            WarmupSetPlan("85%", roundStep(workingWeightKg * 0.85), 2)
        )
        return raw.distinctBy { it.weightKg }
    }

    // 4. RPE / RIR %1RM estimate (Mike Tuchscherer-style approximation)
    fun rpePercentOf1Rm(reps: Int, rpe: Float): Double {
        val safeReps = reps.coerceIn(1, 15)
        val safeRpe = rpe.coerceIn(6f, 10f)
        val repsInReserve = (10f - safeRpe).toDouble()
        val effectiveReps = safeReps + repsInReserve
        return (1.0 / (1.0 + (effectiveReps - 1.0) / 30.0) * 100.0).coerceIn(40.0, 100.0)
    }

    fun rpeToRir(rpe: Float): Float = (10f - rpe).coerceIn(0f, 4f)
    fun rirToRpe(rir: Float): Float = (10f - rir).coerceIn(6f, 10f)

    // 5. BMI
    fun bmi(weightKg: Double, heightCm: Double): Pair<Double, String> {
        if (weightKg <= 0.0 || heightCm <= 0.0) return 0.0 to "Enter height & weight"
        val hm = heightCm / 100.0
        val value = weightKg / (hm * hm)
        val label = when {
            value < 18.5 -> "Underweight"
            value < 25.0 -> "Standard range"
            value < 30.0 -> "Above standard"
            else -> "Elevated"
        }
        return value to label
    }

    // 6. U.S. Navy Body Fat % (metric cm)
    fun bodyFatNavy(
        isMale: Boolean,
        heightCm: Double,
        waistCm: Double,
        neckCm: Double,
        hipCm: Double = 0.0
    ): Double? {
        if (heightCm <= 0.0 || waistCm <= neckCm || neckCm <= 0.0) return null
        val pct = if (isMale) {
            495.0 / (1.0324 - 0.19077 * log10(waistCm - neckCm) + 0.15456 * log10(heightCm)) - 450.0
        } else {
            if (waistCm + hipCm <= neckCm || hipCm <= 0.0) return null
            495.0 / (1.29579 - 0.35004 * log10(waistCm + hipCm - neckCm) + 0.22100 * log10(heightCm)) - 450.0
        }
        return pct.takeIf { it.isFinite() && it in 2.0..70.0 }
    }

    // 7. Mifflin-St Jeor TDEE & calorie targets
    fun tdee(
        isMale: Boolean,
        weightKg: Double,
        heightCm: Double,
        ageYears: Int,
        activityMultiplier: Double = 1.55
    ): TdeeResult {
        val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears.coerceIn(14, 100) + if (isMale) 5.0 else -161.0
        val maint = (base * activityMultiplier.coerceIn(1.2, 2.2)).roundToInt().coerceAtLeast(1_000)
        return TdeeResult(
            bmrKcal = base.roundToInt().coerceAtLeast(800),
            maintenanceKcal = maint,
            cutKcal = (maint - 400).coerceAtLeast(1_200),
            bulkKcal = maint + 300
        )
    }

    // 8. DOTS Powerlifting score
    fun dotsScore(isMale: Boolean, bodyWeightKg: Double, totalKg: Double): Double {
        val bw = bodyWeightKg.coerceIn(40.0, 210.0)
        if (totalKg <= 0.0) return 0.0
        val coeffs = if (isMale) {
            listOf(-307.75076, 24.0900756, -0.1918759221, 0.0007391293, -0.000001093)
        } else {
            listOf(-57.96288, 13.6175032, -0.1126655495, 0.0005158568, -0.0000010706)
        }
        val denom = coeffs[0] + coeffs[1] * bw + coeffs[2] * bw.pow(2) + coeffs[3] * bw.pow(3) + coeffs[4] * bw.pow(4)
        return if (abs(denom) < 1e-6) 0.0 else totalKg * (500.0 / denom)
    }

    // 9. Wilks (classic) Powerlifting score
    fun wilksScore(isMale: Boolean, bodyWeightKg: Double, totalKg: Double): Double {
        val bw = bodyWeightKg.coerceIn(40.0, 200.0)
        if (totalKg <= 0.0) return 0.0
        val c = if (isMale) {
            listOf(-216.0475144, 16.2606339, -0.002388645, -0.00113732, 7.01863E-06, -1.291E-08)
        } else {
            listOf(594.31747775582, -27.23842536447, 0.82112226871, -0.00930733913, 4.731582E-05, -9.054E-08)
        }
        val denom = c[0] + c[1] * bw + c[2] * bw.pow(2) + c[3] * bw.pow(3) + c[4] * bw.pow(4) + c[5] * bw.pow(5)
        return if (abs(denom) < 1e-6) 0.0 else totalKg * (500.0 / denom)
    }

    // 10. FFMI (Fat-Free Mass Index + normalized to 1.8m)
    fun ffmi(weightKg: Double, heightCm: Double, bodyFatPercent: Double): Pair<Double, Double> {
        if (weightKg <= 0.0 || heightCm <= 0.0) return 0.0 to 0.0
        val hm = heightCm / 100.0
        val leanKg = weightKg * (1.0 - bodyFatPercent.coerceIn(2.0, 65.0) / 100.0)
        val raw = leanKg / (hm * hm)
        val norm = raw + 6.1 * (1.8 - hm)
        return raw to norm
    }

    // 11. Daily protein range (g/day)
    fun proteinRangeGrams(weightKg: Double, goal: String = "Build"): IntRange {
        val (lo, hi) = when (goal.lowercase()) {
            "cut" -> 1.8 to 2.2
            "maintain" -> 1.4 to 1.8
            else -> 1.6 to 2.2
        }
        return (weightKg * lo).roundToInt()..(weightKg * hi).roundToInt()
    }

    // 12. Daily water intake target (mL)
    fun waterTargetMl(weightKg: Double, trainingMinutes: Int = 45): Int {
        val base = weightKg.coerceAtLeast(30.0) * 35.0
        val extra = (trainingMinutes.coerceAtLeast(0) / 30.0) * 350.0
        return ((base + extra) / 100.0).roundToInt() * 100
    }

    /** Scales a weight down for deload/light sessions and rounds cleanly to 2.5 kg or 5 lb increments. */
    fun deloadWeightKg(weightKg: Double, deloadPercent: Int, unit: WeightUnit): Double {
        if (weightKg <= 0.0) return 0.0
        val factor = (1.0 - deloadPercent.coerceIn(5, 50) / 100.0)
        val scaledKg = weightKg * factor
        val display = GymMath.kgToDisplay(scaledKg, unit)
        val step = unit.step
        val roundedDisplay = (display / step).roundToInt() * step
        return GymMath.displayToKg(roundedDisplay.coerceAtLeast(0.0), unit)
    }

    /** Exponential helper reserved for sanity checks / chart smoothing. */
    fun logisticTrend(x: Double): Double = 1.0 / (1.0 + exp(-x))
}
