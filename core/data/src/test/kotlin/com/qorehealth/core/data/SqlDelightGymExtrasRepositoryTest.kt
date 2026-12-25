package com.qorehealth.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.model.CustomPlace
import com.qorehealth.core.domain.model.GymPassEntry
import com.qorehealth.core.domain.model.JournalEntry
import com.qorehealth.core.domain.model.MealSlot
import com.qorehealth.core.domain.model.NutritionFoodLog
import com.qorehealth.core.domain.model.PassFormat
import com.qorehealth.core.domain.model.RecoveryKind
import com.qorehealth.core.domain.model.RecoverySessionRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SqlDelightGymExtrasRepositoryTest {

    private fun newRepo(): SqlDelightGymExtrasRepository {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        QoreDatabase.Schema.create(driver)
        return SqlDelightGymExtrasRepository(QoreDatabase(driver))
    }

    @Test
    fun placesCircuitsRecoveryBodyJournalPassAndNutritionPersist() = runTest {
        val repo = newRepo()
        repo.ensureStarterCircuitsSeeded()
        assertEquals(3, repo.observeCircuits().first().size)

        repo.upsertPlace(CustomPlace("p1", "Home Garage", barWeightKg = 15.0, dumbbellsKg = listOf(5.0, 10.0)))
        assertEquals(15.0, repo.observePlaces().first().first().barWeightKg, 0.01)

        repo.saveRecoverySession(RecoverySessionRecord("r1", RecoveryKind.SAUNA, "Sauna 15m", 1000L, 900))
        assertEquals(1, repo.observeRecoverySessions().first().size)

        repo.upsertBodyMeasure(BodyMeasureEntry("b1", 1000L, BodyMeasureKey.ARM, 38.0, leftValue = 37.8, rightValue = 38.2))
        assertEquals(37.8, repo.observeBodyMeasures().first().first().leftValue!!, 0.01)

        repo.upsertJournalEntry(JournalEntry("j1", 1000L, "Great Push", "Felt strong", tags = listOf("push", "pr")))
        assertEquals(listOf("push", "pr"), repo.observeJournalEntries().first().first().tags)

        repo.upsertGymPass(GymPassEntry("gp1", "Iron Club", "MEM-999", PassFormat.QR, memberNumber = "999"))
        assertEquals("MEM-999", repo.observeGymPasses().first().first().code)

        repo.upsertFoodLog(NutritionFoodLog("f1", "2026-12-25", MealSlot.LUNCH, "Chicken Bowl", 540, 45.0, 50.0, 16.0))
        repo.addWaterMl("2026-12-25", 500)
        assertEquals(540, repo.observeFoodLogs("2026-12-25").first().first().caloriesKcal)
        assertEquals(500, repo.observeWaterMl("2026-12-25").first())

        repo.deleteAllExtras()
        assertEquals(0, repo.observePlaces().first().size)
        assertEquals(0, repo.observeGymPasses().first().size)
    }
}
