package com.qorehealth.core.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.qorehealth.core.data.db.Custom_exercise
import com.qorehealth.core.data.db.Gym_session_detail
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.data.db.Routine_def
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.RoutineExerciseTarget
import com.qorehealth.core.domain.model.WeeklyPlanDay
import com.qorehealth.core.domain.repository.GymRepository
import com.qorehealth.core.domain.usecase.GymCatalog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.TimeZone
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SqlDelightGymRepository(
    private val database: QoreDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val json: Json = Json { ignoreUnknownKeys = true }
) : GymRepository {

    private val q = database.qoreDatabaseQueries
    private val bundledExercisesFlow = MutableStateFlow<List<ExerciseDef>>(GymCatalog.starterExercises)

    fun setBundledLibrary(loaded: List<ExerciseDef>) {
        if (loaded.isEmpty()) return
        // Preserve starter IDs (used by starter routines) while enriching cues/instructions from the 897-exercise library
        val byLowerName = loaded.associateBy { it.name.trim().lowercase() }
        val starterNames = GymCatalog.starterExercises.map { it.name.trim().lowercase() }.toSet()
        val enrichedStarters = GymCatalog.starterExercises.map { starter ->
            val match = byLowerName[starter.name.trim().lowercase()]
            if (match != null) {
                starter.copy(
                    level = match.level.ifBlank { starter.level },
                    category = match.category.ifBlank { starter.category },
                    instructions = match.instructions.ifEmpty { starter.instructions },
                    cue = starter.cue.ifBlank { match.cue }
                )
            } else starter
        }
        val extras = loaded.filter { it.name.trim().lowercase() !in starterNames }
        bundledExercisesFlow.value = (enrichedStarters + extras).sortedBy { it.name.lowercase() }
    }

    suspend fun ensureStarterRoutinesSeeded() = withContext(ioDispatcher) {
        val seeded = q.selectGymMeta(META_STARTERS_SEEDED).executeAsOneOrNull()
        if (seeded == "1") return@withContext
        q.transaction {
            GymCatalog.starterRoutines.forEach { r ->
                q.upsertRoutine(
                    id = r.id,
                    name = r.name,
                    folder = r.folder,
                    exercises_json = json.encodeToString(r.exercises),
                    is_starter = if (r.isStarter) 1L else 0L
                )
            }
            q.upsertGymMeta(META_STARTERS_SEEDED, "1")
        }
    }

    override fun observeAllExercises(): Flow<List<ExerciseDef>> =
        combine(
            bundledExercisesFlow,
            q.selectCustomExercises().asFlow().mapToList(ioDispatcher)
        ) { bundled, customRows ->
            (bundled + customRows.map { it.toDomain() }).sortedBy { it.name.lowercase() }
        }

    override fun observeFavouriteExerciseIds(): Flow<Set<String>> =
        q.selectFavouriteExercises()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { it.toSet() }

    override fun observeRoutines(): Flow<List<RoutineDef>> =
        q.selectRoutines()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeWeeklyPlan(): Flow<List<WeeklyPlanDay>> =
        q.selectWeeklyPlan()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows ->
                rows.mapNotNull { row ->
                    runCatching { DayOfWeek.valueOf(row.day_of_week) }.getOrNull()?.let { day ->
                        WeeklyPlanDay(dayOfWeek = day, routineId = row.routine_id)
                    }
                }
            }

    override fun observeGymSessions(): Flow<List<GymSessionRecord>> =
        q.selectGymSessions()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun upsertCustomExercise(exercise: ExerciseDef) = withContext(ioDispatcher) {
        q.upsertCustomExercise(
            id = exercise.id,
            name = exercise.name.trim(),
            primary_muscle = exercise.primaryMuscle.name,
            secondary_muscles_json = json.encodeToString(exercise.secondaryMuscles),
            equipment = exercise.equipment.name,
            cue = exercise.cue.trim()
        )
    }

    override suspend fun setExerciseFavourite(exerciseId: String, favourite: Boolean) = withContext(ioDispatcher) {
        if (favourite) {
            q.insertFavouriteExercise(exerciseId)
        } else {
            q.deleteFavouriteExercise(exerciseId)
        }
    }

    override suspend fun upsertRoutine(routine: RoutineDef) = withContext(ioDispatcher) {
        q.upsertRoutine(
            id = routine.id,
            name = routine.name.trim(),
            folder = routine.folder.trim().ifBlank { "General" },
            exercises_json = json.encodeToString(routine.exercises),
            is_starter = if (routine.isStarter) 1L else 0L
        )
    }

    override suspend fun deleteRoutine(routineId: String) = withContext(ioDispatcher) {
        q.transaction {
            q.deleteRoutineById(routineId)
            val plan = q.selectWeeklyPlan().executeAsList()
            plan.filter { it.routine_id == routineId }.forEach {
                q.upsertWeeklyPlanDay(it.day_of_week, null)
            }
        }
    }

    override suspend fun setWeeklyPlanDay(dayOfWeek: DayOfWeek, routineId: String?) = withContext(ioDispatcher) {
        q.upsertWeeklyPlanDay(dayOfWeek.name, routineId)
    }

    override suspend fun saveGymSession(record: GymSessionRecord) = withContext(ioDispatcher) {
        val tzId = TimeZone.currentSystemDefault().id
        q.transaction {
            q.upsertWorkout(
                id = record.workoutId,
                title = record.title,
                category = "Strength",
                start_epoch_ms = record.startedAtEpochMs,
                duration_minutes = record.durationMinutes.coerceAtLeast(1).toLong(),
                distance_meters = null,
                calories_kcal = null,
                avg_heart_rate_bpm = null,
                time_zone_id = tzId,
                source = DataSource.MANUAL.name
            )
            q.upsertGymSession(
                workout_id = record.workoutId,
                title = record.title,
                started_at_epoch_ms = record.startedAtEpochMs,
                duration_minutes = record.durationMinutes.coerceAtLeast(1).toLong(),
                entries_json = json.encodeToString(record.entries),
                total_volume_kg = record.totalVolumeKg,
                total_sets = record.totalSets.toLong(),
                pr_count = record.prCount.toLong(),
                notes = record.notes,
                routine_id = record.routineId
            )
        }
    }

    override suspend fun deleteGymSession(workoutId: String) = withContext(ioDispatcher) {
        q.transaction {
            q.deleteGymSessionById(workoutId)
            q.deleteWorkoutById(workoutId)
        }
    }

    override suspend fun deleteAllGymData() = withContext(ioDispatcher) {
        q.transaction {
            q.deleteAllGymSessions()
            q.deleteAllWeeklyPlan()
            q.deleteAllRoutines()
            q.deleteAllFavouriteExercises()
            q.deleteAllCustomExercises()
            q.deleteAllGymMeta()
        }
    }

    private fun Custom_exercise.toDomain() = ExerciseDef(
        id = id,
        name = name,
        primaryMuscle = runCatching { MuscleGroup.valueOf(primary_muscle) }.getOrDefault(MuscleGroup.CHEST),
        secondaryMuscles = runCatching { json.decodeFromString<List<MuscleGroup>>(secondary_muscles_json) }
            .getOrDefault(emptyList()),
        equipment = runCatching { EquipmentType.valueOf(equipment) }.getOrDefault(EquipmentType.BODYWEIGHT),
        cue = cue,
        isCustom = true
    )

    private fun Routine_def.toDomain() = RoutineDef(
        id = id,
        name = name,
        folder = folder,
        exercises = runCatching { json.decodeFromString<List<RoutineExerciseTarget>>(exercises_json) }
            .getOrDefault(emptyList()),
        isStarter = is_starter != 0L
    )

    private fun Gym_session_detail.toDomain() = GymSessionRecord(
        workoutId = workout_id,
        title = title,
        startedAtEpochMs = started_at_epoch_ms,
        durationMinutes = duration_minutes.toInt(),
        entries = runCatching { json.decodeFromString<List<ExerciseLogEntry>>(entries_json) }
            .getOrDefault(emptyList()),
        totalVolumeKg = total_volume_kg,
        totalSets = total_sets.toInt(),
        prCount = pr_count.toInt(),
        notes = notes,
        routineId = routine_id
    )

    companion object {
        private const val META_STARTERS_SEEDED = "starter_routines_seeded"
    }
}
