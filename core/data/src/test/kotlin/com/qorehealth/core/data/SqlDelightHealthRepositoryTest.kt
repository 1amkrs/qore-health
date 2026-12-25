package com.qorehealth.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.model.WorkoutSplit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SqlDelightHealthRepositoryTest {

    private fun newInMemoryRepo(): SqlDelightHealthRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        QoreDatabase.Schema.create(driver)
        return SqlDelightHealthRepository(QoreDatabase(driver))
    }

    @Test
    fun demoFixturesStayHiddenWhenIncludeDemoIsFalse() = runTest {
        val repo = newInMemoryRepo()
        repo.seedDemoFixturesIfEmpty()

        val realOnly = repo.observeActivities(includeDemo = false).first()
        val withDemo = repo.observeActivities(includeDemo = true).first()

        assertEquals(0, realOnly.size)
        assertTrue(withDemo.isNotEmpty())
    }

    @Test
    fun exportAndDeleteAllDataWorkCleanly() = runTest {
        val repo = newInMemoryRepo()
        repo.seedDemoFixturesIfEmpty()

        val json = repo.exportAsJson(includeDemo = true)
        val csv = repo.exportAsCsv(includeDemo = true)
        assertTrue(json.contains("DEMO_FIXTURE"))
        assertTrue(csv.startsWith("record_type,date,timestamp_epoch_ms"))

        repo.deleteAllHealthData()
        assertEquals(0, repo.getRecordCount())
    }

    @Test
    fun workoutDetailPersistsAndClearsOnDeleteAll() = runTest {
        val repo = newInMemoryRepo()
        val detail = WorkoutDetail(
            workoutId = "live-1",
            steps = 4_200,
            avgPaceSecPerKm = 330,
            splits = listOf(WorkoutSplit(1, 330_000L, 1_000.0, 330, isAutoKm = true)),
            routePoints = listOf(
                RoutePoint(12.9716, 77.5946, 1_000L, 8f),
                RoutePoint(12.9750, 77.5946, 60_000L, 7f)
            )
        )
        repo.upsertWorkoutDetail(detail)
        val loaded = repo.getWorkoutDetail("live-1")
        assertEquals(4_200, loaded?.steps)
        assertEquals(1, loaded?.splits?.size)
        assertEquals(2, loaded?.routePoints?.size)

        repo.deleteAllHealthData()
        assertNull(repo.getWorkoutDetail("live-1"))
    }

    @Test
    fun restoreHealthBundleJsonRoundTripsAllHealthTables() = runTest {
        val repo = newInMemoryRepo()
        val date = LocalDate(2026, 12, 24)
        val baseEpochMs = Instant.parse("2026-12-24T08:00:00Z").toEpochMilliseconds()
        repo.upsertActivity(
            ActivityRecord(
                id = "act-1",
                timestampEpochMs = baseEpochMs,
                timeZoneId = "UTC",
                date = date,
                steps = 9_500,
                distanceMeters = 7_100.0,
                caloriesKcal = 420,
                activeMinutes = 65,
                hourlyBreakdown = listOf(HourlySteps(8, 1_200)),
                source = DataSource.MANUAL
            )
        )
        repo.upsertWorkout(
            WorkoutSession(
                id = "wo-1",
                title = "Morning Run",
                category = "Run",
                startEpochMs = baseEpochMs + 100_000L,
                durationMinutes = 35,
                distanceMeters = 5_000.0,
                caloriesKcal = 310,
                avgHeartRateBpm = 148,
                timeZoneId = "UTC",
                source = DataSource.MANUAL
            )
        )
        repo.upsertHeartRateSamples(
            listOf(HeartRateSample("hr-1", baseEpochMs + 200_000L, "UTC", 68, DataSource.MANUAL))
        )
        repo.upsertVitals(
            VitalsSummary(
                id = "vit-1",
                timestampEpochMs = baseEpochMs + 200_000L,
                timeZoneId = "UTC",
                date = date,
                avgHeartRateBpm = 68,
                restingHeartRateBpm = 56,
                minHeartRateBpm = 52,
                maxHeartRateBpm = 148,
                hrvMs = 45,
                spo2Percent = 98,
                stressScore = 22,
                source = DataSource.MANUAL
            )
        )
        repo.upsertSleep(
            SleepSession(
                id = "slp-1",
                date = date,
                startEpochMs = baseEpochMs + 300_000L,
                endEpochMs = baseEpochMs + 28_800_000L,
                timeZoneId = "UTC",
                totalDurationMinutes = 475,
                deepMinutes = 90,
                lightMinutes = 260,
                remMinutes = 105,
                awakeMinutes = 20,
                sleepScore = 84,
                stages = listOf(SleepStageSegment(SleepStageType.DEEP, baseEpochMs + 300_000L, baseEpochMs + 5_700_000L)),
                source = DataSource.MANUAL
            )
        )

        val json = repo.exportAsJson(includeDemo = false)
        repo.deleteAllHealthData()
        assertEquals(0, repo.getRecordCount())

        val restoredCount = repo.restoreHealthBundleJson(json)
        assertEquals(5, restoredCount)
        assertEquals(9_500, repo.observeActivities(false).first().single().steps)
        assertEquals("Morning Run", repo.observeWorkouts(false).first().single().title)
        assertEquals(68, repo.observeHeartRateSamples(date, false).first().single().bpm)
        assertEquals(56, repo.observeVitalsSummaries(false).first().single().restingHeartRateBpm)
        assertEquals(475, repo.observeSleepSessions(false).first().single().totalDurationMinutes)
    }
}
