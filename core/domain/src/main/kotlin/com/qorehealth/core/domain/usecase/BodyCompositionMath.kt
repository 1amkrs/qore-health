package com.qorehealth.core.domain.usecase

import kotlinx.serialization.Serializable
import kotlin.math.pow
import kotlin.math.roundToInt

@Serializable
enum class CompositionRating(val label: String) {
    LOW("Low"),
    OPTIMAL("Optimal"),
    STANDARD("Standard"),
    EXCELLENT("Excellent"),
    HIGH("High")
}

@Serializable
data class BodyCompositionInput(
    val weightKg: Double,
    val heightCm: Double,
    val ageYears: Int,
    val isMale: Boolean,
    val impedanceOhm: Int? = null,
    val knownBodyFatPercent: Double? = null
)

@Serializable
enum class BodyTipTone {
    FOCUS,
    BOOST,
    GOOD
}

@Serializable
data class BodyImprovementTip(
    val title: String,
    val message: String,
    val tone: BodyTipTone
)

@Serializable
data class BodyCompositionReport(
    val weightKg: Double,
    val heightCm: Double,
    val ageYears: Int,
    val isMale: Boolean,
    val impedanceOhm: Int? = null,
    val isImpedanceDerived: Boolean,
    val isDirectBodyFatInput: Boolean,
    val bodyScore: Int,
    val bodyScoreLabel: String,
    val bmi: Double,
    val bmiCategory: String,
    val obesityCode: String,
    val bodyAge: Int,
    val bodyAgeDeltaYears: Int,
    val bodyFatPercent: Double,
    val bodyFatRating: CompositionRating,
    val fatMassKg: Double,
    val subcutaneousFatPercent: Double,
    val subcutaneousFatRating: CompositionRating,
    val visceralFat: Double,
    val visceralFatRating: CompositionRating,
    val muscleMassKg: Double,
    val muscleMassRating: CompositionRating,
    val muscleRatePercent: Double,
    val skeletalMusclePercent: Double,
    val skeletalMuscleMassKg: Double,
    val skeletalMuscleRating: CompositionRating,
    val boneMassKg: Double,
    val boneMassRating: CompositionRating,
    val leanBodyMassKg: Double,
    val bodyWaterPercent: Double,
    val bodyWaterRating: CompositionRating,
    val waterWeightKg: Double,
    val proteinPercent: Double,
    val proteinMassKg: Double,
    val proteinRating: CompositionRating,
    val bmrKcal: Int,
    val bmrRating: CompositionRating,
    val idealBodyWeightKg: Double,
    val recommendedTargetWeightKg: Double,
    val weightControlKg: Double,
    val fatControlKg: Double,
    val muscleControlKg: Double,
    val dailyProteinGrams: Int,
    val dailyCarbsGrams: Int,
    val dailyFatsGrams: Int
)

/**
 * Pure local body composition estimator using published BIA / anthropometric formulas.
 *
 * Honesty rules:
 * - Never fabricates a scale weight or impedance value.
 * - Flags `isImpedanceDerived = true` only when a real impedance reading (Ohm) is provided.
 * - Flags `isDirectBodyFatInput = true` when user/scale supplied body fat % directly.
 * - Otherwise uses standard Deurenberg BMI-based estimation and marks outputs as estimates.
 */
object BodyCompositionMath {

