package com.qorehealth.core.domain

import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutSetLog
import com.qorehealth.core.domain.usecase.BarcodeEncoder
import com.qorehealth.core.domain.usecase.GymAwardsEngine
import com.qorehealth.core.domain.usecase.GymBackupAndImport
import com.qorehealth.core.domain.usecase.GymCalculators
import com.qorehealth.core.domain.usecase.GymCatalog
import com.qorehealth.core.domain.usecase.GymProgramsCatalog
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GymExpansionTest {

    @Test
    fun allTwelveCalculatorsProduceSensibleOutputs() {
        val orm = GymCalculators.oneRepMax(100.0, 5)
        assertTrue(orm.averageKg in 110.0..120.0)
        assertEquals(10, orm.percentages.size)

        val limited = GymCalculators.loadPlatesWithInventory(
            targetTotal = 140.0,
            barWeight = 20.0,
            unit = WeightUnit.KG,
            ownedPlateCounts = mapOf(20.0 to 2, 10.0 to 2)
        )
        assertEquals(listOf(20.0, 10.0), limited.perSide)
        assertEquals(80.0, limited.achievedTotal, 0.01)
        assertEquals(60.0, limited.remainder, 0.01)

        val ramp = GymCalculators.warmupRamp(100.0, 20.0)
        assertTrue(ramp.size >= 3)
        assertEquals(20.0, ramp.first().weightKg, 0.01)

        assertTrue(GymCalculators.rpePercentOf1Rm(5, 9f) in 75.0..92.0)
        assertEquals(1.5f, GymCalculators.rpeToRir(8.5f), 0.01f)
        assertEquals(8.5f, GymCalculators.rirToRpe(1.5f), 0.01f)

        val (bmi, band) = GymCalculators.bmi(75.0, 175.0)
        assertTrue(bmi in 24.0..25.0)
        assertEquals("Standard range", band)

        val bf = GymCalculators.bodyFatNavy(isMale = true, heightCm = 175.0, waistCm = 82.0, neckCm = 38.0)
        assertNotNull(bf)
        assertTrue(bf!! in 10.0..25.0)

        val tdee = GymCalculators.tdee(isMale = true, weightKg = 75.0, heightCm = 175.0, ageYears = 26)
        assertTrue(tdee.maintenanceKcal in 2200..3000)

        assertTrue(GymCalculators.dotsScore(true, 80.0, 500.0) in 300.0..400.0)
        assertTrue(GymCalculators.wilksScore(true, 80.0, 500.0) in 300.0..400.0)

        val (ffmi, normFfmi) = GymCalculators.ffmi(80.0, 180.0, 15.0)
        assertTrue(ffmi in 20.0..22.0)
        assertEquals(ffmi, normFfmi, 0.05)

        val protein = GymCalculators.proteinRangeGrams(75.0, "Build")
        assertTrue(protein.first >= 110 && protein.last <= 175)
        assertTrue(GymCalculators.waterTargetMl(75.0, 60) >= 3000)

        assertEquals(80.0, GymCalculators.deloadWeightKg(100.0, 20, WeightUnit.KG), 0.01)
    }

    @Test
    fun programTemplatesUseOnlyValidStarterExerciseIds() {
        val validIds = GymCatalog.starterExercises.map { it.id }.toSet()
        assertEquals(14, GymProgramsCatalog.templates.size)
        for (tpl in GymProgramsCatalog.templates) {
            assertTrue("Empty template ${tpl.id}", tpl.days.isNotEmpty())
            for (d in tpl.days) {
                for (ex in d.exercises) {
                    assertTrue("Unknown exercise ${ex.exerciseId} in ${tpl.id}", ex.exerciseId in validIds)
                }
            }
        }
        assertEquals(3, GymProgramsCatalog.starterCircuits.size)
        assertEquals(4, GymProgramsCatalog.recoveryProtocols.size)
    }

    @Test
    fun awardsStreakRepRangePrsAndRecapWorkAccurately() {
        val tz = TimeZone.UTC
        val mon = GymSessionRecord(
            workoutId = "s1",
            title = "Push",
            startedAtEpochMs = 1_766_361_600_000L, // 2025-12-22 Mon
            durationMinutes = 45,
            entries = listOf(
                ExerciseLogEntry(
                    "ex-bench-barbell",
                    "Barbell Bench Press",
                    MuscleGroup.CHEST,
                    listOf(
                        WorkoutSetLog(1, SetType.WORKING, reps = 5, weightKg = 100.0, completed = true, isPr = true),
                        WorkoutSetLog(2, SetType.WORKING, reps = 10, weightKg = 80.0, completed = true)
                    )
                )
            ),
            totalVolumeKg = 1300.0,
            totalSets = 2,
            prCount = 1
        )
        val wed = mon.copy(
            workoutId = "s2",
            startedAtEpochMs = 1_766_534_400_000L, // 2025-12-24 Wed
            totalVolumeKg = 1500.0
        )
        // Tuesday is a planned rest day -> streak stays 2 across Mon + Wed
        val streak = GymAwardsEngine.computeRestDayAwareStreak(
            sessions = listOf(mon, wed),
            today = LocalDate(2025, 12, 24),
            plannedRestDays = setOf(DayOfWeek.TUESDAY),
            timeZone = tz
        )
        assertEquals(2, streak)

        val prs = GymAwardsEngine.computeRepRangePrs("ex-bench-barbell", listOf(mon))
        assertEquals(100.0, prs.first { it.repTarget == 5 }.weightKg, 0.01)
        assertEquals(80.0, prs.first { it.repTarget == 10 }.weightKg, 0.01)

        val recap = GymAwardsEngine.computeMonthlyRecap(listOf(mon, wed), LocalDate(2025, 12, 24), tz)
        assertEquals(2, recap.sessions)
        assertEquals(MuscleGroup.CHEST, recap.topMuscle)

        val awards = GymAwardsEngine.computeAwards(listOf(mon, wed), streak, 1, 1, 1)
        assertTrue(awards.first { it.id == "first-session" }.unlocked)
        assertTrue(awards.first { it.id == "pr-1" }.unlocked)
        assertTrue(awards.first { it.id == "body-1" }.unlocked)
    }

    @Test
    fun csvImportersGpxMealParserAndBarcodeEncodersWork() {
        val hevyCsv = """
            title,start_time,exercise_title,set_type,weight_kg,reps
            Push Day,2026-12-20 08:00:00,Barbell Bench Press,normal,80,8
            Push Day,2026-12-20 08:00:00,Barbell Bench Press,warmup,40,10
        """.trimIndent()
        val imp = GymBackupAndImport.parseWorkoutCsv(hevyCsv)
        assertEquals("Hevy", imp.sourceFormat)
        assertEquals(1, imp.sessionCount)
        assertEquals(2, imp.totalSets)
        assertEquals(1, imp.sessions.first().totalSets)

        val pts = listOf(
            RoutePoint(12.9716, 77.5946, 1_766_534_400_000L, 4f),
            RoutePoint(12.9726, 77.5956, 1_766_534_460_000L, 4f)
        )
        val gpx = GymBackupAndImport.exportGpx("Morning Run", pts)
        val parsedPts = GymBackupAndImport.parseGpx(gpx)
        assertEquals(2, parsedPts.size)
        assertEquals(12.9716, parsedPts.first().latitude, 0.0001)

        val parsedMeals = GymBackupAndImport.parseMealTextOffline("Chicken bowl: 540 kcal, 45g protein, 50g carbs, 16g fat")
        assertEquals(1, parsedMeals.size)
        assertEquals(540, parsedMeals.first().caloriesKcal)
        assertEquals(45.0, parsedMeals.first().proteinGrams, 0.01)

        assertTrue(BarcodeEncoder.encodeCode128B("QORE-123").isNotEmpty())
        assertTrue(BarcodeEncoder.encodeCode39("QORE-123").isNotEmpty())
        val qr = BarcodeEncoder.encodeQrMatrix("QORE-MEMBER-42")
        assertNotNull(qr)
        assertTrue(qr!!.size >= 21)
    }
}
