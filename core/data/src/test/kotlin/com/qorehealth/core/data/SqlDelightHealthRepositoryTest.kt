package com.qorehealth.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutSplit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
}