    fun calculate(input: BodyCompositionInput): BodyCompositionReport? {
        val w = input.weightKg
        val hCm = input.heightCm
        val age = input.ageYears.coerceIn(10, 100)
        if (!w.isFinite() || !hCm.isFinite() || w !in 20.0..300.0 || hCm !in 100.0..240.0) {
            return null
        }

        val hM = hCm / 100.0
        val bmi = w / (hM * hM)
        val sexInt = if (input.isMale) 1 else 0

        val directBf = input.knownBodyFatPercent?.takeIf { it.isFinite() && it in 3.0..65.0 }
        val validImp = input.impedanceOhm?.takeIf { it in 100..1500 }

        val rawBfPercent = when {
            directBf != null -> directBf
            validImp != null -> estimateBodyFatFromImpedance(w, hCm, age, input.isMale, validImp)
            else -> (1.20 * bmi) + (0.23 * age) - (10.8 * sexInt) - 5.4 // Deurenberg et al.
        }
        val bfPct = rawBfPercent.coerceIn(4.0, 60.0)
        val fatMassKg = w * (bfPct / 100.0)
        val leanMassKg = (w - fatMassKg).coerceAtLeast(w * 0.35)

        // Bone mineral mass (standard scale BIA approximation anchored to lean mass & sex/height)
        val boneMassKg = if (input.isMale) {
            (0.050 * leanMassKg).coerceIn(1.5, 5.0)
        } else {
            (0.048 * leanMassKg).coerceIn(1.2, 4.2)
        }
        val muscleMassKg = (leanMassKg - boneMassKg).coerceAtLeast(w * 0.30)
        val muscleRatePct = (muscleMassKg / w) * 100.0

        // Skeletal muscle fraction (Janssen/typical BIA range ~48-56% male, ~38-46% female of weight)
        val skeletalFactor = if (input.isMale) 0.68 else 0.63
        val skeletalMassKg = (muscleMassKg * skeletalFactor).coerceAtLeast(w * 0.20)
        val skeletalPct = (skeletalMassKg / w) * 100.0

        // Hydration & protein breakdown of lean mass (sum of water + protein + bone ≈ leanMassKg)
        val waterFractionOfLean = if (input.isMale) 0.722 else 0.715
        val waterWeightKg = leanMassKg * waterFractionOfLean
        val bodyWaterPct = (waterWeightKg / w) * 100.0
        val proteinMassKg = (leanMassKg - waterWeightKg - boneMassKg).coerceAtLeast(w * 0.08)
        val proteinPct = (proteinMassKg / w) * 100.0

        // Subcutaneous & visceral fat estimates
        val subcRatio = if (input.isMale) 0.86 else 0.88
        val subcutaneousFatPct = (bfPct * subcRatio).coerceIn(3.0, bfPct)
        val visceralBase = if (input.isMale) {
            (bmi - 16.0) * 0.55 + (bfPct - 12.0) * 0.28 + (age - 20) * 0.08
        } else {
            (bmi - 16.5) * 0.48 + (bfPct - 19.0) * 0.24 + (age - 20) * 0.07
        }
        val visceralFat = visceralBase.coerceIn(1.0, 30.0)

        // Mifflin-St Jeor BMR
        val bmr = (10.0 * w + 6.25 * hCm - 5.0 * age + if (input.isMale) 5.0 else -161.0)
            .roundToInt()
            .coerceAtLeast(900)

        // Ideal body weight (Devine / healthy BMI 22 midpoint)
        val idealWeight = (22.0 * hM * hM)
        val targetBmi = if (bmi > 24.0) 23.8 else if (bmi < 18.5) 20.5 else bmi
        val recommendedTarget = (targetBmi * hM * hM)
        val weightControl = recommendedTarget - w

        val idealBfPct = if (input.isMale) 15.0 else 23.0
        val targetFatMass = recommendedTarget * (idealBfPct / 100.0)
        val fatControl = if (bfPct > idealBfPct + 2.0) -(fatMassKg - targetFatMass).coerceAtLeast(0.0)
        else if (bfPct < idealBfPct - 4.0) (targetFatMass - fatMassKg).coerceAtLeast(0.0)
        else 0.0

        val minMuscleRate = if (input.isMale) 72.0 else 64.0
        val muscleControl = if (muscleRatePct < minMuscleRate) {
            ((minMuscleRate / 100.0) * w - muscleMassKg).coerceAtLeast(0.0)
        } else 0.0

        val (bmiCategory, obesityCode) = when {
            bmi < 18.5 -> "Underweight" to "UW"
            bmi < 25.0 -> "Standard" to "STD"
            bmi < 30.0 -> "Overweight" to "OWT"
            else -> "Obese" to "OB"
        }

        // Body fat rating
        val bfRating = if (input.isMale) {
            when {
                bfPct < 10.0 -> CompositionRating.LOW
                bfPct <= 18.0 -> CompositionRating.OPTIMAL
                bfPct <= 23.0 -> CompositionRating.STANDARD
                else -> CompositionRating.HIGH
            }
        } else {
            when {
                bfPct < 18.0 -> CompositionRating.LOW
                bfPct <= 25.0 -> CompositionRating.OPTIMAL
                bfPct <= 31.0 -> CompositionRating.STANDARD
                else -> CompositionRating.HIGH
            }
        }

        val subcRating = if (input.isMale) {
            when {
                subcutaneousFatPct < 8.5 -> CompositionRating.LOW
                subcutaneousFatPct <= 16.5 -> CompositionRating.STANDARD
                else -> CompositionRating.HIGH
            }
        } else {
            when {
                subcutaneousFatPct < 16.0 -> CompositionRating.LOW
                subcutaneousFatPct <= 26.5 -> CompositionRating.STANDARD
                else -> CompositionRating.HIGH
            }
        }

        val visceralRating = when {
            visceralFat <= 9.0 -> CompositionRating.STANDARD
            visceralFat <= 14.0 -> CompositionRating.HIGH
            else -> CompositionRating.HIGH
        }

        val waterRating = if (input.isMale) {
            when {
                bodyWaterPct < 52.0 -> CompositionRating.LOW
                bodyWaterPct <= 58.0 -> CompositionRating.STANDARD
                bodyWaterPct <= 66.0 -> CompositionRating.EXCELLENT
                else -> CompositionRating.OPTIMAL
            }
        } else {
            when {
                bodyWaterPct < 45.0 -> CompositionRating.LOW
                bodyWaterPct <= 52.0 -> CompositionRating.STANDARD
                bodyWaterPct <= 60.0 -> CompositionRating.EXCELLENT
                else -> CompositionRating.OPTIMAL
            }
        }

        val muscleRating = if (input.isMale) {
            when {
                muscleRatePct < 68.0 -> CompositionRating.LOW
                muscleRatePct < 75.0 -> CompositionRating.STANDARD
                else -> CompositionRating.EXCELLENT
            }
        } else {
            when {
                muscleRatePct < 60.0 -> CompositionRating.LOW
                muscleRatePct < 68.0 -> CompositionRating.STANDARD
                else -> CompositionRating.EXCELLENT
            }
        }

        val skeletalRating = if (input.isMale) {
            when {
                skeletalPct < 44.0 -> CompositionRating.LOW
                skeletalPct <= 52.0 -> CompositionRating.STANDARD
                else -> CompositionRating.HIGH
            }
        } else {
            when {
                skeletalPct < 36.0 -> CompositionRating.LOW
                skeletalPct <= 44.0 -> CompositionRating.STANDARD
                else -> CompositionRating.HIGH
            }
        }

        val boneThresholdLow = if (input.isMale) {
            if (w < 65.0) 2.5 else if (w < 85.0) 3.1 else 3.4
        } else {
            if (w < 50.0) 1.9 else if (w < 70.0) 2.3 else 2.6
        }
        val boneRating = if (boneMassKg < boneThresholdLow) CompositionRating.LOW else CompositionRating.STANDARD

        val proteinRating = when {
            proteinPct < 15.0 -> CompositionRating.LOW
            proteinPct < 17.5 -> CompositionRating.STANDARD
            else -> CompositionRating.EXCELLENT
        }

        val expectedBmr = if (input.isMale) 1550 else 1300
        val bmrRating = if (bmr >= expectedBmr) CompositionRating.EXCELLENT else CompositionRating.STANDARD

        // Body Score (0..100) from healthy BMI, BF%, visceral fat, and hydration
        val bmiPenalty = ((kotlin.math.abs(bmi - 22.0) - 2.0).coerceAtLeast(0.0) * 3.0)
        val bfPenalty = ((kotlin.math.abs(bfPct - idealBfPct) - 2.0).coerceAtLeast(0.0) * 1.4)
        val visPenalty = ((visceralFat - 9.0).coerceAtLeast(0.0) * 2.5)
        val bodyScore = (96.0 - bmiPenalty - bfPenalty - visPenalty).roundToInt().coerceIn(40, 100)
        val scoreLabel = when {
            bodyScore >= 88 -> "Excellent"
            bodyScore >= 76 -> "Good"
            bodyScore >= 62 -> "Fair"
            else -> "Needs focus"
        }

        // Body Age estimate
        val ageOffset = (((bfPct - idealBfPct) * 0.42) + ((bmi - 22.0) * 0.38) + (if (muscleRatePct > (if (input.isMale) 76 else 68)) -2.5 else 0.0))
            .roundToInt()
            .coerceIn(-8, 15)
        val bodyAge = (age + ageOffset).coerceIn(18, 90)

        // Daily macros from BMR baseline (approx 24.5% protein / 45.5% carbs / 30% fat)
        val proteinG = ((bmr * 0.245) / 4.0).roundToInt()
        val carbsG = ((bmr * 0.455) / 4.0).roundToInt()
        val fatsG = ((bmr * 0.300) / 9.0).roundToInt()

        return BodyCompositionReport(
            weightKg = w,
            heightCm = hCm,
            ageYears = age,
            isMale = input.isMale,
            impedanceOhm = validImp,
            isImpedanceDerived = validImp != null && directBf == null,
            isDirectBodyFatInput = directBf != null,
            bodyScore = bodyScore,
            bodyScoreLabel = scoreLabel,
            bmi = bmi,
            bmiCategory = bmiCategory,
            obesityCode = obesityCode,
            bodyAge = bodyAge,
            bodyAgeDeltaYears = bodyAge - age,
            bodyFatPercent = bfPct,
            bodyFatRating = bfRating,
            fatMassKg = fatMassKg,
            subcutaneousFatPercent = subcutaneousFatPct,
            subcutaneousFatRating = subcRating,
            visceralFat = visceralFat,
            visceralFatRating = visceralRating,
            muscleMassKg = muscleMassKg,
            muscleMassRating = muscleRating,
            muscleRatePercent = muscleRatePct,
            skeletalMusclePercent = skeletalPct,
            skeletalMuscleMassKg = skeletalMassKg,
            skeletalMuscleRating = skeletalRating,
            boneMassKg = boneMassKg,
            boneMassRating = boneRating,
            leanBodyMassKg = leanMassKg,
            bodyWaterPercent = bodyWaterPct,
            bodyWaterRating = waterRating,
            waterWeightKg = waterWeightKg,
            proteinPercent = proteinPct,
            proteinMassKg = proteinMassKg,
            proteinRating = proteinRating,
            bmrKcal = bmr,
            bmrRating = bmrRating,
            idealBodyWeightKg = idealWeight,
            recommendedTargetWeightKg = recommendedTarget,
            weightControlKg = weightControl,
            fatControlKg = fatControl,
            muscleControlKg = muscleControl,
            dailyProteinGrams = proteinG,
            dailyCarbsGrams = carbsG,
            dailyFatsGrams = fatsG
        )
    }

