package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.ProgramTemplate
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.WorkoutCategory
import kotlinx.serialization.Serializable
import kotlin.math.abs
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
    val knownBodyFatPercent: Double? = null,
    val targetWeightKg: Double? = null
)

@Serializable
enum class BodyTrainingGoal(val label: String) {
    FAT_LOSS("Fat loss"),
    MUSCLE_GAIN("Build muscle"),
    RECOMP("Lean & tone"),
    MAINTAIN("Stay balanced")
}

@Serializable
data class BodyWorkoutRecommendation(
    val goal: BodyTrainingGoal,
    val headline: String,
    val summary: String,
    val currentWeightKg: Double,
    val targetWeightKg: Double,
    val weightDeltaKg: Double,
    val isCustomTarget: Boolean,
    val recommendedRoutineId: String?,
    val recommendedRoutineName: String?,
    val recommendedRoutineReason: String?,
    val recommendedCardioCategory: WorkoutCategory,
    val recommendedCardioMinutes: Int,
    val recommendedCardioLabel: String,
    val suggestedMuscles: Set<MuscleGroup>,
    val weeklyCardioSessions: Int,
    val weeklyStrengthSessions: Int,
    val dailyProteinGrams: Int,
    val isManualGoal: Boolean = false,
    val recommendedProgramIds: List<String> = emptyList()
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
    val dailyFatsGrams: Int,
    val isCustomTargetWeight: Boolean = false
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

    private val IMPEDANCE_NOTE_REGEX = Regex("(\\d+)\\s*Ω")

    fun parseImpedanceFromNote(note: String?): Int? =
        note?.let { IMPEDANCE_NOTE_REGEX.find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
            ?.takeIf { it in 100..1500 }

    /**
     * Identifies historical body-fat rows auto-computed from raw impedance by an earlier
     * formula version so manual weigh-ins never reuse stale derived values as direct input.
     */
    fun isDerivedBodyFatNote(note: String?): Boolean =
        note?.trim()?.startsWith("BIA from ", ignoreCase = true) == true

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

        // Ideal body weight (healthy BMI 22 midpoint) + optional user target override
        val idealWeight = (22.0 * hM * hM)
        val targetBmi = if (bmi > 24.0) 23.8 else if (bmi < 18.5) 20.5 else bmi
        val autoTarget = (targetBmi * hM * hM)
        val customTarget = input.targetWeightKg?.takeIf { it.isFinite() && it in 25.0..250.0 }
        val isCustomTarget = customTarget != null
        val recommendedTarget = customTarget ?: autoTarget
        val weightControl = recommendedTarget - w

        val idealBfPct = if (input.isMale) 15.0 else 23.0
        val targetFatMass = recommendedTarget * (idealBfPct / 100.0)
        val fatControl = if (bfPct > idealBfPct + 2.0 || (isCustomTarget && weightControl < -0.5)) {
            -(fatMassKg - targetFatMass).coerceAtLeast(0.0)
        } else if (bfPct < idealBfPct - 4.0) {
            (targetFatMass - fatMassKg).coerceAtLeast(0.0)
        } else 0.0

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
            dailyFatsGrams = fatsG,
            isCustomTargetWeight = isCustomTarget
        )
    }

    /**
     * Peer-reviewed Segal et al. (1988) fatness-specific BIA fat-free mass equations
     * (Am J Clin Nutr 1988;47(1):7-14), smoothly blended across a 5% transition band
     * (20-25% men, 30-35% women) to eliminate step discontinuities between subgroups.
     *
     * Live verified against physical Dr Trust SSW526 (73.0 kg, 171 cm, 25M, 532 Ω):
     * FFM = 60.26 kg (BF = 17.45%) vs reference app FFM = 60.05 kg (BF = 17.74%).
     */
    private fun estimateBodyFatFromImpedance(
        weightKg: Double,
        heightCm: Double,
        ageYears: Int,
        isMale: Boolean,
        impedanceOhm: Int
    ): Double {
        val h2 = heightCm * heightCm
        val r = impedanceOhm.toDouble()
        val ffmKg = if (isMale) {
            val ffmLean = 0.00066360 * h2 - 0.02117 * r + 0.62854 * weightKg - 0.12380 * ageYears + 9.33285
            val ffmHigh = 0.00088580 * h2 - 0.02999 * r + 0.42688 * weightKg - 0.07002 * ageYears + 14.52435
            val bfLean = ((weightKg - ffmLean) / weightKg) * 100.0
            val t = ((bfLean - 20.0) / 5.0).coerceIn(0.0, 1.0)
            ffmLean * (1.0 - t) + ffmHigh * t
        } else {
            val ffmLean = 0.00064602 * h2 - 0.01397 * r + 0.42087 * weightKg + 10.43485
            val ffmHigh = 0.00091186 * h2 - 0.01466 * r + 0.29990 * weightKg - 0.07012 * ageYears + 9.37938
            val bfLean = ((weightKg - ffmLean) / weightKg) * 100.0
            val t = ((bfLean - 30.0) / 5.0).coerceIn(0.0, 1.0)
            ffmLean * (1.0 - t) + ffmHigh * t
        }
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

        if (report.bmi < 18.5 || (report.isCustomTargetWeight && report.weightControlKg >= 1.0 && report.bodyFatRating != CompositionRating.HIGH)) {
            val goalText = "${"%.1f".format(java.util.Locale.US, report.recommendedTargetWeightKg)} kg"
            tips.add(
                BodyImprovementTip(
                    title = "Add steady fuel",
                    message = "Aim for 250 to 350 extra calories a day with ${report.dailyProteinGrams} g protein to build toward $goalText.",
                    tone = BodyTipTone.FOCUS
                )
            )
        } else if (report.bodyFatRating == CompositionRating.HIGH || targetFatLossKg >= 2.0 || (report.isCustomTargetWeight && report.weightControlKg <= -1.0)) {
            val deltaKg = if (report.isCustomTargetWeight && report.weightControlKg <= -0.5) {
                abs(report.weightControlKg)
            } else {
                targetFatLossKg
            }
            val amount = if (deltaKg >= 0.5) "around ${"%.1f".format(java.util.Locale.US, deltaKg)} kg " else ""
            tips.add(
                BodyImprovementTip(
                    title = "Gradually trim body fat",
                    message = "Shifting ${amount}down with a mild 300 to 400 calorie daily deficit and ${report.dailyProteinGrams} g protein helps protect muscle.",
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

    /**
     * Strictly verifies every exercise in a routine can be performed with the selected equipment.
     * Unknown exercise IDs fail closed for restricted categories so gym gear never leaks into home workouts.
     */
    fun isRoutineDoable(
        routine: RoutineDef,
        exerciseMap: Map<String, ExerciseDef>,
        equipmentPlace: EquipmentPlace
    ): Boolean {
        if (equipmentPlace == EquipmentPlace.ALL) return routine.exercises.isNotEmpty()
        if (routine.exercises.isEmpty()) return false
        return routine.exercises.all { target ->
            exerciseMap[target.exerciseId]?.equipment in equipmentPlace.allowed
        }
    }

    /** Strictly verifies every exercise across all days of a program fits the selected equipment. */
    fun isProgramDoable(
        template: ProgramTemplate,
        exerciseMap: Map<String, ExerciseDef>,
        equipmentPlace: EquipmentPlace
    ): Boolean {
        if (equipmentPlace == EquipmentPlace.ALL) return true
        val allIds = template.days.flatMap { d -> d.exercises.map { it.exerciseId } }
        if (allIds.isEmpty()) return false
        return allIds.all { id ->
            val eq = exerciseMap[id]?.equipment
            eq != null && eq in equipmentPlace.allowed
        }
    }

    /** Strict goal-to-program mapping so only relevant programs appear for the chosen goal. */
    fun programFitsGoal(template: ProgramTemplate, goal: BodyTrainingGoal): Boolean = when (goal) {
        BodyTrainingGoal.FAT_LOSS -> template.id in setOf(
            "tpl-express-30", "tpl-bw-basics", "tpl-fullbody-3", "tpl-minimal-2", "tpl-athlete", "tpl-home-db-3"
        )
        BodyTrainingGoal.MUSCLE_GAIN -> template.id in setOf(
            "tpl-ppl-6", "tpl-upper-lower-4", "tpl-strength-5x5", "tpl-phul", "tpl-bro-5", "tpl-home-db-3", "tpl-cali-ppl", "tpl-powerbuild"
        )
        BodyTrainingGoal.RECOMP -> template.id in setOf(
            "tpl-upper-lower-4", "tpl-fullbody-3", "tpl-phul", "tpl-glute-lower", "tpl-home-db-3", "tpl-express-30", "tpl-bw-basics", "tpl-cali-ppl"
        )
        BodyTrainingGoal.MAINTAIN -> template.id in setOf(
            "tpl-fullbody-3", "tpl-minimal-2", "tpl-upper-lower-4", "tpl-home-db-3", "tpl-express-30", "tpl-bw-basics"
        )
    }

    /** Checks whether a saved routine matches the selected training goal. */
    fun routineMatchesGoal(
        routine: RoutineDef,
        goal: BodyTrainingGoal,
        exerciseMap: Map<String, ExerciseDef>
    ): Boolean {
        if (routine.exercises.isEmpty()) return false
        val name = routine.name.lowercase()
        val folder = routine.folder.lowercase()
        val muscleCount = routine.exercises.mapNotNull { exerciseMap[it.exerciseId]?.primaryMuscle }.toSet().size
        return when (goal) {
            BodyTrainingGoal.FAT_LOSS ->
                "full" in name || "express" in name || "circuit" in name || "bodyweight" in name ||
                    "minimal" in name || "hiit" in name || "condition" in folder || muscleCount >= 3
            BodyTrainingGoal.MUSCLE_GAIN ->
                "push" in name || "pull" in name || "leg" in name || "upper" in name || "lower" in name ||
                    "full" in name || "5×5" in name || "5x5" in name || "strength" in name ||
                    "hyper" in name || "chest" in name || "back" in name || "arm" in name || "shoulder" in name ||
                    "ppl" in folder || routine.exercises.size >= 3
            BodyTrainingGoal.RECOMP ->
                "full" in name || "upper" in name || "lower" in name || "push" in name || "pull" in name ||
                    "bodyweight" in name || "express" in name || muscleCount >= 2
            BodyTrainingGoal.MAINTAIN ->
                "full" in name || "upper" in name || "lower" in name || "minimal" in name ||
                    "bodyweight" in name || "express" in name || routine.exercises.size in 2..6
        }
    }

    /** Returns strictly doable, goal-aligned program templates from the catalog. */
    fun recommendPrograms(
        goal: BodyTrainingGoal,
        equipmentPlace: EquipmentPlace,
        exercises: List<ExerciseDef>
    ): List<ProgramTemplate> {
        val exerciseMap = exercises.associateBy { it.id }
        return GymProgramsCatalog.templates.filter { tpl ->
            isProgramDoable(tpl, exerciseMap, equipmentPlace) && programFitsGoal(tpl, goal)
        }
    }

    /**
     * Resolves goal strictly (manual override wins over Body Composition auto-mode) and returns
     * only doable, goal-aligned routines and programs with zero equipment leakage.
     */
    fun recommendForGoalOnly(
        goal: BodyTrainingGoal,
        routines: List<RoutineDef>,
        exercises: List<ExerciseDef>,
        equipmentPlace: EquipmentPlace,
        todayRoutine: RoutineDef? = null
    ): BodyWorkoutRecommendation {
        val exerciseMap = exercises.associateBy { it.id }
        val doableGoalRoutines = routines.filter {
            isRoutineDoable(it, exerciseMap, equipmentPlace) && routineMatchesGoal(it, goal, exerciseMap)
        }
        val pickedRoutine = pickBestRoutine(doableGoalRoutines, goal, exerciseMap, todayRoutine)
        val cardio = defaultCardioForGoal(goal, bmi = 22.0, visceralHigh = false)
        val programIds = recommendPrograms(goal, equipmentPlace, exercises).take(3).map { it.id }
        val muscles = defaultMusclesForGoal(goal, visceralHigh = false)
        val headline = when (goal) {
            BodyTrainingGoal.FAT_LOSS -> "${cardio.label} + full-body lifts"
            BodyTrainingGoal.MUSCLE_GAIN -> "Progressive lifts + easy walks"
            BodyTrainingGoal.RECOMP -> "Strength + steady conditioning"
            BodyTrainingGoal.MAINTAIN -> "Balanced weekly split"
        }
        val summary = "${cardio.weeklyStrength} strength + ${cardio.weeklyCardio} cardio / week · ${equipmentPlace.label}"
        return BodyWorkoutRecommendation(
            goal = goal,
            headline = headline,
            summary = summary,
            currentWeightKg = 0.0,
            targetWeightKg = 0.0,
            weightDeltaKg = 0.0,
            isCustomTarget = false,
            recommendedRoutineId = pickedRoutine?.id,
            recommendedRoutineName = pickedRoutine?.name,
            recommendedRoutineReason = pickedRoutine?.let { reasonForGoal(goal) },
            recommendedCardioCategory = cardio.category,
            recommendedCardioMinutes = cardio.minutes,
            recommendedCardioLabel = cardio.label,
            suggestedMuscles = muscles,
            weeklyCardioSessions = cardio.weeklyCardio,
            weeklyStrengthSessions = cardio.weeklyStrength,
            dailyProteinGrams = 0,
            isManualGoal = true,
            recommendedProgramIds = programIds
        )
    }

    /**
     * Connects the user's real body composition report and target weight directly
     * to strictly doable, goal-aligned workout picks without inventing fake routines.
     */
    fun recommendWorkout(
        report: BodyCompositionReport,
        routines: List<RoutineDef>,
        exercises: List<ExerciseDef>,
        equipmentPlace: EquipmentPlace = EquipmentPlace.ALL,
        todayRoutine: RoutineDef? = null,
        goalOverride: BodyTrainingGoal? = null
    ): BodyWorkoutRecommendation {
        val delta = report.weightControlKg
        val goal = goalOverride ?: when {
            delta <= -1.0 -> BodyTrainingGoal.FAT_LOSS
            !report.isCustomTargetWeight && report.bmi >= 25.0 -> BodyTrainingGoal.FAT_LOSS
            report.bodyFatRating == CompositionRating.HIGH && delta <= 0.5 -> BodyTrainingGoal.FAT_LOSS
            report.bmi < 18.5 -> BodyTrainingGoal.MUSCLE_GAIN
            delta >= 1.0 && report.bodyFatRating != CompositionRating.HIGH -> BodyTrainingGoal.MUSCLE_GAIN
            report.bodyFatRating == CompositionRating.HIGH && delta > 0.5 -> BodyTrainingGoal.RECOMP
            report.muscleMassRating == CompositionRating.LOW || report.visceralFatRating == CompositionRating.HIGH -> BodyTrainingGoal.RECOMP
            else -> BodyTrainingGoal.MAINTAIN
        }

        val visceralHigh = report.visceralFatRating == CompositionRating.HIGH
        val cardio = defaultCardioForGoal(goal, bmi = report.bmi, visceralHigh = visceralHigh)
        val exerciseMap = exercises.associateBy { it.id }

        // Strict filter: ONLY doable for equipmentPlace AND aligned with goal!
        val strictRoutines = routines.filter {
            isRoutineDoable(it, exerciseMap, equipmentPlace) && routineMatchesGoal(it, goal, exerciseMap)
        }
        val pickedRoutine = pickBestRoutine(strictRoutines, goal, exerciseMap, todayRoutine)
        val programIds = recommendPrograms(goal, equipmentPlace, exercises).take(3).map { it.id }
        val suggestedMuscles = defaultMusclesForGoal(goal, visceralHigh)

        val targetStr = "%.1f".format(java.util.Locale.US, report.recommendedTargetWeightKg)
        val headline = when (goal) {
            BodyTrainingGoal.FAT_LOSS -> "${cardio.label} + lifts"
            BodyTrainingGoal.MUSCLE_GAIN -> "Progressive lifts + walks"
            BodyTrainingGoal.RECOMP -> "Tone up + conditioning"
            BodyTrainingGoal.MAINTAIN -> "Steady weekly balance"
        }
        val summary = when (goal) {
            BodyTrainingGoal.FAT_LOSS -> "${cardio.weeklyStrength} lifts + ${cardio.weeklyCardio} cardio/wk · ${report.dailyProteinGrams}g protein"
            BodyTrainingGoal.MUSCLE_GAIN -> "${cardio.weeklyStrength} lifts + ${cardio.weeklyCardio} walks/wk · ${report.dailyProteinGrams}g protein"
            BodyTrainingGoal.RECOMP -> "${cardio.weeklyStrength} lifts + ${cardio.weeklyCardio} cardio/wk · ${report.dailyProteinGrams}g protein"
            BodyTrainingGoal.MAINTAIN -> "${cardio.weeklyStrength} lifts + ${cardio.weeklyCardio} cardio/wk · hold ~$targetStr kg"
        }

        return BodyWorkoutRecommendation(
            goal = goal,
            headline = headline,
            summary = summary,
            currentWeightKg = report.weightKg,
            targetWeightKg = report.recommendedTargetWeightKg,
            weightDeltaKg = report.weightControlKg,
            isCustomTarget = report.isCustomTargetWeight,
            recommendedRoutineId = pickedRoutine?.id,
            recommendedRoutineName = pickedRoutine?.name,
            recommendedRoutineReason = pickedRoutine?.let { reasonForGoal(goal) },
            recommendedCardioCategory = cardio.category,
            recommendedCardioMinutes = cardio.minutes,
            recommendedCardioLabel = cardio.label,
            suggestedMuscles = suggestedMuscles,
            weeklyCardioSessions = cardio.weeklyCardio,
            weeklyStrengthSessions = cardio.weeklyStrength,
            dailyProteinGrams = report.dailyProteinGrams,
            isManualGoal = goalOverride != null,
            recommendedProgramIds = programIds
        )
    }

    private fun defaultCardioForGoal(goal: BodyTrainingGoal, bmi: Double, visceralHigh: Boolean): CardioPlan =
        when (goal) {
            BodyTrainingGoal.FAT_LOSS -> if (bmi >= 27.0 || visceralHigh) {
                CardioPlan(WorkoutCategory.WALK, 30, "30 min walk", 3, 3)
            } else {
                CardioPlan(WorkoutCategory.RUN, 25, "25 min run", 3, 3)
            }
            BodyTrainingGoal.MUSCLE_GAIN -> CardioPlan(WorkoutCategory.WALK, 15, "15 min walk", 2, 4)
            BodyTrainingGoal.RECOMP -> if (visceralHigh) {
                CardioPlan(WorkoutCategory.WALK, 25, "25 min walk", 2, 3)
            } else {
                CardioPlan(WorkoutCategory.HIIT, 20, "20 min HIIT", 2, 3)
            }
            BodyTrainingGoal.MAINTAIN -> CardioPlan(WorkoutCategory.RUN, 20, "20 min run", 2, 3)
        }

    private fun defaultMusclesForGoal(goal: BodyTrainingGoal, visceralHigh: Boolean): Set<MuscleGroup> =
        when (goal) {
            BodyTrainingGoal.FAT_LOSS -> if (visceralHigh) {
                setOf(MuscleGroup.CORE, MuscleGroup.BACK, MuscleGroup.QUADS)
            } else {
                setOf(MuscleGroup.QUADS, MuscleGroup.BACK, MuscleGroup.CHEST)
            }
            BodyTrainingGoal.MUSCLE_GAIN -> setOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS)
            BodyTrainingGoal.RECOMP -> setOf(MuscleGroup.GLUTES, MuscleGroup.BACK, MuscleGroup.CORE)
            BodyTrainingGoal.MAINTAIN -> setOf(MuscleGroup.QUADS, MuscleGroup.BACK, MuscleGroup.SHOULDERS)
        }

    private fun reasonForGoal(goal: BodyTrainingGoal): String = when (goal) {
        BodyTrainingGoal.FAT_LOSS -> "Full-body lifts protect muscle while leaning out"
        BodyTrainingGoal.MUSCLE_GAIN -> "Compound lifts for strength and size"
        BodyTrainingGoal.RECOMP -> "Balanced lifting to tone up"
        BodyTrainingGoal.MAINTAIN -> "Steady strength work to stay sharp"
    }

    private fun pickBestRoutine(
        candidates: List<RoutineDef>,
        goal: BodyTrainingGoal,
        exerciseMap: Map<String, ExerciseDef>,
        todayRoutine: RoutineDef?
    ): RoutineDef? = candidates.maxByOrNull { r ->
        var score = 0.0
        val matched = r.exercises.mapNotNull { exerciseMap[it.exerciseId] }
        val uniqueMuscles = matched.map { it.primaryMuscle }.toSet().size
        score += when (goal) {
            BodyTrainingGoal.FAT_LOSS, BodyTrainingGoal.RECOMP -> uniqueMuscles * 1.2
            BodyTrainingGoal.MUSCLE_GAIN -> (r.exercises.size.coerceAtMost(8)) * 0.7 + uniqueMuscles * 0.4
            BodyTrainingGoal.MAINTAIN -> uniqueMuscles * 0.9
        }
        val lower = r.name.lowercase()
        score += when (goal) {
            BodyTrainingGoal.FAT_LOSS -> if ("full" in lower || "express" in lower || "bodyweight" in lower) 3.0 else 0.5
            BodyTrainingGoal.MUSCLE_GAIN -> if ("push" in lower || "pull" in lower || "upper" in lower || "strength" in lower) 2.5 else 1.0
            BodyTrainingGoal.RECOMP -> if ("full" in lower || "upper" in lower || "lower" in lower) 2.5 else 1.0
            BodyTrainingGoal.MAINTAIN -> if ("full" in lower || "minimal" in lower) 2.5 else 1.0
        }
        if (todayRoutine?.id == r.id) score += 2.0
        score
    }

    private data class CardioPlan(
        val category: WorkoutCategory,
        val minutes: Int,
        val label: String,
        val weeklyCardio: Int,
        val weeklyStrength: Int
    )
}
