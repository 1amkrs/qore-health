package com.qorehealth.core.domain

import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.RoutineExerciseTarget
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.usecase.BodyCompositionInput
import com.qorehealth.core.domain.usecase.BodyCompositionMath
import com.qorehealth.core.domain.usecase.BodyTrainingGoal
import com.qorehealth.core.domain.usecase.GymMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyCompositionMathTest {

    @Test
    fun massConservationAndReferenceMetricsHold() {
        val report = BodyCompositionMath.calculate(
            BodyCompositionInput(
                weightKg = 73.0,
                heightCm = 171.0,
                ageYears = 25,
                isMale = true
            )
        )
        assertNotNull(report)
        report!!

        assertEquals(24.96, report.bmi, 0.05)
        assertEquals(73.0, report.fatMassKg + report.leanBodyMassKg, 0.05)
        assertEquals(report.leanBodyMassKg, report.muscleMassKg + report.boneMassKg, 0.05)
        assertEquals(report.leanBodyMassKg, report.waterWeightKg + report.proteinMassKg + report.boneMassKg, 0.05)
        assertTrue(report.bmrKcal in 1640..1710)
        assertTrue(report.bodyScore in 40..100)
        assertFalse(report.isImpedanceDerived)
        assertFalse(report.isDirectBodyFatInput)
    }

    @Test
    fun impedanceFlagAndDirectBodyFatAreHonored() {
        val withImp = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 73.0, heightCm = 171.0, ageYears = 25, isMale = true, impedanceOhm = 500)
        )!!
        assertTrue(withImp.isImpedanceDerived)
        assertFalse(withImp.isDirectBodyFatInput)

        val withDirectBf = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 73.0, heightCm = 171.0, ageYears = 25, isMale = true, knownBodyFatPercent = 17.74)
        )!!
        assertTrue(withDirectBf.isDirectBodyFatInput)
        assertEquals(17.74, withDirectBf.bodyFatPercent, 0.01)
    }

    @Test
    fun rejectsInvalidDimensions() {
        assertNull(BodyCompositionMath.calculate(BodyCompositionInput(0.0, 171.0, 25, true)))
        assertNull(BodyCompositionMath.calculate(BodyCompositionInput(73.0, 50.0, 25, true)))
    }

    @Test
    fun generatesConciseActionableImprovementTips() {
        val higherFat = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 88.0, heightCm = 171.0, ageYears = 25, isMale = true, impedanceOhm = 560)
        )!!
        val tips = BodyCompositionMath.buildImprovementTips(higherFat)
        assertTrue(tips.isNotEmpty() && tips.size <= 3)
        assertTrue(tips.any { it.title.contains("fat", ignoreCase = true) || it.title.contains("muscle", ignoreCase = true) })

        val fit = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 68.0, heightCm = 175.0, ageYears = 25, isMale = true, knownBodyFatPercent = 14.0)
        )!!
        val fitTips = BodyCompositionMath.buildImprovementTips(fit)
        assertTrue(fitTips.isNotEmpty() && fitTips.size <= 3)
    }

    @Test
    fun honorsCustomTargetWeightAndParsesImpedanceNote() {
        assertEquals(532, BodyCompositionMath.parseImpedanceFromNote("SSW526 · 532 Ω"))
        assertNull(BodyCompositionMath.parseImpedanceFromNote("Manual entry"))

        val cutReport = BodyCompositionMath.calculate(
            BodyCompositionInput(
                weightKg = 73.2,
                heightCm = 171.0,
                ageYears = 25,
                isMale = true,
                impedanceOhm = 532,
                targetWeightKg = 68.0
            )
        )!!
        assertTrue(cutReport.isCustomTargetWeight)
        assertEquals(68.0, cutReport.recommendedTargetWeightKg, 0.01)
        assertEquals(-5.2, cutReport.weightControlKg, 0.05)

        val gainReport = BodyCompositionMath.calculate(
            BodyCompositionInput(
                weightKg = 64.0,
                heightCm = 175.0,
                ageYears = 25,
                isMale = true,
                knownBodyFatPercent = 14.0,
                targetWeightKg = 70.0
            )
        )!!
        assertTrue(gainReport.isCustomTargetWeight)
        assertEquals(6.0, gainReport.weightControlKg, 0.05)
    }

    @Test
    fun recommendsTailoredWorkoutsForEachGoal() {
        val exFull = ExerciseDef("ex1", "Goblet Squat", MuscleGroup.QUADS, equipment = EquipmentType.DUMBBELL)
        val exBack = ExerciseDef("ex2", "Row", MuscleGroup.BACK, equipment = EquipmentType.DUMBBELL)
        val exChest = ExerciseDef("ex3", "Bench Press", MuscleGroup.CHEST, equipment = EquipmentType.BARBELL)
        val exercises = listOf(exFull, exBack, exChest)
        val fullBody = RoutineDef("r-full", "Full Body Express", exercises = listOf(RoutineExerciseTarget("ex1"), RoutineExerciseTarget("ex2"), RoutineExerciseTarget("ex3")))
        val pushDay = RoutineDef("r-push", "Push Strength", exercises = listOf(RoutineExerciseTarget("ex3"), RoutineExerciseTarget("ex2")))

        val fatLossReport = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 78.0, heightCm = 171.0, ageYears = 26, isMale = true, targetWeightKg = 70.0)
        )!!
        val fatLossRec = BodyCompositionMath.recommendWorkout(fatLossReport, listOf(fullBody, pushDay), exercises)
        assertEquals(BodyTrainingGoal.FAT_LOSS, fatLossRec.goal)
        assertEquals("r-full", fatLossRec.recommendedRoutineId)
        assertTrue(fatLossRec.recommendedCardioCategory == WorkoutCategory.RUN || fatLossRec.recommendedCardioCategory == WorkoutCategory.WALK)

        val gainReport = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 64.0, heightCm = 175.0, ageYears = 25, isMale = true, knownBodyFatPercent = 14.0, targetWeightKg = 70.0)
        )!!
        val gainRec = BodyCompositionMath.recommendWorkout(gainReport, listOf(fullBody, pushDay), exercises)
        assertEquals(BodyTrainingGoal.MUSCLE_GAIN, gainRec.goal)
        assertEquals(WorkoutCategory.WALK, gainRec.recommendedCardioCategory)

        val maintainReport = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 68.0, heightCm = 175.0, ageYears = 25, isMale = true, knownBodyFatPercent = 15.0, targetWeightKg = 68.0)
        )!!
        val emptyRoutineRec = BodyCompositionMath.recommendWorkout(maintainReport, emptyList(), exercises)
        assertEquals(BodyTrainingGoal.MAINTAIN, emptyRoutineRec.goal)
        assertNull(emptyRoutineRec.recommendedRoutineId)
        assertTrue(emptyRoutineRec.suggestedMuscles.isNotEmpty())
    }

    @Test
    fun strictlyFiltersEquipmentAndManualGoalOverride() {
        val bwSquat = ExerciseDef("fdb-bodyweight-squat", "Bodyweight Squat", MuscleGroup.QUADS, equipment = EquipmentType.BODYWEIGHT)
        val bwLunge = ExerciseDef("fdb-bodyweight-walking-lunge", "Bodyweight Walking Lunge", MuscleGroup.QUADS, equipment = EquipmentType.BODYWEIGHT)
        val pushup = ExerciseDef("ex-pushup", "Push-up", MuscleGroup.CHEST, equipment = EquipmentType.BODYWEIGHT)
        val pullup = ExerciseDef("ex-pullup", "Pull-up", MuscleGroup.BACK, equipment = EquipmentType.BODYWEIGHT)
        val dip = ExerciseDef("ex-chest-dip", "Chest Dip", MuscleGroup.CHEST, equipment = EquipmentType.BODYWEIGHT)
        val deadBug = ExerciseDef("ex-dead-bug", "Dead Bug", MuscleGroup.CORE, equipment = EquipmentType.BODYWEIGHT)
        val plank = ExerciseDef("ex-plank", "Plank", MuscleGroup.CORE, equipment = EquipmentType.BODYWEIGHT)
        val gluteHam = ExerciseDef("ex-glute-ham", "Nordic Curl", MuscleGroup.HAMSTRINGS, equipment = EquipmentType.BODYWEIGHT)
        val hangingKnee = ExerciseDef("ex-hanging-knee", "Hanging Knee Raise", MuscleGroup.CORE, equipment = EquipmentType.BODYWEIGHT)
        val benchBb = ExerciseDef("ex-bench-barbell", "Barbell Bench Press", MuscleGroup.CHEST, equipment = EquipmentType.BARBELL)
        val dbRow = ExerciseDef("ex-db-row", "DB Row", MuscleGroup.BACK, equipment = EquipmentType.DUMBBELL)
        val exercises = listOf(bwSquat, bwLunge, pushup, pullup, dip, deadBug, plank, gluteHam, hangingKnee, benchBb, dbRow)

        val gymRoutine = RoutineDef("r-gym", "Full Body Gym", exercises = listOf(RoutineExerciseTarget("ex-bench-barbell"), RoutineExerciseTarget("ex-db-row")))
        val bwRoutine = RoutineDef("r-bw", "Bodyweight Full", exercises = listOf(RoutineExerciseTarget("ex-pushup"), RoutineExerciseTarget("fdb-bodyweight-squat"), RoutineExerciseTarget("ex-plank")))

        val report = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 68.0, heightCm = 175.0, ageYears = 25, isMale = true, knownBodyFatPercent = 15.0)
        )!!
        // Manual override to FAT_LOSS + BODYWEIGHT must NEVER pick gymRoutine
        val recBw = BodyCompositionMath.recommendWorkout(
            report = report,
            routines = listOf(gymRoutine),
            exercises = exercises,
            equipmentPlace = EquipmentPlace.BODYWEIGHT,
            goalOverride = BodyTrainingGoal.FAT_LOSS
        )
        assertEquals(BodyTrainingGoal.FAT_LOSS, recBw.goal)
        assertTrue(recBw.isManualGoal)
        assertNull(recBw.recommendedRoutineId)
        assertTrue(recBw.recommendedProgramIds.all { it in setOf("tpl-bw-basics") })

        val recWithBw = BodyCompositionMath.recommendWorkout(
            report = report,
            routines = listOf(gymRoutine, bwRoutine),
            exercises = exercises,
            equipmentPlace = EquipmentPlace.BODYWEIGHT,
            goalOverride = BodyTrainingGoal.FAT_LOSS
        )
        assertEquals("r-bw", recWithBw.recommendedRoutineId)

        // Focus generator must NEVER silently fall back to barbell when BODYWEIGHT lacks a muscle
        val strictFocus = GymMath.buildMuscleFocusExercises(
            selectedMuscles = setOf(MuscleGroup.FOREARMS),
            catalog = listOf(benchBb, dbRow),
            allowedEquipment = EquipmentPlace.BODYWEIGHT.allowed
        )
        assertTrue(strictFocus.isEmpty())
    }

    @Test
    fun segal1988MatchesReferenceScaleAndStaysMonotonic() {
        val ref = BodyCompositionMath.calculate(
            BodyCompositionInput(
                weightKg = 73.0,
                heightCm = 171.0,
                ageYears = 25,
                isMale = true,
                impedanceOhm = 532
            )
        )!!
        assertEquals(17.45, ref.bodyFatPercent, 0.25)
        assertEquals(60.26, ref.leanBodyMassKg, 0.3)
        assertEquals(59.60, ref.bodyWaterPercent, 0.4)
        assertEquals(57.25, ref.muscleMassKg, 0.3)
        assertEquals(3.01, ref.boneMassKg, 0.1)
        assertEquals(25, ref.bodyAge)

        assertTrue(BodyCompositionMath.isDerivedBodyFatNote("BIA from 532 Ω"))
        assertFalse(BodyCompositionMath.isDerivedBodyFatNote("Logged via Body Composition"))

        // Higher resistance must monotonically increase estimated body fat % across blend zones
        val maleSeries = (350..850 step 50).map { r ->
            BodyCompositionMath.calculate(
                BodyCompositionInput(weightKg = 90.0, heightCm = 175.0, ageYears = 35, isMale = true, impedanceOhm = r)
            )!!.bodyFatPercent
        }
        assertTrue(maleSeries.zipWithNext().all { (a, b) -> b >= a })

        val femaleSeries = (400..850 step 50).map { r ->
            BodyCompositionMath.calculate(
                BodyCompositionInput(weightKg = 78.0, heightCm = 163.0, ageYears = 36, isMale = false, impedanceOhm = r)
            )!!.bodyFatPercent
        }
        assertTrue(femaleSeries.zipWithNext().all { (a, b) -> b >= a })
    }
}