    /**
     * Peer-reviewed standing foot-to-foot DXA-validated BIA fat-free mass equation:
     * `FFM = 13.055 + 0.204 * W + 0.394 * (H^2 / R) - 0.136 * age + 8.125 * sex`.
     */
    private fun estimateBodyFatFromImpedance(
        weightKg: Double,
        heightCm: Double,
        ageYears: Int,
        isMale: Boolean,
        impedanceOhm: Int
    ): Double {
        val sexInt = if (isMale) 1.0 else 0.0
        val impIndex = (heightCm * heightCm) / impedanceOhm.toDouble()
        val ffmKg = 13.055 + 0.204 * weightKg + 0.394 * impIndex - 0.136 * ageYears + 8.125 * sexInt
        val boundedFfm = ffmKg.coerceIn(weightKg * 0.40, weightKg * 0.96)
        return (((weightKg - boundedFfm) / weightKg) * 100.0).coerceIn(4.0, 60.0)
    }

    /**
     * Generates up to 3 concise, plain-English improvement tips strictly from
     * the user's real calculated metrics. Zero hype, zero medical claims.
     */
    fun buildImprovementTips(report: BodyCompositionReport): List<BodyImprovementTip> {
        val tips = mutableListOf<BodyImprovementTip>()
        val targetFatLossKg = kotlin.math.abs(report.fatControlKg)

        if (report.bmi < 18.5) {
            tips.add(
                BodyImprovementTip(
                    title = "Add steady fuel",
                    message = "Aim for 250 to 350 extra calories a day from balanced meals alongside strength training.",
                    tone = BodyTipTone.FOCUS
                )
            )
        } else if (report.bodyFatRating == CompositionRating.HIGH || targetFatLossKg >= 2.0) {
            val amount = if (targetFatLossKg >= 0.5) "around ${"%.1f".format(java.util.Locale.US, targetFatLossKg)} kg " else ""
            tips.add(
                BodyImprovementTip(
                    title = "Gradually trim body fat",
                    message = "Shifting ${amount}down with a mild 300 to 400 kcal daily deficit and ${report.dailyProteinGrams} g protein helps protect muscle.",
                    tone = BodyTipTone.FOCUS
                )
            )
        }

        if (report.visceralFatRating == CompositionRating.HIGH) {
            tips.add(
                BodyImprovementTip(
                    title = "Bring down core fat",
                    message = "Daily brisk walks, steady sleep, and fewer sugary drinks are the fastest levers for lowering visceral fat.",
                    tone = BodyTipTone.FOCUS
                )
            )
        }

        if (report.muscleMassRating == CompositionRating.LOW || report.muscleControlKg >= 0.5) {
            tips.add(
                BodyImprovementTip(
                    title = "Build lean muscle",
                    message = "Add 2 to 3 strength sessions a week focusing on progressive lifts, plus enough protein each day.",
                    tone = BodyTipTone.BOOST
                )
            )
        }

        if (report.bodyWaterRating == CompositionRating.LOW) {
            tips.add(
                BodyImprovementTip(
                    title = "Drink a bit more water",
                    message = "Your hydration reads slightly low. Sip water steadily across the day, especially before and after workouts.",
                    tone = BodyTipTone.BOOST
                )
            )
        }

        if (report.boneMassRating == CompositionRating.LOW) {
            tips.add(
                BodyImprovementTip(
                    title = "Support bone strength",
                    message = "Weight-bearing walks, lifting, and calcium and vitamin D-rich meals help keep bones strong long term.",
                    tone = BodyTipTone.BOOST
                )
            )
        }

        if (report.proteinRating == CompositionRating.LOW) {
            tips.add(
                BodyImprovementTip(
                    title = "Prioritize protein",
                    message = "Aim for roughly ${report.dailyProteinGrams} g of protein a day split across meals to support recovery.",
                    tone = BodyTipTone.BOOST
                )
            )
        }

        if (tips.isEmpty()) {
            tips.add(
                BodyImprovementTip(
                    title = "Strong balance right now",
                    message = "Keep your routine steady with regular movement, good sleep, and morning weigh-ins to track your trend.",
                    tone = BodyTipTone.GOOD
                )
            )
        } else if (report.bodyFatRating == CompositionRating.OPTIMAL || report.muscleMassRating == CompositionRating.EXCELLENT) {
            if (tips.size < 3) {
                tips.add(
                    BodyImprovementTip(
                        title = "Keep what is working",
                        message = "Your baseline looks solid. Stick to consistent morning check-ins rather than chasing day-to-day swings.",
                        tone = BodyTipTone.GOOD
                    )
                )
            }
        }

        return tips.take(3)
    }
}
