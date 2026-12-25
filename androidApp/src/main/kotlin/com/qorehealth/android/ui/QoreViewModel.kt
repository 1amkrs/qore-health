package com.qorehealth.android.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qorehealth.android.data.AppUpdateChecker
import com.qorehealth.android.data.AppUpdateState
import com.qorehealth.android.data.HealthConnectAvailability
import com.qorehealth.android.data.HealthConnectBridge
import com.qorehealth.android.data.ReminderScheduler
import com.qorehealth.android.ui.components.QoreToastMessage
import com.qorehealth.android.ui.components.ToastTone
import com.qorehealth.android.widget.QoreWidgetProvider
import com.qorehealth.android.workout.ExerciseAssetLoader
import com.qorehealth.android.workout.LiveGymController
import com.qorehealth.android.workout.LiveWorkoutController
import com.qorehealth.core.data.SqlDelightGymRepository
import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.CalorieMode
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.HealthConnectMetricPermission
import com.qorehealth.core.domain.model.HealthConnectSourceSummary
import com.qorehealth.core.domain.model.HealthConnectSyncPrefs
import com.qorehealth.core.domain.model.HealthInsight
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.LiveGymSessionState
import com.qorehealth.core.domain.model.LiveWorkoutState
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.PairedDeviceInfo
import com.qorehealth.core.domain.model.ReminderPrefs
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SyncCheckpoint
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.TimeRange
import com.qorehealth.core.domain.model.TrainingScheduleMode
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WeeklyPlanDay
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutGoal
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.usecase.GymMath
import kotlinx.datetime.DayOfWeek
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.domain.usecase.GenerateHealthInsightsUseCase
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.flow.map
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.BleDeviceTransport
import com.qorehealth.core.protocol.BleError
import com.qorehealth.core.protocol.BleScanResult
import com.qorehealth.core.protocol.ProtocolVerificationStatus
import com.qorehealth.core.protocol.QoreProtocolDecoder
import com.qorehealth.core.protocol.RawBlePacket
import com.qorehealth.core.protocol.RawGattCapture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class QoreUiState(
    val todayDate: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
    val selectedDate: LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date,
    val activityRange: TimeRange = TimeRange.DAY,
    val heartRange: TimeRange = TimeRange.DAY,
    val sleepRange: TimeRange = TimeRange.DAY,
    val dynamicColorEnabled: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val goals: UserGoals = UserGoals(),
    val backgroundSyncEnabled: Boolean = true,
    val activities: List<ActivityRecord> = emptyList(),
    val todayActivity: ActivityRecord? = null,
    val selectedActivity: ActivityRecord? = null,
    val workouts: List<WorkoutSession> = emptyList(),
    val todayHeartRateSamples: List<HeartRateSample> = emptyList(),
    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val vitalsSummaries: List<VitalsSummary> = emptyList(),
    val todayVitals: VitalsSummary? = null,
    val selectedVitals: VitalsSummary? = null,
    val sleepSessions: List<SleepSession> = emptyList(),
    val todaySleep: SleepSession? = null,
    val selectedSleep: SleepSession? = null,
    val insights: List<HealthInsight> = emptyList(),
    val latestCheckpoint: SyncCheckpoint? = null,
    val pairedDevice: PairedDeviceInfo? = null,
    val bleConnectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val bleScanResults: List<BleScanResult> = emptyList(),
    val bleConnectedDevice: BleScanResult? = null,
    val latestGattCapture: RawGattCapture? = null,
    val rawPackets: List<RawBlePacket> = emptyList(),
    val bleError: BleError? = null,
    val isBluetoothEnabled: Boolean = false,
    val protocolStatus: ProtocolVerificationStatus = ProtocolVerificationStatus.NOT_VERIFIED,
    val healthConnectAvailability: HealthConnectAvailability = HealthConnectAvailability.UNAVAILABLE,
    val healthConnectGranted: Boolean = false,
    val healthConnectHasAllPermissions: Boolean = false,
    val healthConnectSyncing: Boolean = false,
    val healthConnectSyncStage: String? = null,
    val healthConnectPermissions: Set<String> = emptySet(),
    val healthConnectPermissionStatuses: List<HealthConnectMetricPermission> = emptyList(),
    val healthConnectPrefs: HealthConnectSyncPrefs = HealthConnectSyncPrefs(),
    val healthConnectResolvedCalorieMode: CalorieMode = CalorieMode.ACTIVE,
    val healthConnectSources: List<HealthConnectSourceSummary> = emptyList(),
    val reminderPrefs: ReminderPrefs = ReminderPrefs(),
    val stepStreakDays: Int = 0,
    val sleepStreakDays: Int = 0,
    val personalBestSteps: Int = 0,
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val appRepoUrl: String = "https://github.com/1amkrs/qore-health",
    val recordCount: Int = 0,
    val toast: QoreToastMessage? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class QoreViewModel(
    private val appContext: Context,
    private val healthRepo: HealthRepository,
    private val gymRepo: SqlDelightGymRepository,
    private val prefsRepo: AppPreferencesRepository,
    private val bleTransport: BleDeviceTransport,
    private val protocolDecoder: QoreProtocolDecoder,
    private val healthConnectBridge: HealthConnectBridge,
    private val updateChecker: AppUpdateChecker,
    private val liveWorkoutController: LiveWorkoutController,
    private val liveGymController: LiveGymController
) : ViewModel() {

    val liveWorkout: StateFlow<LiveWorkoutState> = liveWorkoutController.state
    val liveGym: StateFlow<LiveGymSessionState> = liveGymController.state

    val workoutDetails: StateFlow<Map<String, WorkoutDetail>> = healthRepo.observeWorkoutDetails()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyMap()
        )

    val allExercises: StateFlow<List<ExerciseDef>> = gymRepo.observeAllExercises()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val favouriteExerciseIds: StateFlow<Set<String>> = gymRepo.observeFavouriteExerciseIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())

    val routines: StateFlow<List<RoutineDef>> = gymRepo.observeRoutines()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val weeklyPlan: StateFlow<List<WeeklyPlanDay>> = gymRepo.observeWeeklyPlan()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val gymSessions: StateFlow<List<GymSessionRecord>> = gymRepo.observeGymSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val weightUnit: StateFlow<WeightUnit> = prefsRepo.weightUnit
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), WeightUnit.KG)

    val equipmentPlace: StateFlow<EquipmentPlace> = prefsRepo.equipmentPlace
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), EquipmentPlace.ALL)

    val trainingScheduleMode: StateFlow<TrainingScheduleMode> = prefsRepo.trainingScheduleMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), TrainingScheduleMode.FIXED_WEEK)

    private val _todayDate = MutableStateFlow(
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    )
    private val _selectedDate = MutableStateFlow(_todayDate.value)
    private val _activityRange = MutableStateFlow(TimeRange.DAY)
    private val _heartRange = MutableStateFlow(TimeRange.DAY)
    private val _sleepRange = MutableStateFlow(TimeRange.DAY)
    private val _recordCount = MutableStateFlow(0)
    private val _toast = MutableStateFlow<QoreToastMessage?>(null)
    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    private val _hcGranted = MutableStateFlow(false)
    private val _hcAllGranted = MutableStateFlow(false)
    private val _hcSyncing = MutableStateFlow(false)
    private val _hcSyncStage = MutableStateFlow<String?>(null)
    private val _hcPermStatuses = MutableStateFlow<List<HealthConnectMetricPermission>>(emptyList())
    private var lastAutoSyncEpochMs = 0L
    private val healthConnectStatus = healthConnectBridge.checkAvailability()
    private val tutorialPrefs = appContext.getSharedPreferences("qore_tutorial_hints", Context.MODE_PRIVATE)
    private var updateDownloadJob: Job? = null

    private val activitiesFlow = healthRepo.observeActivities(includeDemo = false)
        .map { HealthMath.mergeActivitiesByDate(it) }
    private val workoutsFlow = healthRepo.observeWorkouts(includeDemo = false)
    private val vitalsFlow = healthRepo.observeVitalsSummaries(includeDemo = false)
    private val sleepFlow = healthRepo.observeSleepSessions(includeDemo = false)
    private val todayHrSamplesFlow = _todayDate.flatMapLatest { date ->
        healthRepo.observeHeartRateSamples(date = date, includeDemo = false)
    }
    private val hrSamplesFlow = _selectedDate.flatMapLatest { date ->
        healthRepo.observeHeartRateSamples(date = date, includeDemo = false)
    }

    private val healthDataFlow = combine(
        activitiesFlow,
        workoutsFlow,
        vitalsFlow,
        sleepFlow,
        combine(hrSamplesFlow, todayHrSamplesFlow) { sel, today -> sel to today }
    ) { activities, workouts, vitals, sleep, (hrSamples, todayHrSamples) ->
        HealthBundle(activities, workouts, vitals, sleep, hrSamples, todayHrSamples)
    }

    private val prefsFlow = combine(
        prefsRepo.themeMode,
        prefsRepo.userGoals,
        prefsRepo.pairedDevice,
        prefsRepo.backgroundSyncEnabled
    ) { theme, goals, paired, bgSync ->
        PrefsBundle(theme, goals, paired, bgSync)
    }

    private val bleFlow = combine(
        bleTransport.connectionState,
        bleTransport.scanResults,
        bleTransport.connectedDevice,
        bleTransport.latestGattCapture,
        bleTransport.lastError
    ) { state, results, connected, gatt, error ->
        BleBundle(state, results, connected, gatt, error)
    }

    private val controlsFlow = combine(
        _todayDate,
        _selectedDate,
        _activityRange,
        _heartRange,
        combine(_sleepRange, _recordCount) { sl, cnt -> sl to cnt }
    ) { today, date, actRange, hrRange, (slRange, count) ->
        ControlsBundle(today, date, actRange, hrRange, slRange, count)
    }

    private val metaFlow = combine(
        healthRepo.observeLatestSyncCheckpoint(),
        bleTransport.packetLog,
        bleTransport.isBluetoothEnabled,
        prefsRepo.dynamicColorEnabled,
        prefsRepo.onboardingCompleted
    ) { cp, packets, btEnabled, dynamicColor, onboarded ->
        MetaBundle(cp, packets, btEnabled, dynamicColor, onboarded)
    }

    private val hcMetaFlow = combine(
        prefsRepo.healthConnectPrefs,
        prefsRepo.healthConnectResolvedCalorieMode,
        prefsRepo.healthConnectSources,
        combine(_hcSyncStage, _hcPermStatuses) { stage, statuses -> stage to statuses },
        prefsRepo.reminderPrefs
    ) { hcPrefs, calMode, sources, (stage, statuses), remPrefs ->
        HcMetaBundle(hcPrefs, calMode, sources, stage, statuses, remPrefs)
    }

    val uiState: StateFlow<QoreUiState> = combine(
        healthDataFlow,
        prefsFlow,
        bleFlow,
        controlsFlow,
        combine(
            metaFlow,
            _toast,
            _updateState,
            combine(_hcGranted, _hcAllGranted, _hcSyncing) { g, all, s -> Triple(g, all, s) },
            hcMetaFlow
        ) { meta, toast, upd, (hcGranted, hcAllGranted, hcSyncing), hcMeta ->
            ExtraUiBundle(meta, toast, upd, hcGranted, hcAllGranted, hcSyncing, hcMeta)
        }
    ) { data, prefs, ble, controls, ex ->
        val extra = ex.meta
        val todayDate = controls.todayDate
        val todayActivity = data.activities.firstOrNull { it.date == todayDate }
        val todayVitals = data.vitals.firstOrNull { it.date == todayDate }
        val todaySleep = data.sleep.firstOrNull { it.date == todayDate }
        val selectedActivity = data.activities.firstOrNull { it.date == controls.selectedDate }
        val selectedVitals = data.vitals.firstOrNull { it.date == controls.selectedDate }
        val selectedSleep = data.sleep.firstOrNull { it.date == controls.selectedDate }

        val insights = GenerateHealthInsightsUseCase(
            todayActivity = todayActivity,
            recentActivities = data.activities,
            latestVitals = todayVitals,
            latestSleep = todaySleep,
            goals = prefs.goals,
            isDemoMode = false
        )

        val enrichedDevice = prefs.pairedDevice?.let { dev ->
            enrichPairedDeviceFromGatt(dev, ble.gattCapture)
        }

        QoreUiState(
            todayDate = todayDate,
            selectedDate = controls.selectedDate,
            activityRange = controls.activityRange,
            heartRange = controls.heartRange,
            sleepRange = controls.sleepRange,
            dynamicColorEnabled = extra.dynamicColor,
            onboardingCompleted = extra.onboardingCompleted,
            themeMode = prefs.themeMode,
            goals = prefs.goals,
            backgroundSyncEnabled = prefs.bgSync,
            activities = data.activities,
            todayActivity = todayActivity,
            selectedActivity = selectedActivity,
            workouts = data.workouts,
            todayHeartRateSamples = data.todayHrSamples,
            heartRateSamples = data.hrSamples,
            vitalsSummaries = data.vitals,
            todayVitals = todayVitals,
            selectedVitals = selectedVitals,
            sleepSessions = data.sleep,
            todaySleep = todaySleep,
            selectedSleep = selectedSleep,
            insights = insights,
            latestCheckpoint = extra.checkpoint,
            pairedDevice = enrichedDevice,
            bleConnectionState = ble.connectionState,
            bleScanResults = ble.scanResults,
            bleConnectedDevice = ble.connectedDevice,
            latestGattCapture = ble.gattCapture,
            rawPackets = extra.packets,
            bleError = ble.error,
            isBluetoothEnabled = extra.btEnabled,
            protocolStatus = protocolDecoder.status,
            healthConnectAvailability = healthConnectStatus,
            healthConnectGranted = ex.hcGranted,
            healthConnectHasAllPermissions = ex.hcAllGranted,
            healthConnectSyncing = ex.hcSyncing,
            healthConnectSyncStage = ex.hcMeta.syncStage,
            healthConnectPermissions = healthConnectBridge.readPermissions,
            healthConnectPermissionStatuses = ex.hcMeta.permStatuses,
            healthConnectPrefs = ex.hcMeta.prefs,
            healthConnectResolvedCalorieMode = ex.hcMeta.resolvedCalorieMode,
            healthConnectSources = ex.hcMeta.sources,
            reminderPrefs = ex.hcMeta.reminderPrefs,
            stepStreakDays = HealthMath.currentStepStreak(data.activities, prefs.goals.dailySteps, todayDate),
            sleepStreakDays = HealthMath.currentSleepStreak(data.sleep, prefs.goals.dailySleepMinutes, todayDate),
            personalBestSteps = HealthMath.personalBestSteps(data.activities),
            updateState = ex.updateState,
            appRepoUrl = updateChecker.repoHtmlUrl,
            recordCount = controls.recordCount,
            toast = ex.toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = QoreUiState(
            dynamicColorEnabled = prefsRepo.currentDynamicColorEnabled,
            onboardingCompleted = prefsRepo.currentOnboardingCompleted,
            themeMode = prefsRepo.currentThemeMode,
            healthConnectAvailability = healthConnectStatus,
            healthConnectPermissions = healthConnectBridge.readPermissions
        )
    )

    init {
        viewModelScope.launch {
            healthRepo.deleteDemoFixtures()
            prefsRepo.setDemoModeEnabled(false)
            gymRepo.ensureStarterRoutinesSeeded()
            gymRepo.setBundledLibrary(ExerciseAssetLoader.loadBundledExercises(appContext))
            refreshRecordCount()
            refreshHealthConnectOnResume(forceCheck = true)
        }
    }

    fun onAppResumed() {
        liveGymController.refreshOnResume()
        val nowDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        if (nowDate != _todayDate.value) {
            val prevToday = _todayDate.value
            _todayDate.value = nowDate
            if (_selectedDate.value == prevToday) {
                _selectedDate.value = nowDate
            }
        }
        refreshBluetoothState()
        viewModelScope.launch {
            refreshHealthConnectOnResume(forceCheck = false)
        }
    }

    private suspend fun refreshHealthConnectOnResume(forceCheck: Boolean) {
        val statuses = healthConnectBridge.getPermissionStatuses()
        _hcPermStatuses.value = statuses
        val grantedCount = statuses.count { it.granted }
        val granted = grantedCount > 0
        _hcGranted.value = granted
        _hcAllGranted.value = granted && grantedCount == statuses.size
        val nowMs = System.currentTimeMillis()
        val stale = forceCheck || (nowMs - lastAutoSyncEpochMs > 5 * 60_000L)
        if (granted && stale && prefsRepo.backgroundSyncEnabled.first()) {
            lastAutoSyncEpochMs = nowMs
            syncHealthConnect(showEmptyToast = false)
        }
    }

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
    }

    fun setActivityRange(range: TimeRange) { _activityRange.value = range }
    fun setHeartRange(range: TimeRange) { _heartRange.value = range }
    fun setSleepRange(range: TimeRange) { _sleepRange.value = range }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDynamicColorEnabled(enabled) }
    }

    fun completeOnboarding(goals: UserGoals) {
        viewModelScope.launch {
            prefsRepo.updateGoals(goals)
            refreshRecordCount()
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun reopenOnboarding() {
        tutorialPrefs.edit().clear().apply()
        viewModelScope.launch { prefsRepo.setOnboardingCompleted(false) }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBackgroundSyncEnabled(enabled) }
    }

    fun updateGoals(goals: UserGoals) {
        viewModelScope.launch {
            prefsRepo.updateGoals(goals)
            QoreWidgetProvider.refreshAll(appContext)
            showToast("Goals saved", ToastTone.SUCCESS)
        }
    }

    fun updateReminderPrefs(prefs: ReminderPrefs) {
        viewModelScope.launch {
            prefsRepo.updateReminderPrefs(prefs)
            ReminderScheduler.applyPrefs(appContext, prefs)
            val count = (if (prefs.morningSleepEnabled) 1 else 0) + (if (prefs.eveningStepsEnabled) 1 else 0)
            showToast(if (count > 0) "Reminders saved ($count active)" else "Reminders turned off", ToastTone.SUCCESS)
        }
    }

    fun logManualWorkout(
        title: String,
        category: String,
        durationMinutes: Int,
        distanceKm: Double?,
        caloriesKcal: Int?,
        date: LocalDate
    ) {
        viewModelScope.launch {
            val tz = TimeZone.currentSystemDefault()
            val nowMs = System.currentTimeMillis()
            val startMs = if (date == _todayDate.value) {
                nowMs - durationMinutes * 60_000L
            } else {
                kotlinx.datetime.LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, 12, 0)
                    .let {
                        java.time.LocalDateTime.of(it.year, it.monthNumber, it.dayOfMonth, it.hour, it.minute)
                            .atZone(java.time.ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }
            }
            val workout = WorkoutSession(
                id = "manual-workout-$nowMs",
                title = title.trim().ifBlank { category },
                category = category,
                startEpochMs = startMs,
                durationMinutes = durationMinutes.coerceAtLeast(1),
                distanceMeters = distanceKm?.takeIf { it > 0.0 }?.times(1000.0),
                caloriesKcal = caloriesKcal?.takeIf { it > 0 },
                avgHeartRateBpm = null,
                timeZoneId = tz.id,
                source = DataSource.MANUAL
            )
            healthRepo.upsertWorkout(workout)
            refreshRecordCount()
            QoreWidgetProvider.refreshAll(appContext)
            showToast("Logged ${workout.title}", ToastTone.SUCCESS)
        }
    }

    fun logManualSteps(stepsToAdd: Int, date: LocalDate) {
        if (stepsToAdd <= 0) return
        viewModelScope.launch {
            val tz = TimeZone.currentSystemDefault()
            val existingManual = healthRepo.observeActivities(includeDemo = false).first()
                .firstOrNull { it.date == date && it.source == DataSource.MANUAL }
            val newSteps = (existingManual?.steps ?: 0) + stepsToAdd
            healthRepo.upsertActivity(
                ActivityRecord(
                    id = "manual-activity-$date",
                    timestampEpochMs = System.currentTimeMillis(),
                    timeZoneId = tz.id,
                    date = date,
                    steps = newSteps,
                    distanceMeters = existingManual?.distanceMeters ?: 0.0,
                    caloriesKcal = existingManual?.caloriesKcal ?: 0,
                    activeMinutes = existingManual?.activeMinutes ?: 0,
                    hourlyBreakdown = existingManual?.hourlyBreakdown ?: emptyList(),
                    source = DataSource.MANUAL
                )
            )
            refreshRecordCount()
            QoreWidgetProvider.refreshAll(appContext)
            showToast("Added ${FormatUtils.steps(stepsToAdd)} steps", ToastTone.SUCCESS)
        }
    }

    fun startBleScan() = bleTransport.startScan()
    fun stopBleScan() = bleTransport.stopScan()
    fun refreshBluetoothState() = bleTransport.refreshBluetoothState()
    fun clearBleError() = bleTransport.clearError()

    fun connectDevice(result: BleScanResult) {
        bleTransport.connect(result)
        viewModelScope.launch {
            prefsRepo.setPairedDevice(
                PairedDeviceInfo(
                    name = result.name ?: "Health Device",
                    address = result.address,
                    protocolVerified = false
                )
            )
        }
    }

    fun disconnectDevice() {
        bleTransport.disconnect()
    }

    fun unpairDevice() {
        bleTransport.disconnect()
        bleTransport.clearError()
        viewModelScope.launch {
            prefsRepo.setPairedDevice(null)
            showToast("Device removed", ToastTone.INFO)
        }
    }

    fun readStandardDeviceInfo() {
        bleTransport.readStandardInfoIfPresent()
        showToast("Syncing device info…", ToastTone.INFO)
    }

    fun onHealthConnectPermissionsResult(granted: Set<String>) {
        val hasAny = granted.any { it in healthConnectBridge.readPermissions }
        val hasAll = healthConnectBridge.readPermissions.all { it in granted }
        _hcGranted.value = hasAny
        _hcAllGranted.value = hasAll
        viewModelScope.launch {
            _hcPermStatuses.value = healthConnectBridge.getPermissionStatuses()
        }
        if (hasAny) {
            syncHealthConnect(showEmptyToast = true)
        } else {
            showToast("Health Connect access wasn't granted", ToastTone.ERROR)
        }
    }

    fun updateHealthConnectPrefs(newPrefs: HealthConnectSyncPrefs, triggerSync: Boolean = true) {
        viewModelScope.launch {
            prefsRepo.updateHealthConnectPrefs(newPrefs)
            if (triggerSync && _hcGranted.value) {
                syncHealthConnect(showEmptyToast = true)
            }
        }
    }

    fun openHealthConnectSettings() {
        if (!healthConnectBridge.openHealthConnectSettings()) {
            showToast("Couldn't open Health Connect settings.", ToastTone.ERROR)
        }
    }

    fun syncHealthConnect(showEmptyToast: Boolean = true) {
        if (_hcSyncing.value) return
        viewModelScope.launch {
            _hcSyncing.value = true
            _hcSyncStage.value = "Starting sync…"
            try {
                val hcPrefs = prefsRepo.healthConnectPrefs.first()
                val result = healthConnectBridge.sync(
                    prefs = hcPrefs,
                    healthRepo = healthRepo,
                    onStage = { stage -> _hcSyncStage.value = stage }
                )
                val statuses = healthConnectBridge.getPermissionStatuses()
                _hcPermStatuses.value = statuses
                val grantedCount = statuses.count { it.granted }
                _hcGranted.value = grantedCount > 0
                _hcAllGranted.value = grantedCount == statuses.size && statuses.isNotEmpty()
                if (result.succeeded) {
                    lastAutoSyncEpochMs = System.currentTimeMillis()
                    prefsRepo.saveHealthConnectSyncMeta(
                        resolvedCalorieMode = result.resolvedCalorieMode,
                        sources = result.sources
                    )
                }
                refreshRecordCount()
                QoreWidgetProvider.refreshAll(appContext)
                if (showEmptyToast || result.recordsSynced > 0 || !result.succeeded) {
                    val tone = when {
                        !result.succeeded -> ToastTone.ERROR
                        result.recordsSynced > 0 -> ToastTone.SUCCESS
                        else -> ToastTone.INFO
                    }
                    showToast(result.message, tone)
                }
            } finally {
                _hcSyncing.value = false
                _hcSyncStage.value = null
            }
        }
    }

    fun exportGattDumpJson(): String? = bleTransport.exportLatestGattJson()

    suspend fun exportHealthJson(): String =
        healthRepo.exportAsJson(includeDemo = false)

    suspend fun exportHealthCsv(): String =
        healthRepo.exportAsCsv(includeDemo = false)

    fun deleteAllData() {
        viewModelScope.launch {
            healthRepo.deleteAllHealthData()
            gymRepo.deleteAllGymData()
            gymRepo.ensureStarterRoutinesSeeded()
            refreshRecordCount()
            QoreWidgetProvider.refreshAll(appContext)
            showToast("All data deleted", ToastTone.SUCCESS)
        }
    }

    fun showToast(
        message: String,
        tone: ToastTone = ToastTone.INFO,
        durationMs: Long = 2_800L
    ) {
        _toast.value = QoreToastMessage(text = message, tone = tone, durationMs = durationMs)
    }

    /**
     * Displays a concise, one-time Material 3 Expressive tip the first time
     * a user opens a core screen after onboarding. Never interrupts active feedback toasts.
     */
    fun maybeShowTutorialHint(route: String) {
        if (_toast.value != null) return
        val hintText = when (route) {
            "home" -> "Tap the round button on the bottom-right to switch pages."
            "activity" -> "Tap + on the bottom-left to log a workout or add steps."
            "workouts" -> "Tap muscles on the body map to build a session, or pick a routine."
            "gym_session" -> "Check off a set to start the rest timer automatically."
            "active_workout" -> "Hold Stop to finish safely, or lock controls for your pocket."
            "sleep" -> "Connect a device or sync Health Connect to view sleep trends."
            "device" -> "Tap Find Devices to discover nearby bands, watches, or rings."
            "more" -> "Manage Health Connect, reminders, and in-app updates here."
            else -> return
        }
        val key = "seen_$route"
        if (tutorialPrefs.getBoolean(key, false)) return
        tutorialPrefs.edit().putBoolean(key, true).apply()
        showToast(hintText, ToastTone.INFO, durationMs = 4_200L)
    }

    fun clearToast() {
        _toast.value = null
    }

    fun notifyMessage(message: String) {
        showToast(message, ToastTone.INFO)
    }

    fun notifyError(message: String) {
        showToast(message, ToastTone.ERROR)
    }

    private fun enrichPairedDeviceFromGatt(
        base: PairedDeviceInfo,
        capture: RawGattCapture?
    ): PairedDeviceInfo {
        if (capture == null || !capture.deviceAddress.equals(base.address, ignoreCase = true)) {
            return base
        }
        var battery = base.batteryPercent
        var firmware = base.firmwareVersion
        capture.services.forEach { svc ->
            svc.characteristics.forEach { ch ->
                val shortUuid = ch.uuid.lowercase()
                val hex = ch.readValueHex
                if (shortUuid.startsWith("00002a19-") && hex != null) {
                    val clean = hex.trim().replace(" ", "")
                    val firstByte = if (clean.length >= 2) clean.substring(0, 2).toIntOrNull(16) else null
                    if (firstByte != null && firstByte in 0..100) battery = firstByte
                }
                if (shortUuid.startsWith("00002a26-") && !ch.readValueUtf8.isNullOrBlank()) {
                    firmware = ch.readValueUtf8
                }
            }
        }
        return base.copy(batteryPercent = battery, firmwareVersion = firmware)
    }

    fun checkForUpdates() {
        if (_updateState.value is AppUpdateState.Checking || _updateState.value is AppUpdateState.Downloading) return
        viewModelScope.launch {
            _updateState.value = AppUpdateState.Checking
            _updateState.value = updateChecker.checkLatestRelease()
        }
    }

    fun downloadUpdate(latestVersion: String, downloadUrl: String) {
        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _updateState.value = AppUpdateState.Downloading(
                latestVersion = latestVersion,
                progress = 0f,
                downloadedMb = 0f,
                totalMb = null
            )
            try {
                val result = updateChecker.downloadApk(downloadUrl) { progress, dlMb, totalMb ->
                    _updateState.value = AppUpdateState.Downloading(
                        latestVersion = latestVersion,
                        progress = progress,
                        downloadedMb = dlMb,
                        totalMb = totalMb
                    )
                }
                result.fold(
                    onSuccess = { apkFile ->
                        _updateState.value = AppUpdateState.ReadyToInstall(
                            latestVersion = latestVersion,
                            apkFile = apkFile
                        )
                    },
                    onFailure = { err ->
                        _updateState.value = AppUpdateState.DownloadFailed(
                            latestVersion = latestVersion,
                            message = err.message ?: "Download failed.",
                            downloadUrl = downloadUrl
                        )
                    }
                )
            } catch (_: CancellationException) {
                _updateState.value = AppUpdateState.Idle
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateState.value = AppUpdateState.Idle
    }

    fun resetUpdateState() {
        if (_updateState.value is AppUpdateState.Downloading) {
            updateDownloadJob?.cancel()
            updateDownloadJob = null
            showToast("Update download cancelled", ToastTone.INFO)
        }
        _updateState.value = AppUpdateState.Idle
    }

    // --- Live Workout controls ---
    fun hasStepSensor(): Boolean = liveWorkoutController.hasStepSensor()
    fun hasLocationPermission(): Boolean = liveWorkoutController.hasLocationPermission()
    fun hasActivityRecognitionPermission(): Boolean = liveWorkoutController.hasActivityRecognitionPermission()

    fun startLiveWorkout(
        category: WorkoutCategory,
        goal: WorkoutGoal,
        trackGps: Boolean,
        trackSteps: Boolean,
        useCountdown: Boolean
    ) {
        liveWorkoutController.startWorkout(category, goal, trackGps, trackSteps, useCountdown)
    }

    fun skipWorkoutCountdown() = liveWorkoutController.skipCountdown()
    fun toggleWorkoutPause() = liveWorkoutController.togglePause()
    fun recordWorkoutLap() {
        if (!liveWorkoutController.recordLap()) {
            showToast("Wait a second before recording another lap.", ToastTone.INFO)
        }
    }
    fun toggleWorkoutLock() = liveWorkoutController.toggleScreenLock()
    fun finishWorkoutToSummary() = liveWorkoutController.finishToSummary()

    fun saveWorkoutSummary(title: String, caloriesKcal: Int?) {
        viewModelScope.launch {
            val saved = liveWorkoutController.saveSummary(title, caloriesKcal)
            if (saved != null) {
                refreshRecordCount()
                showToast("Saved ${saved.title}", ToastTone.SUCCESS)
            }
        }
    }

    fun discardLiveWorkout() {
        liveWorkoutController.discardWorkout()
        showToast("Workout discarded", ToastTone.INFO)
    }

    // --- Standalone Workouts (Gym / Strength) controls ---
    fun startRoutineSession(routine: RoutineDef) {
        viewModelScope.launch {
            val catalog = gymRepo.observeAllExercises().first()
            val history = gymRepo.observeGymSessions().first()
            liveGymController.startFromRoutine(routine, catalog, history)
        }
    }

    fun startMuscleFocusSession(muscles: Set<MuscleGroup>) {
        viewModelScope.launch {
            val catalog = gymRepo.observeAllExercises().first()
            val history = gymRepo.observeGymSessions().first()
            val place = prefsRepo.equipmentPlace.first()
            val allowed = if (place == EquipmentPlace.ALL) null else place.allowed
            val picked = GymMath.buildMuscleFocusExercises(muscles, catalog, allowedEquipment = allowed)
            val title = muscles.take(2).joinToString(" & ") { it.displayName }.ifBlank { "Strength session" }
            liveGymController.startFromExercises(title = title, exercises = picked, history = history)
        }
    }

    fun setWeightUnit(unit: WeightUnit) {
        viewModelScope.launch { prefsRepo.setWeightUnit(unit) }
    }

    fun setEquipmentPlace(place: EquipmentPlace) {
        viewModelScope.launch { prefsRepo.setEquipmentPlace(place) }
    }

    fun setScheduleMode(mode: TrainingScheduleMode) {
        viewModelScope.launch { prefsRepo.setTrainingScheduleMode(mode) }
    }

    fun toggleGymSuperset(exerciseIndex: Int) = liveGymController.toggleSupersetWithPrevious(exerciseIndex)

    fun startEmptyStrengthSession() = liveGymController.startEmpty()
    fun toggleGymPause() = liveGymController.togglePause()
    fun selectGymExercise(index: Int) = liveGymController.selectExercise(index)

    fun addGymExercise(exercise: ExerciseDef) {
        viewModelScope.launch {
            val history = gymRepo.observeGymSessions().first()
            liveGymController.addExercise(exercise, history)
        }
    }

    fun swapGymExercise(index: Int, replacement: ExerciseDef) {
        viewModelScope.launch {
            val history = gymRepo.observeGymSessions().first()
            liveGymController.swapExercise(index, replacement, history)
        }
    }

    fun removeGymExercise(index: Int) = liveGymController.removeExercise(index)
    fun addGymSet(exerciseIndex: Int) = liveGymController.addSet(exerciseIndex)
    fun removeGymSet(exerciseIndex: Int, setIndex: Int) = liveGymController.removeSet(exerciseIndex, setIndex)
    fun updateGymSet(
        exerciseIndex: Int,
        setIndex: Int,
        reps: Int?,
        weightKg: Double?,
        type: SetType?,
        rpe: Float?,
        clearRpe: Boolean
    ) = liveGymController.updateSet(exerciseIndex, setIndex, reps, weightKg, type, rpe, clearRpe)

    fun toggleGymSetComplete(exerciseIndex: Int, setIndex: Int, priorBest1RmKg: Double?) =
        liveGymController.toggleSetCompleted(exerciseIndex, setIndex, priorBest1RmKg)

    fun adjustGymRest(deltaSeconds: Int) = liveGymController.adjustRest(deltaSeconds)
    fun setGymRestPreset(seconds: Int) = liveGymController.startRestTimer(seconds)
    fun skipGymRest() = liveGymController.skipRest()

    fun finishGymSession(notes: String) {
        viewModelScope.launch {
            val saved = liveGymController.finishSession(notes)
            if (saved != null) {
                refreshRecordCount()
                val prSuffix = if (saved.prCount > 0) " (${saved.prCount} PR)" else ""
                showToast("Saved ${saved.title}$prSuffix", ToastTone.SUCCESS)
            }
        }
    }

    fun discardGymSession() {
        liveGymController.discardSession()
        showToast("Session discarded", ToastTone.INFO)
    }

    fun toggleExerciseFavourite(exerciseId: String, favourite: Boolean) {
        viewModelScope.launch { gymRepo.setExerciseFavourite(exerciseId, favourite) }
    }

    fun addCustomExercise(name: String, primary: MuscleGroup, equipment: EquipmentType, cue: String) {
        viewModelScope.launch {
            gymRepo.upsertCustomExercise(
                ExerciseDef(
                    id = "custom-${System.currentTimeMillis()}",
                    name = name,
                    primaryMuscle = primary,
                    equipment = equipment,
                    cue = cue,
                    isCustom = true
                )
            )
            showToast("Added $name", ToastTone.SUCCESS)
        }
    }

    fun saveRoutine(routine: RoutineDef) {
        viewModelScope.launch {
            gymRepo.upsertRoutine(routine)
            showToast("Saved ${routine.name}", ToastTone.SUCCESS)
        }
    }

    fun deleteRoutine(routineId: String) {
        viewModelScope.launch {
            gymRepo.deleteRoutine(routineId)
            showToast("Routine deleted", ToastTone.INFO)
        }
    }

    fun deleteGymSession(workoutId: String) {
        viewModelScope.launch {
            gymRepo.deleteGymSession(workoutId)
            refreshRecordCount()
            QoreWidgetProvider.refreshAll(appContext)
            showToast("Session deleted", ToastTone.INFO)
        }
    }

    fun setWeeklyPlanDay(day: DayOfWeek, routineId: String?) {
        viewModelScope.launch { gymRepo.setWeeklyPlanDay(day, routineId) }
    }

    private fun refreshRecordCount() {
        viewModelScope.launch { _recordCount.value = healthRepo.getRecordCount() }
    }

    private data class HealthBundle(
        val activities: List<ActivityRecord>,
        val workouts: List<WorkoutSession>,
        val vitals: List<VitalsSummary>,
        val sleep: List<SleepSession>,
        val hrSamples: List<HeartRateSample>,
        val todayHrSamples: List<HeartRateSample>
    )

    private data class PrefsBundle(
        val themeMode: ThemeMode,
        val goals: UserGoals,
        val pairedDevice: PairedDeviceInfo?,
        val bgSync: Boolean
    )

    private data class BleBundle(
        val connectionState: BleConnectionState,
        val scanResults: List<BleScanResult>,
        val connectedDevice: BleScanResult?,
        val gattCapture: RawGattCapture?,
        val error: BleError?
    )

    private data class ControlsBundle(
        val todayDate: LocalDate,
        val selectedDate: LocalDate,
        val activityRange: TimeRange,
        val heartRange: TimeRange,
        val sleepRange: TimeRange,
        val recordCount: Int
    )

    private data class MetaBundle(
        val checkpoint: SyncCheckpoint?,
        val packets: List<RawBlePacket>,
        val btEnabled: Boolean,
        val dynamicColor: Boolean,
        val onboardingCompleted: Boolean
    )

    private data class HcMetaBundle(
        val prefs: HealthConnectSyncPrefs,
        val resolvedCalorieMode: CalorieMode,
        val sources: List<HealthConnectSourceSummary>,
        val syncStage: String?,
        val permStatuses: List<HealthConnectMetricPermission>,
        val reminderPrefs: ReminderPrefs
    )

    private data class ExtraUiBundle(
        val meta: MetaBundle,
        val toast: QoreToastMessage?,
        val updateState: AppUpdateState,
        val hcGranted: Boolean,
        val hcAllGranted: Boolean,
        val hcSyncing: Boolean,
        val hcMeta: HcMetaBundle
    )
}
