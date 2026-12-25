package com.qorehealth.core.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WorkoutSetLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SqlDelightGymRepositoryTest {

    private fun newRepo(): Pair<SqlDelightGymRepository, SqlDelightHealthRepository> {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        QoreDatabase.Schema.create(driver)
        val db = QoreDatabase(driver)
        return SqlDelightGymRepository(db) to SqlDelightHealthRepository(db)
    }

    @Test
    fun starterRoutinesSeedOnceAndDeletingStaysDeleted() = runTest {
        val (gym, _) = newRepo()
        gym.ensureStarterRoutinesSeeded()
        val initial = gym.observeRoutines().first()
        assertEquals(4, initial.size)

        gym.deleteRoutine("routine-push")
        gym.ensureStarterRoutinesSeeded()
        val after = gym.observeRoutines().first()
        assertEquals(3, after.size)
    }

    @Test
    fun customExercisesPlanAndSessionsPersistAcrossBothRepos() = runTest {
        val (gym, health) = newRepo()
        gym.ensureStarterRoutinesSeeded()
        gym.upsertCustomExercise(
            ExerciseDef("custom-1", "Zercher Squat", MuscleGroup.QUADS, emptyList(), EquipmentType.BARBELL, isCustom = true)
        )
        gym.setExerciseFavourite("custom-1", true)
        gym.setWeeklyPlanDay(DayOfWeek.MONDAY, "routine-push")

        val session = GymSessionRecord(
            workoutId = "gym-1",
            title = "Push Day",
            startedAtEpochMs = 1_766_534_400_000L,
            durationMinutes = 50,
            entries = listOf(
                ExerciseLogEntry(
                    "ex-bench-barbell",
                    "Barbell Bench Press",
                    MuscleGroup.CHEST,
                    listOf(WorkoutSetLog(1, SetType.WORKING, 8, 80.0, completed = true))
                )
            ),
            totalVolumeKg = 640.0,
            totalSets = 1,
            prCount = 0,
            routineId = "routine-push"
        )
        gym.saveGymSession(session)

        assertTrue(gym.observeAllExercises().first().any { it.id == "custom-1" })
        assertTrue("custom-1" in gym.observeFavouriteExerciseIds().first())
        assertEquals("routine-push", gym.observeWeeklyPlan().first().first().routineId)
        assertEquals("routine-push", gym.observeGymSessions().first().first().routineId)
        assertEquals(1, health.observeWorkouts(includeDemo = false).first().size)

        gym.deleteGymSession("gym-1")
        assertEquals(0, gym.observeGymSessions().first().size)
        assertEquals(0, health.observeWorkouts(includeDemo = false).first().size)
    }
}
