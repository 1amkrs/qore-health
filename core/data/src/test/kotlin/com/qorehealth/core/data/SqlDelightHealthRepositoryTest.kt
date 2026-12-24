package com.qorehealth.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.qorehealth.core.data.db.QoreDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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
}
