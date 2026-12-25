package com.qorehealth.core.domain

import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutSetLog
import com.qorehealth.core.domain.usecase.GymCatalog
import com.qorehealth.core.domain.usecase.GymMath
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GymMathTest {

    @Test
    fun volumeAnd1RmExcludeWarmups() {
        val entry = ExerciseLogEntry(
            exerciseId = "ex-bench-barbell",
            exerciseName = "Barbell Bench Press",
            primaryMuscle = MuscleGroup.CHEST,
            sets = listOf(
                WorkoutSetLog(1, SetType.WARMUP, reps = 10, weightKg = 40.0, completed = true),
                WorkoutSetLog(2, SetType.WORKING, reps = 10, weightKg = 80.0, completed = true),
                WorkoutSetLog(3, SetType.WORKING, reps = 8, weightKg = 80.0, completed = true),
                WorkoutSetLog(4, SetType.WORKING, reps = 8, weightKg = 80.0, completed = false)
            )
        )
        assertEquals(1440.0, GymMath.entryVolumeKg(entry), 0.01)
        assertEquals(2, GymMath.completedWorkingSets(listOf(entry)))
        assertEquals("1.4 t", GymMath.formatVolumeShort(1440.0))
        assertEquals(100.0, GymMath.estimate1RmKg(75.0, 10), 0.01)
        assertEquals(100.0, GymMath.estimate1RmKg(100.0, 1), 0.01)
    }

    @Test
    fun prDetectionRequiresPriorHistory() {
        val set = WorkoutSetLog(1, SetType.WORKING, reps = 10, weightKg = 80.0, completed = true)
        assertFalse(GymMath.isNewPersonalRecord(set, priorBest1RmKg = null))
        assertTrue(GymMath.isNewPersonalRecord(set, priorBest1RmKg = 100.0))
        assertFalse(GymMath.isNewPersonalRecord(set, priorBest1RmKg = 110.0))
    }

    @Test
    fun muscleFocusBalancesAcrossSelectedGroups() {
        val picked = GymMath.buildMuscleFocusExercises(
            selectedMuscles = setOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS),
            catalog = GymCatalog.starterExercises,
            maxExercises = 6
        )
        assertEquals(6, picked.size)
        assertEquals(3, picked.count { it.primaryMuscle == MuscleGroup.CHEST })
        assertEquals(3, picked.count { it.primaryMuscle == MuscleGroup.TRICEPS })
    }

    @Test
    fun progressStatsAndExerciseHistoryAggregateRealSessions() {
        val tz = TimeZone.UTC
        val s1 = GymSessionRecord(
            workoutId = "g1",
            title = "Push",
            startedAtEpochMs = 1_766_534_400_000L, // 2025-12-24T00:00:00Z (Wed)
            durationMinutes = 45,
            entries = listOf(
                ExerciseLogEntry(
                    exerciseId = "ex-bench-barbell",
                    exerciseName = "Barbell Bench Press",
                    primaryMuscle = MuscleGroup.CHEST,
                    sets = listOf(WorkoutSetLog(1, SetType.WORKING, reps = 8, weightKg = 80.0, completed = true, isPr = true))
                )
            ),
            totalVolumeKg = 640.0,
            totalSets = 1,
            prCount = 1
        )
        val exStats = GymMath.computeExerciseStats("ex-bench-barbell", listOf(s1))
        assertEquals(1, exStats.sessionCount)
        assertEquals(80.0, exStats.bestWeightKg!!, 0.01)
        assertEquals("80 kg×8", exStats.lastPerformedSummary)

        val exStatsLb = GymMath.computeExerciseStats("ex-bench-barbell", listOf(s1), WeightUnit.LB)
        assertEquals("176.5 lb×8", exStatsLb.lastPerformedSummary)
        assertEquals("1 set", GymMath.formatSetCount(1))
        assertEquals("2 sets", GymMath.formatSetCount(2))
        assertEquals("1 working set", GymMath.formatWorkingSetCount(1))

        val progress = GymMath.computeGymProgressStats(listOf(s1), LocalDate(2025, 12, 25), tz)
        assertEquals(1, progress.totalSessions)
        assertEquals(1, progress.weeklySessions)
        assertEquals(1, progress.streakDays)
        assertEquals(1, progress.totalPrs)
    }

    @Test
    fun platesConversionProgressionAndRotationWorkCorrectly() {
        val kgPlates = GymMath.computePlatesPerSide(targetWeight = 100.0, barWeight = 20.0, unit = WeightUnit.KG)
        assertEquals(listOf(25.0, 15.0), kgPlates)
        val lbPlates = GymMath.computePlatesPerSide(targetWeight = 135.0, barWeight = 45.0, unit = WeightUnit.LB)
        assertEquals(listOf(45.0), lbPlates)
        assertEquals(100.0, GymMath.displayToKg(GymMath.kgToDisplay(100.0, WeightUnit.LB), WeightUnit.LB), 0.01)

        val s1 = GymSessionRecord(
            workoutId = "g1",
            title = "Push",
            startedAtEpochMs = 1_766_534_400_000L,
            durationMinutes = 40,
            entries = listOf(
                ExerciseLogEntry(
                    "ex-bench-barbell",
                    "Barbell Bench Press",
                    MuscleGroup.CHEST,
                    listOf(
                        WorkoutSetLog(1, SetType.WORKING, reps = 8, weightKg = 80.0, completed = true),
                        WorkoutSetLog(2, SetType.WORKING, reps = 8, weightKg = 80.0, completed = true)
                    )
                )
            ),
            totalVolumeKg = 1280.0,
            totalSets = 2,
            prCount = 0
        )
        val suggestion = GymMath.suggestNextProgression("ex-bench-barbell", listOf(s1), WeightUnit.KG)
        assertEquals(82.5, suggestion!!.suggestedWeightKg!!, 0.01)
        assertEquals(1, GymMath.computeExerciseHistoryPoints("ex-bench-barbell", listOf(s1)).size)

        val load = GymMath.computeMuscleSetLoadLast7Days(listOf(s1), LocalDate(2025, 12, 25), TimeZone.UTC)
        assertEquals(2, load[MuscleGroup.CHEST])

        val push = RoutineDef("r1", "Push", "PPL", emptyList())
        val pull = RoutineDef("r2", "Pull", "PPL", emptyList())
        assertEquals("Pull", GymMath.resolveNextRotationRoutine(listOf(push, pull), listOf(s1))?.name)

        // Renamed routine still advances accurately when matched by routineId
        val pushRenamed = RoutineDef("r1", "Upper Push", "PPL", emptyList())
        val withId = s1.copy(title = "Old Push Name", routineId = "r1")
        assertEquals("Pull", GymMath.resolveNextRotationRoutine(listOf(pushRenamed, pull), listOf(withId))?.name)
    }
}
