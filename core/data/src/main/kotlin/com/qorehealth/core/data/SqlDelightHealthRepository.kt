package com.qorehealth.core.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.qorehealth.core.data.db.Activity_record
import com.qorehealth.core.data.db.Gym_session_detail
import com.qorehealth.core.data.db.Heart_rate_sample
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.data.db.Sleep_session
import com.qorehealth.core.data.db.Sync_checkpoint
import com.qorehealth.core.data.db.Vitals_summary
import com.qorehealth.core.data.db.Workout_detail
import com.qorehealth.core.data.db.Workout_session
import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.HealthExportBundle
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SyncCheckpoint
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.model.WorkoutSplit
import com.qorehealth.core.domain.repository.HealthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SqlDelightHealthRepository(
    private val database: QoreDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val json: Json = Json { prettyPrint = true; ignoreUnknownKeys = true }
) : HealthRepository {

    private val q = database.qoreDatabaseQueries

    override fun observeActivities(includeDemo: Boolean): Flow<List<ActivityRecord>> =
        q.selectActivities(includeDemo.toFlag())
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeActivityForDate(date: LocalDate, includeDemo: Boolean): Flow<ActivityRecord?> =
        q.selectActivityForDate(date.toString(), includeDemo.toFlag())
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { it?.toDomain() }

    override fun observeWorkouts(includeDemo: Boolean): Flow<List<WorkoutSession>> =
        q.selectWorkouts(includeDemo.toFlag())
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeWorkoutDetails(): Flow<Map<String, WorkoutDetail>> =
        q.selectAllWorkoutDetails()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.associate { it.workout_id to it.toDomain() } }

    override fun observeHeartRateSamples(date: LocalDate, includeDemo: Boolean): Flow<List<HeartRateSample>> =
        q.selectHeartRateSamplesForDate(date.toString(), includeDemo.toFlag())
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeVitalsSummaries(includeDemo: Boolean): Flow<List<VitalsSummary>> =
        q.selectVitalsSummaries(includeDemo.toFlag())
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeVitalsForDate(date: LocalDate, includeDemo: Boolean): Flow<VitalsSummary?> =
        q.selectVitalsForDate(date.toString(), includeDemo.toFlag())
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { it?.toDomain() }

    override fun observeSleepSessions(includeDemo: Boolean): Flow<List<SleepSession>> =
        q.selectSleepSessions(includeDemo.toFlag())
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeSleepForDate(date: LocalDate, includeDemo: Boolean): Flow<SleepSession?> =
        q.selectSleepForDate(date.toString(), includeDemo.toFlag())
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { it?.toDomain() }

    override fun observeLatestSyncCheckpoint(): Flow<SyncCheckpoint?> =
        q.selectLatestSyncCheckpoint()
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { it?.toDomain() }

    override suspend fun upsertActivity(record: ActivityRecord) = withContext(ioDispatcher) {
        q.upsertActivity(
            id = record.id,
            date_iso = record.date.toString(),
            timestamp_epoch_ms = record.timestampEpochMs,
            time_zone_id = record.timeZoneId,
            steps = record.steps.toLong(),
            distance_meters = record.distanceMeters,
            calories_kcal = record.caloriesKcal.toLong(),
            active_minutes = record.activeMinutes.toLong(),
            hourly_steps_json = json.encodeToString(record.hourlyBreakdown),
            source = record.source.name
        )
    }

    override suspend fun upsertWorkout(workout: WorkoutSession) = withContext(ioDispatcher) {
        q.upsertWorkout(
            id = workout.id,
            title = workout.title,
            category = workout.category,
            start_epoch_ms = workout.startEpochMs,
            duration_minutes = workout.durationMinutes.toLong(),
            distance_meters = workout.distanceMeters,
            calories_kcal = workout.caloriesKcal?.toLong(),
            avg_heart_rate_bpm = workout.avgHeartRateBpm?.toLong(),
            time_zone_id = workout.timeZoneId,
            source = workout.source.name
        )
    }

    override suspend fun upsertWorkoutDetail(detail: WorkoutDetail) = withContext(ioDispatcher) {
        q.upsertWorkoutDetail(
            workout_id = detail.workoutId,
            steps = detail.steps?.toLong(),
            avg_pace_sec_per_km = detail.avgPaceSecPerKm?.toLong(),
            splits_json = json.encodeToString(detail.splits),
            route_json = json.encodeToString(detail.routePoints)
        )
    }

    override suspend fun getWorkoutDetail(workoutId: String): WorkoutDetail? = withContext(ioDispatcher) {
        q.selectWorkoutDetailById(workoutId).executeAsOneOrNull()?.toDomain()
    }

    override suspend fun upsertHeartRateSamples(samples: List<HeartRateSample>) = withContext(ioDispatcher) {
        q.transaction {
            samples.forEach { sample ->
                val dateIso = Instant.fromEpochMilliseconds(sample.timestampEpochMs)
                    .toLocalDateTime(TimeZone.of(sample.timeZoneId))
                    .date
                    .toString()
                q.upsertHeartRateSample(
                    id = sample.id,
                    date_iso = dateIso,
                    timestamp_epoch_ms = sample.timestampEpochMs,
                    time_zone_id = sample.timeZoneId,
                    bpm = sample.bpm.toLong(),
                    source = sample.source.name
                )
            }
        }
    }

    override suspend fun upsertVitals(summary: VitalsSummary) = withContext(ioDispatcher) {
        q.upsertVitalsSummary(
            id = summary.id,
            date_iso = summary.date.toString(),
            timestamp_epoch_ms = summary.timestampEpochMs,
            time_zone_id = summary.timeZoneId,
            avg_hr_bpm = summary.avgHeartRateBpm?.toLong(),
            resting_hr_bpm = summary.restingHeartRateBpm?.toLong(),
            min_hr_bpm = summary.minHeartRateBpm?.toLong(),
            max_hr_bpm = summary.maxHeartRateBpm?.toLong(),
            hrv_ms = summary.hrvMs?.toLong(),
            spo2_percent = summary.spo2Percent?.toLong(),
            stress_score = summary.stressScore?.toLong(),
            source = summary.source.name
        )
    }

    override suspend fun upsertSleep(session: SleepSession) = withContext(ioDispatcher) {
        q.upsertSleepSession(
            id = session.id,
            date_iso = session.date.toString(),
            start_epoch_ms = session.startEpochMs,
            end_epoch_ms = session.endEpochMs,
            time_zone_id = session.timeZoneId,
            total_duration_minutes = session.totalDurationMinutes.toLong(),
            deep_minutes = session.deepMinutes?.toLong(),
            light_minutes = session.lightMinutes?.toLong(),
            rem_minutes = session.remMinutes?.toLong(),
            awake_minutes = session.awakeMinutes?.toLong(),
            sleep_score = session.sleepScore?.toLong(),
            stages_json = json.encodeToString(session.stages),
            source = session.source.name
        )
    }

    override suspend fun saveSyncCheckpoint(checkpoint: SyncCheckpoint) = withContext(ioDispatcher) {
        q.upsertSyncCheckpoint(
            device_address = checkpoint.deviceAddress,
            last_sync_epoch_ms = checkpoint.lastSyncEpochMs,
            last_sync_time_zone_id = checkpoint.lastSyncTimeZoneId,
            records_synced = checkpoint.recordsSynced.toLong(),
            status_message = checkpoint.statusMessage
        )
    }

    override suspend fun seedDemoFixturesIfEmpty() = withContext(ioDispatcher) {
        val existingDemo = q.countDemoRecords().executeAsOne()
        if (existingDemo > 0L) return@withContext
        val fixtures = DemoFixtureProvider.generate()
        q.transaction {
            fixtures.activities.forEach { rec ->
                q.upsertActivity(
                    id = rec.id,
                    date_iso = rec.date.toString(),
                    timestamp_epoch_ms = rec.timestampEpochMs,
                    time_zone_id = rec.timeZoneId,
                    steps = rec.steps.toLong(),
                    distance_meters = rec.distanceMeters,
                    calories_kcal = rec.caloriesKcal.toLong(),
                    active_minutes = rec.activeMinutes.toLong(),
                    hourly_steps_json = json.encodeToString(rec.hourlyBreakdown),
                    source = rec.source.name
                )
            }
            fixtures.workouts.forEach { w ->
                q.upsertWorkout(
                    id = w.id,
                    title = w.title,
                    category = w.category,
                    start_epoch_ms = w.startEpochMs,
                    duration_minutes = w.durationMinutes.toLong(),
                    distance_meters = w.distanceMeters,
                    calories_kcal = w.caloriesKcal?.toLong(),
                    avg_heart_rate_bpm = w.avgHeartRateBpm?.toLong(),
                    time_zone_id = w.timeZoneId,
                    source = w.source.name
                )
            }
            fixtures.vitals.forEach { v ->
                q.upsertVitalsSummary(
                    id = v.id,
                    date_iso = v.date.toString(),
                    timestamp_epoch_ms = v.timestampEpochMs,
                    time_zone_id = v.timeZoneId,
                    avg_hr_bpm = v.avgHeartRateBpm?.toLong(),
                    resting_hr_bpm = v.restingHeartRateBpm?.toLong(),
                    min_hr_bpm = v.minHeartRateBpm?.toLong(),
                    max_hr_bpm = v.maxHeartRateBpm?.toLong(),
                    hrv_ms = v.hrvMs?.toLong(),
                    spo2_percent = v.spo2Percent?.toLong(),
                    stress_score = v.stressScore?.toLong(),
                    source = v.source.name
                )
            }
            fixtures.heartRates.forEach { hr ->
                val dateIso = Instant.fromEpochMilliseconds(hr.timestampEpochMs)
                    .toLocalDateTime(TimeZone.of(hr.timeZoneId))
                    .date
                    .toString()
                q.upsertHeartRateSample(
                    id = hr.id,
                    date_iso = dateIso,
                    timestamp_epoch_ms = hr.timestampEpochMs,
                    time_zone_id = hr.timeZoneId,
                    bpm = hr.bpm.toLong(),
                    source = hr.source.name
                )
            }
            fixtures.sleepSessions.forEach { s ->
                q.upsertSleepSession(
                    id = s.id,
                    date_iso = s.date.toString(),
                    start_epoch_ms = s.startEpochMs,
                    end_epoch_ms = s.endEpochMs,
                    time_zone_id = s.timeZoneId,
                    total_duration_minutes = s.totalDurationMinutes.toLong(),
                    deep_minutes = s.deepMinutes?.toLong(),
                    light_minutes = s.lightMinutes?.toLong(),
                    rem_minutes = s.remMinutes?.toLong(),
                    awake_minutes = s.awakeMinutes?.toLong(),
                    sleep_score = s.sleepScore?.toLong(),
                    stages_json = json.encodeToString(s.stages),
                    source = s.source.name
                )
            }
        }
    }

    override suspend fun deleteDemoFixtures() = withContext(ioDispatcher) {
        q.transaction {
            q.deleteDemoActivities()
            q.deleteDemoWorkouts()
            q.deleteDemoHeartRates()
            q.deleteDemoVitals()
            q.deleteDemoSleep()
        }
    }

    override suspend fun deleteHealthConnectData() = withContext(ioDispatcher) {
        q.transaction {
            q.deleteHealthConnectActivities()
            q.deleteHealthConnectWorkouts()
            q.deleteHealthConnectHeartRates()
            q.deleteHealthConnectVitals()
            q.deleteHealthConnectSleep()
        }
    }

    override suspend fun replaceHealthConnectSnapshot(
        activities: List<ActivityRecord>,
        workouts: List<WorkoutSession>,
        heartRateSamples: List<HeartRateSample>,
        vitalsSummaries: List<VitalsSummary>,
        sleepSessions: List<SleepSession>,
        checkpoint: SyncCheckpoint
    ) = withContext(ioDispatcher) {
        q.transaction {
            q.deleteHealthConnectActivities()
            q.deleteHealthConnectWorkouts()
            q.deleteHealthConnectHeartRates()
            q.deleteHealthConnectVitals()
            q.deleteHealthConnectSleep()

            activities.forEach { rec ->
                q.upsertActivity(
                    id = rec.id,
                    date_iso = rec.date.toString(),
                    timestamp_epoch_ms = rec.timestampEpochMs,
                    time_zone_id = rec.timeZoneId,
                    steps = rec.steps.toLong(),
                    distance_meters = rec.distanceMeters,
                    calories_kcal = rec.caloriesKcal.toLong(),
                    active_minutes = rec.activeMinutes.toLong(),
                    hourly_steps_json = json.encodeToString(rec.hourlyBreakdown),
                    source = rec.source.name
                )
            }
            workouts.forEach { w ->
                q.upsertWorkout(
                    id = w.id,
                    title = w.title,
                    category = w.category,
                    start_epoch_ms = w.startEpochMs,
                    duration_minutes = w.durationMinutes.toLong(),
                    distance_meters = w.distanceMeters,
                    calories_kcal = w.caloriesKcal?.toLong(),
                    avg_heart_rate_bpm = w.avgHeartRateBpm?.toLong(),
                    time_zone_id = w.timeZoneId,
                    source = w.source.name
                )
            }
            heartRateSamples.forEach { sample ->
                val dateIso = Instant.fromEpochMilliseconds(sample.timestampEpochMs)
                    .toLocalDateTime(TimeZone.of(sample.timeZoneId))
                    .date
                    .toString()
                q.upsertHeartRateSample(
                    id = sample.id,
                    date_iso = dateIso,
                    timestamp_epoch_ms = sample.timestampEpochMs,
                    time_zone_id = sample.timeZoneId,
                    bpm = sample.bpm.toLong(),
                    source = sample.source.name
                )
            }
            vitalsSummaries.forEach { summary ->
                q.upsertVitalsSummary(
                    id = summary.id,
                    date_iso = summary.date.toString(),
                    timestamp_epoch_ms = summary.timestampEpochMs,
                    time_zone_id = summary.timeZoneId,
                    avg_hr_bpm = summary.avgHeartRateBpm?.toLong(),
                    resting_hr_bpm = summary.restingHeartRateBpm?.toLong(),
                    min_hr_bpm = summary.minHeartRateBpm?.toLong(),
                    max_hr_bpm = summary.maxHeartRateBpm?.toLong(),
                    hrv_ms = summary.hrvMs?.toLong(),
                    spo2_percent = summary.spo2Percent?.toLong(),
                    stress_score = summary.stressScore?.toLong(),
                    source = summary.source.name
                )
            }
            sleepSessions.forEach { session ->
                q.upsertSleepSession(
                    id = session.id,
                    date_iso = session.date.toString(),
                    start_epoch_ms = session.startEpochMs,
                    end_epoch_ms = session.endEpochMs,
                    time_zone_id = session.timeZoneId,
                    total_duration_minutes = session.totalDurationMinutes.toLong(),
                    deep_minutes = session.deepMinutes?.toLong(),
                    light_minutes = session.lightMinutes?.toLong(),
                    rem_minutes = session.remMinutes?.toLong(),
                    awake_minutes = session.awakeMinutes?.toLong(),
                    sleep_score = session.sleepScore?.toLong(),
                    stages_json = json.encodeToString(session.stages),
                    source = session.source.name
                )
            }
            q.upsertSyncCheckpoint(
                device_address = checkpoint.deviceAddress,
                last_sync_epoch_ms = checkpoint.lastSyncEpochMs,
                last_sync_time_zone_id = checkpoint.lastSyncTimeZoneId,
                records_synced = checkpoint.recordsSynced.toLong(),
                status_message = checkpoint.statusMessage
            )
        }
    }

    override suspend fun deleteAllHealthData() = withContext(ioDispatcher) {
        q.transaction {
            q.deleteAllActivities()
            q.deleteAllWorkouts()
            q.deleteAllHeartRates()
            q.deleteAllVitals()
            q.deleteAllSleep()
            q.deleteAllCheckpoints()
            q.deleteAllWorkoutDetails()
        }
    }

    override suspend fun buildExportBundle(includeDemo: Boolean): HealthExportBundle =
        withContext(ioDispatcher) {
            val flag = includeDemo.toFlag()
            HealthExportBundle(
                exportedAtEpochMs = Clock.System.now().toEpochMilliseconds(),
                includesDemoFixtures = includeDemo,
                activities = q.selectActivities(flag).executeAsList().map { it.toDomain() },
                workouts = q.selectWorkouts(flag).executeAsList().map { it.toDomain() },
                heartRateSamples = q.selectAllHeartRateSamples(flag).executeAsList().map { it.toDomain() },
                vitalsSummaries = q.selectVitalsSummaries(flag).executeAsList().map { it.toDomain() },
                sleepSessions = q.selectSleepSessions(flag).executeAsList().map { it.toDomain() },
                syncCheckpoints = q.selectAllSyncCheckpoints().executeAsList().map { it.toDomain() },
                gymSessions = q.selectGymSessions().executeAsList().map { it.toDomain() }
            )
        }

    override suspend fun exportAsJson(includeDemo: Boolean): String {
        return json.encodeToString(buildExportBundle(includeDemo))
    }

    override suspend fun exportAsCsv(includeDemo: Boolean): String {
        val bundle = buildExportBundle(includeDemo)
        val sb = StringBuilder()
        sb.appendLine("record_type,date,timestamp_epoch_ms,time_zone,source,primary_value,secondary_value,notes")
        bundle.activities.forEach { a ->
            sb.appendLine(
                "activity,${a.date},${a.timestampEpochMs},${a.timeZoneId},${a.source}," +
                    "${a.steps} steps,${a.distanceMeters.toLong()} m,${a.caloriesKcal} kcal / ${a.activeMinutes} min"
            )
        }
        bundle.vitalsSummaries.forEach { v ->
            sb.appendLine(
                "vitals,${v.date},${v.timestampEpochMs},${v.timeZoneId},${v.source}," +
                    "avg=${v.avgHeartRateBpm ?: ""},rest=${v.restingHeartRateBpm ?: ""},hrv=${v.hrvMs ?: ""} spo2=${v.spo2Percent ?: ""} stress=${v.stressScore ?: ""}"
            )
        }
        bundle.sleepSessions.forEach { s ->
            sb.appendLine(
                "sleep,${s.date},${s.startEpochMs},${s.timeZoneId},${s.source}," +
                    "${s.totalDurationMinutes} min,score=${s.sleepScore ?: ""},deep=${s.deepMinutes ?: ""} light=${s.lightMinutes ?: ""} rem=${s.remMinutes ?: ""} awake=${s.awakeMinutes ?: ""}"
            )
        }
        bundle.workouts.forEach { w ->
            sb.appendLine(
                "workout,,${w.startEpochMs},${w.timeZoneId},${w.source}," +
                    "${csvEscape(w.title)},${w.durationMinutes} min,${csvEscape(w.category)}"
            )
        }
        bundle.gymSessions.forEach { g ->
            g.entries.forEach { entry ->
                entry.sets.filter { it.completed }.forEach { s ->
                    val rpe = s.rpe?.let { " rpe=$it" } ?: ""
                    val pr = if (s.isPr) " PR" else ""
                    sb.appendLine(
                        "gym_set,,${g.startedAtEpochMs},,,${csvEscape(entry.exerciseName)}," +
                            "${s.weightKg} kg x ${s.reps},${s.type.shortLabel}$rpe$pr"
                    )
                }
            }
        }
        return sb.toString()
    }

    override suspend fun restoreHealthBundleJson(jsonString: String): Int = withContext(ioDispatcher) {
        val bundle = runCatching { json.decodeFromString<HealthExportBundle>(jsonString) }.getOrNull() ?: return@withContext 0
        var count = 0
        q.transaction {
            bundle.activities.forEach { rec ->
                q.upsertActivity(
                    id = rec.id,
                    date_iso = rec.date.toString(),
                    timestamp_epoch_ms = rec.timestampEpochMs,
                    time_zone_id = rec.timeZoneId,
                    steps = rec.steps.toLong(),
                    distance_meters = rec.distanceMeters,
                    calories_kcal = rec.caloriesKcal.toLong(),
                    active_minutes = rec.activeMinutes.toLong(),
                    hourly_steps_json = json.encodeToString(rec.hourlyBreakdown),
                    source = rec.source.name
                )
                count++
            }
            bundle.workouts.forEach { w ->
                q.upsertWorkout(
                    id = w.id,
                    title = w.title,
                    category = w.category,
                    start_epoch_ms = w.startEpochMs,
                    duration_minutes = w.durationMinutes.toLong(),
                    distance_meters = w.distanceMeters,
                    calories_kcal = w.caloriesKcal?.toLong(),
                    avg_heart_rate_bpm = w.avgHeartRateBpm?.toLong(),
                    time_zone_id = w.timeZoneId,
                    source = w.source.name
                )
                count++
            }
            bundle.heartRateSamples.forEach { hr ->
                val dateIso = Instant.fromEpochMilliseconds(hr.timestampEpochMs)
                    .toLocalDateTime(TimeZone.of(hr.timeZoneId))
                    .date
                    .toString()
                q.upsertHeartRateSample(hr.id, dateIso, hr.timestampEpochMs, hr.timeZoneId, hr.bpm.toLong(), hr.source.name)
                count++
            }
            bundle.vitalsSummaries.forEach { v ->
                q.upsertVitalsSummary(
                    v.id, v.date.toString(), v.timestampEpochMs, v.timeZoneId,
                    v.avgHeartRateBpm?.toLong(), v.restingHeartRateBpm?.toLong(), v.minHeartRateBpm?.toLong(),
                    v.maxHeartRateBpm?.toLong(), v.hrvMs?.toLong(), v.spo2Percent?.toLong(), v.stressScore?.toLong(), v.source.name
                )
                count++
            }
            bundle.sleepSessions.forEach { s ->
                q.upsertSleepSession(
                    s.id, s.date.toString(), s.startEpochMs, s.endEpochMs, s.timeZoneId,
                    s.totalDurationMinutes.toLong(), s.deepMinutes?.toLong(), s.lightMinutes?.toLong(),
                    s.remMinutes?.toLong(), s.awakeMinutes?.toLong(), s.sleepScore?.toLong(),
                    json.encodeToString(s.stages), s.source.name
                )
                count++
            }
            bundle.syncCheckpoints.forEach { cp ->
                q.upsertSyncCheckpoint(cp.deviceAddress, cp.lastSyncEpochMs, cp.lastSyncTimeZoneId, cp.recordsSynced.toLong(), cp.statusMessage)
            }
        }
        count
    }

    override suspend fun getRecordCount(): Int = withContext(ioDispatcher) {
        q.countAllRecords().executeAsOne().toInt()
    }

    private fun Boolean.toFlag(): Long = if (this) 1L else 0L

    private fun csvEscape(value: String): String =
        if (value.contains(',') || value.contains('"') || value.contains('\n')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }

    private fun Activity_record.toDomain() = ActivityRecord(
        id = id,
        timestampEpochMs = timestamp_epoch_ms,
        timeZoneId = time_zone_id,
        date = LocalDate.parse(date_iso),
        steps = steps.toInt(),
        distanceMeters = distance_meters,
        caloriesKcal = calories_kcal.toInt(),
        activeMinutes = active_minutes.toInt(),
        hourlyBreakdown = runCatching { json.decodeFromString<List<HourlySteps>>(hourly_steps_json) }
            .getOrDefault(emptyList()),
        source = DataSource.valueOf(source)
    )

    private fun Workout_session.toDomain() = WorkoutSession(
        id = id,
        title = title,
        category = category,
        startEpochMs = start_epoch_ms,
        durationMinutes = duration_minutes.toInt(),
        distanceMeters = distance_meters,
        caloriesKcal = calories_kcal?.toInt(),
        avgHeartRateBpm = avg_heart_rate_bpm?.toInt(),
        timeZoneId = time_zone_id,
        source = DataSource.valueOf(source)
    )

    private fun Heart_rate_sample.toDomain() = HeartRateSample(
        id = id,
        timestampEpochMs = timestamp_epoch_ms,
        timeZoneId = time_zone_id,
        bpm = bpm.toInt(),
        source = DataSource.valueOf(source)
    )

    private fun Vitals_summary.toDomain() = VitalsSummary(
        id = id,
        timestampEpochMs = timestamp_epoch_ms,
        timeZoneId = time_zone_id,
        date = LocalDate.parse(date_iso),
        avgHeartRateBpm = avg_hr_bpm?.toInt(),
        restingHeartRateBpm = resting_hr_bpm?.toInt(),
        minHeartRateBpm = min_hr_bpm?.toInt(),
        maxHeartRateBpm = max_hr_bpm?.toInt(),
        hrvMs = hrv_ms?.toInt(),
        spo2Percent = spo2_percent?.toInt(),
        stressScore = stress_score?.toInt(),
        source = DataSource.valueOf(source)
    )

    private fun Sleep_session.toDomain() = SleepSession(
        id = id,
        date = LocalDate.parse(date_iso),
        startEpochMs = start_epoch_ms,
        endEpochMs = end_epoch_ms,
        timeZoneId = time_zone_id,
        totalDurationMinutes = total_duration_minutes.toInt(),
        deepMinutes = deep_minutes?.toInt(),
        lightMinutes = light_minutes?.toInt(),
        remMinutes = rem_minutes?.toInt(),
        awakeMinutes = awake_minutes?.toInt(),
        sleepScore = sleep_score?.toInt(),
        stages = runCatching { json.decodeFromString<List<SleepStageSegment>>(stages_json) }
            .getOrDefault(emptyList()),
        source = DataSource.valueOf(source)
    )

    private fun Workout_detail.toDomain() = WorkoutDetail(
        workoutId = workout_id,
        steps = steps?.toInt(),
        avgPaceSecPerKm = avg_pace_sec_per_km?.toInt(),
        splits = runCatching { json.decodeFromString<List<WorkoutSplit>>(splits_json) }
            .getOrDefault(emptyList()),
        routePoints = runCatching { json.decodeFromString<List<RoutePoint>>(route_json) }
            .getOrDefault(emptyList())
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

    private fun Sync_checkpoint.toDomain() = SyncCheckpoint(
        deviceAddress = device_address,
        lastSyncEpochMs = last_sync_epoch_ms,
        lastSyncTimeZoneId = last_sync_time_zone_id,
        recordsSynced = records_synced.toInt(),
        statusMessage = status_message
    )
}
