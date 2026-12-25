package com.qorehealth.core.domain.repository

import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.HealthConnectSourceSummary
import com.qorehealth.core.domain.model.HealthConnectSyncPrefs
import com.qorehealth.core.domain.model.HealthExportBundle
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.PairedDeviceInfo
import com.qorehealth.core.domain.model.ReminderPrefs
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SyncCheckpoint
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.TrainingScheduleMode
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WeeklyPlanDay
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutSession
import kotlinx.datetime.DayOfWeek
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

interface HealthRepository {
    fun observeActivities(includeDemo: Boolean): Flow<List<ActivityRecord>>
    fun observeActivityForDate(date: LocalDate, includeDemo: Boolean): Flow<ActivityRecord?>
    fun observeWorkouts(includeDemo: Boolean): Flow<List<WorkoutSession>>
    fun observeWorkoutDetails(): Flow<Map<String, WorkoutDetail>>
    fun observeHeartRateSamples(date: LocalDate, includeDemo: Boolean): Flow<List<HeartRateSample>>
    fun observeVitalsSummaries(includeDemo: Boolean): Flow<List<VitalsSummary>>
    fun observeVitalsForDate(date: LocalDate, includeDemo: Boolean): Flow<VitalsSummary?>
    fun observeSleepSessions(includeDemo: Boolean): Flow<List<SleepSession>>
    fun observeSleepForDate(date: LocalDate, includeDemo: Boolean): Flow<SleepSession?>
    fun observeLatestSyncCheckpoint(): Flow<SyncCheckpoint?>

    suspend fun upsertActivity(record: ActivityRecord)
    suspend fun upsertWorkout(workout: WorkoutSession)
    suspend fun upsertWorkoutDetail(detail: WorkoutDetail)
    suspend fun getWorkoutDetail(workoutId: String): WorkoutDetail?
    suspend fun upsertHeartRateSamples(samples: List<HeartRateSample>)
    suspend fun upsertVitals(summary: VitalsSummary)
    suspend fun upsertSleep(session: SleepSession)
    suspend fun saveSyncCheckpoint(checkpoint: SyncCheckpoint)

    suspend fun seedDemoFixturesIfEmpty()
    suspend fun deleteDemoFixtures()
    suspend fun deleteHealthConnectData()
    suspend fun replaceHealthConnectSnapshot(
        activities: List<ActivityRecord>,
        workouts: List<WorkoutSession>,
        heartRateSamples: List<HeartRateSample>,
        vitalsSummaries: List<VitalsSummary>,
        sleepSessions: List<SleepSession>,
        checkpoint: SyncCheckpoint
    )
    suspend fun deleteAllHealthData()

    suspend fun buildExportBundle(includeDemo: Boolean): HealthExportBundle
    suspend fun exportAsJson(includeDemo: Boolean): String
    suspend fun exportAsCsv(includeDemo: Boolean): String
    suspend fun restoreHealthBundleJson(jsonString: String): Int
    suspend fun getRecordCount(): Int
}

interface AppPreferencesRepository {
    val demoModeEnabled: Flow<Boolean>
    val themeMode: Flow<ThemeMode>
    val dynamicColorEnabled: Flow<Boolean>
    val userGoals: Flow<UserGoals>
    val pairedDevice: Flow<PairedDeviceInfo?>
    val backgroundSyncEnabled: Flow<Boolean>
    val onboardingCompleted: Flow<Boolean>
    val currentThemeMode: ThemeMode
    val currentDynamicColorEnabled: Boolean
    val currentOnboardingCompleted: Boolean
    val healthConnectPrefs: Flow<HealthConnectSyncPrefs>
    val healthConnectResolvedCalorieMode: Flow<com.qorehealth.core.domain.model.CalorieMode>
    val healthConnectSources: Flow<List<HealthConnectSourceSummary>>
    val reminderPrefs: Flow<ReminderPrefs>
    val weightUnit: Flow<WeightUnit>
    val equipmentPlace: Flow<EquipmentPlace>
    val trainingScheduleMode: Flow<TrainingScheduleMode>

    suspend fun setDemoModeEnabled(enabled: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColorEnabled(enabled: Boolean)
    suspend fun updateGoals(goals: UserGoals)
    suspend fun setPairedDevice(device: PairedDeviceInfo?)
    suspend fun setBackgroundSyncEnabled(enabled: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun updateHealthConnectPrefs(prefs: HealthConnectSyncPrefs)
    suspend fun saveHealthConnectSyncMeta(
        resolvedCalorieMode: com.qorehealth.core.domain.model.CalorieMode,
        sources: List<HealthConnectSourceSummary>
    )
    suspend fun updateReminderPrefs(prefs: ReminderPrefs)
    suspend fun setWeightUnit(unit: WeightUnit)
    suspend fun setEquipmentPlace(place: EquipmentPlace)
    suspend fun setTrainingScheduleMode(mode: TrainingScheduleMode)
    suspend fun clearAllPreferences()
}

interface GymRepository {
    fun observeAllExercises(): Flow<List<ExerciseDef>>
    fun observeFavouriteExerciseIds(): Flow<Set<String>>
    fun observeRoutines(): Flow<List<RoutineDef>>
    fun observeWeeklyPlan(): Flow<List<WeeklyPlanDay>>
    fun observeGymSessions(): Flow<List<GymSessionRecord>>

    suspend fun upsertCustomExercise(exercise: ExerciseDef)
    suspend fun setExerciseFavourite(exerciseId: String, favourite: Boolean)
    suspend fun upsertRoutine(routine: RoutineDef)
    suspend fun deleteRoutine(routineId: String)
    suspend fun setWeeklyPlanDay(dayOfWeek: DayOfWeek, routineId: String?)
    suspend fun saveGymSession(record: GymSessionRecord)
    suspend fun deleteGymSession(workoutId: String)
    suspend fun deleteAllGymData()
}
