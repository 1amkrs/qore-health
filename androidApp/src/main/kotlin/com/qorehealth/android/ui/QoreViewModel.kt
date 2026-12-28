package com.qorehealth.android.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qorehealth.android.ble.SmartScaleManager
import com.qorehealth.android.data.AppUpdateChecker
import com.qorehealth.android.data.AppUpdateState
import com.qorehealth.android.data.BatteryHistoryStore
import com.qorehealth.android.data.BackgroundSyncScheduler
import com.qorehealth.android.data.BackupZipHelper
import com.qorehealth.android.data.DeviceBatteryNotifier
import com.qorehealth.android.data.GymExtrasPrefs
import com.qorehealth.android.data.ReminderScheduler
import com.qorehealth.android.ui.components.QoreToastMessage
import com.qorehealth.android.ui.components.ToastTone
import com.qorehealth.android.widget.QoreWidgetProvider
import com.qorehealth.android.workout.ExerciseAssetLoader
import com.qorehealth.android.workout.LiveGymController
import com.qorehealth.android.workout.LiveWorkoutController
import com.qorehealth.core.data.SqlDelightGymExtrasRepository
import com.qorehealth.core.data.SqlDelightGymRepository
import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.AwardBadge
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.model.CircuitDef
import com.qorehealth.core.domain.model.CustomPlace
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.EffortScale
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseNoteMedia
import com.qorehealth.core.domain.model.FullBackupBundle
import com.qorehealth.core.domain.model.GymPassEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.JournalEntry
import com.qorehealth.core.domain.model.MealSlot
import com.qorehealth.core.domain.model.NutritionFoodLog
import com.qorehealth.core.domain.model.ProgramTemplate
import com.qorehealth.core.domain.model.ProgressPhotoEntry
import com.qorehealth.core.domain.model.RecoverySessionRecord
import com.qorehealth.core.domain.model.SupplementDef
import com.qorehealth.core.domain.usecase.GymAwardsEngine
import com.qorehealth.core.domain.usecase.GymBackupAndImport
import com.qorehealth.core.domain.usecase.GymProgramsCatalog
import com.qorehealth.core.domain.model.HealthInsight
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.HourlySteps
import com.qorehealth.core.domain.model.LiveGymSessionState
import com.qorehealth.core.domain.model.LiveWorkoutPhase
import com.qorehealth.core.domain.model.LiveWorkoutState
import com.qorehealth.core.domain.model.WorkoutLiveHeartRate
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.PairedDeviceInfo
import com.qorehealth.core.domain.model.ReminderPrefs
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SleepStageSegment
import com.qorehealth.core.domain.model.SleepStageType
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
import com.qorehealth.core.domain.usecase.BodyTrainingGoal
import com.qorehealth.core.domain.usecase.GymMath
import kotlinx.datetime.DayOfWeek
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.domain.usecase.BatteryEstimate
import com.qorehealth.core.domain.usecase.BatteryEstimator
import com.qorehealth.core.domain.usecase.BatterySample
import com.qorehealth.core.domain.usecase.GenerateHealthInsightsUseCase
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.flow.map
import com.qorehealth.core.protocol.BleConnectionState
import com.qorehealth.core.protocol.BleDeviceTransport
import com.qorehealth.core.protocol.BleError
import com.qorehealth.core.protocol.BleScanResult
import com.qorehealth.core.protocol.LiveFitnessTelemetry
import com.qorehealth.core.protocol.LiveSensorStatus
import com.qorehealth.core.protocol.ProtocolVerificationStatus
import com.qorehealth.core.protocol.QoreBatteryReading
import com.qorehealth.core.protocol.QoreProtocolDecoder
import com.qorehealth.core.protocol.QoreSleepStageKind
import com.qorehealth.core.protocol.RawBlePacket
import com.qorehealth.core.protocol.RawGattCapture
import com.qorehealth.core.protocol.RealTimeReadingType
import com.qorehealth.core.protocol.SleepSyncStatus
import com.qorehealth.core.protocol.SmartScaleState
import com.qorehealth.core.protocol.WearableCapability
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toInstant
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
    val batteryIsCharging: Boolean = false,
    val batteryEstimateLabel: String? = null,
    val batteryEstimate: BatteryEstimate = BatteryEstimate.Unknown,
    val bleConnectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val bleScanResults: List<BleScanResult> = emptyList(),
    val bleConnectedDevice: BleScanResult? = null,
    val latestGattCapture: RawGattCapture? = null,
    val rawPackets: List<RawBlePacket> = emptyList(),
    val bleError: BleError? = null,
    val isBluetoothEnabled: Boolean = false,
    val bleCapabilities: Set<WearableCapability> = emptySet(),
    val bleProtocolName: String? = null,
    val liveTelemetry: LiveFitnessTelemetry = LiveFitnessTelemetry(),
    val protocolStatus: ProtocolVerificationStatus = ProtocolVerificationStatus.NOT_VERIFIED,
    val reminderPrefs: ReminderPrefs = ReminderPrefs(),
    val stepStreakDays: Int = 0,
    val sleepStreakDays: Int = 0,
    val personalBestSteps: Int = 0,
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val appRepoUrl: String = "https://github.com/1amkrs/qore-health",
    val sleepSyncNote: String? = null,
    val recordCount: Int = 0,
    val toast: QoreToastMessage? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class QoreViewModel(
    private val appContext: Context,
    private val healthRepo: HealthRepository,
    private val gymRepo: SqlDelightGymRepository,
    private val gymExtrasRepo: SqlDelightGymExtrasRepository,
    private val gymExtrasPrefs: GymExtrasPrefs,
    private val prefsRepo: AppPreferencesRepository,
    private val bleTransport: BleDeviceTransport,
    private val smartScaleManager: SmartScaleManager,
    private val protocolDecoder: QoreProtocolDecoder,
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

    val customPlaces: StateFlow<List<CustomPlace>> = gymExtrasRepo.observePlaces()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val exerciseNoteMedia: StateFlow<Map<String, ExerciseNoteMedia>> = gymExtrasRepo.observeNoteMediaMap()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyMap())

    val circuits: StateFlow<List<CircuitDef>> = gymExtrasRepo.observeCircuits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val recoverySessions: StateFlow<List<RecoverySessionRecord>> = gymExtrasRepo.observeRecoverySessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val bodyMeasures: StateFlow<List<BodyMeasureEntry>> = gymExtrasRepo.observeBodyMeasures()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val progressPhotos: StateFlow<List<ProgressPhotoEntry>> = gymExtrasRepo.observeProgressPhotos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val journalEntries: StateFlow<List<JournalEntry>> = gymExtrasRepo.observeJournalEntries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val gymPasses: StateFlow<List<GymPassEntry>> = gymExtrasRepo.observeGymPasses()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val supplements: StateFlow<List<SupplementDef>> = gymExtrasRepo.observeSupplements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val effortScale: StateFlow<EffortScale> = gymExtrasPrefs.effortScale
    val deloadPercent: StateFlow<Int> = gymExtrasPrefs.deloadPercent
    val voiceCoachEnabled: StateFlow<Boolean> = gymExtrasPrefs.voiceCoachEnabled
    val restSoundUri: StateFlow<String?> = gymExtrasPrefs.restSoundUri
    val activePlaceId: StateFlow<String?> = gymExtrasPrefs.activePlaceId
    val nutritionEnabled: StateFlow<Boolean> = gymExtrasPrefs.nutritionEnabled
    val fastingStartMs: StateFlow<Long?> = gymExtrasPrefs.fastingStartMs
    val autoVitalsEnabled: StateFlow<Boolean> = gymExtrasPrefs.autoVitalsEnabled
    val calcHeightCm: StateFlow<Int> = gymExtrasPrefs.calcHeightCm
    val calcAge: StateFlow<Int> = gymExtrasPrefs.calcAge
    val calcIsMale: StateFlow<Boolean> = gymExtrasPrefs.calcIsMale
    val targetWeightKg: StateFlow<Double?> = gymExtrasPrefs.targetWeightKg
    val trainingGoalOverride: StateFlow<BodyTrainingGoal?> = gymExtrasPrefs.trainingGoalOverride
    val autoWeighInEnabled: StateFlow<Boolean> = gymExtrasPrefs.autoWeighInEnabled
    val lastScaleAddress: StateFlow<String?> = gymExtrasPrefs.lastScaleAddress
    val liveSensorStatus: StateFlow<LiveSensorStatus> = bleTransport.liveSensorStatus
    val smartScaleState: StateFlow<SmartScaleState> = smartScaleManager.state
    private val _workoutLiveHr = MutableStateFlow(WorkoutLiveHeartRate())
    val workoutLiveHr: StateFlow<WorkoutLiveHeartRate> = _workoutLiveHr.asStateFlow()
    private val workoutHrSamples = mutableListOf<Int>()
    private var workoutHrJob: Job? = null
    private var workoutSessionWasActive = false
    private var workoutStartedLiveCheck = false
    private var lastPersistedHrEpochMs: Long = 0L
    private var lastPersistedSpo2EpochMs: Long = 0L
    private var lastSavedScaleWeightEpochMs: Long = 0L
    private var lastAutoVitalsCheckEpochMs: Long = gymExtrasPrefs.getLastAutoVitalsCheckEpochMs()
    private var autoVitalsInFlight: Boolean = false

    private val _todayDate = MutableStateFlow(
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    )

    val todayFoodLogs: StateFlow<List<NutritionFoodLog>> = _todayDate.flatMapLatest { date ->
        gymExtrasRepo.observeFoodLogs(date.toString())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val todayWaterMl: StateFlow<Int> = _todayDate.flatMapLatest { date ->
        gymExtrasRepo.observeWaterMl(date.toString())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), 0)
    private val _selectedDate = MutableStateFlow(_todayDate.value)
    private val _activityRange = MutableStateFlow(TimeRange.DAY)
    private val _heartRange = MutableStateFlow(TimeRange.DAY)
    private val _sleepRange = MutableStateFlow(TimeRange.DAY)
    private val _recordCount = MutableStateFlow(0)
    private val _pendingCelebrationMedals = MutableStateFlow<List<AwardBadge>>(emptyList())
    val pendingCelebrationMedals: StateFlow<List<AwardBadge>> = _pendingCelebrationMedals.asStateFlow()
    private val _lowBatteryPrompt = MutableStateFlow<LowBatteryPrompt?>(null)
    val lowBatteryPrompt: StateFlow<LowBatteryPrompt?> = _lowBatteryPrompt.asStateFlow()
    private val _toast = MutableStateFlow<QoreToastMessage?>(null)
    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    private val tutorialPrefs = appContext.getSharedPreferences("qore_tutorial_hints", Context.MODE_PRIVATE)
    private val batteryAlertPrefs = appContext.getSharedPreferences("qore_low_battery", Context.MODE_PRIVATE)
    private val batteryHistoryStore = BatteryHistoryStore(appContext)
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
        combine(
            bleTransport.lastError,
            combine(bleTransport.sleepSyncStatus, bleTransport.batteryReading) { sleep, batt -> sleep to batt },
            combine(
                bleTransport.activeCapabilities,
                bleTransport.activeProtocolName,
                bleTransport.liveTelemetry
            ) { caps, protoName, telemetry -> Triple(caps, protoName, telemetry) }
        ) { err, (sleep, batt), proto -> BleExtra(err, sleep, batt, proto.first, proto.second, proto.third) }
    ) { state, results, connected, gatt, extra ->
        BleBundle(
            state, results, connected, gatt,
            extra.error, extra.sleepStatus, extra.battery,
            extra.capabilities, extra.protocolName, extra.telemetry
        )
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

    val uiState: StateFlow<QoreUiState> = combine(
        healthDataFlow,
        prefsFlow,
        bleFlow,
        controlsFlow,
        combine(
            metaFlow,
            _toast,
            _updateState,
            prefsRepo.reminderPrefs
        ) { meta, toast, upd, remPrefs ->
            ExtraUiBundle(meta, toast, upd, remPrefs)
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
            enrichPairedDeviceFromGatt(dev, ble.gattCapture, ble.batteryReading)
        }
        val batteryEst = enrichedDevice?.let { dev ->
            val pct = dev.batteryPercent
            val charging = ble.batteryReading?.isCharging == true
            val nowMs = System.currentTimeMillis()
            val stored = batteryHistoryStore.load(dev.address)
            val samples = if (pct != null && (stored.isEmpty() || stored.last().percent != pct || stored.last().isCharging != charging)) {
                stored + BatterySample(nowMs, pct, charging)
            } else {
                stored
            }
            BatteryEstimator.estimate(samples, pct, charging, nowMs)
        } ?: BatteryEstimate.Unknown
        val batteryEstLabel = when (batteryEst) {
            is BatteryEstimate.Remaining -> batteryEst.label
            BatteryEstimate.Charging -> "Charging"
            is BatteryEstimate.Estimating -> "Learning usage"
            BatteryEstimate.Unknown -> null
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
            batteryIsCharging = ble.batteryReading?.isCharging == true,
            batteryEstimateLabel = batteryEstLabel,
            batteryEstimate = batteryEst,
            bleConnectionState = ble.connectionState,
            bleScanResults = ble.scanResults,
            bleConnectedDevice = ble.connectedDevice,
            latestGattCapture = ble.gattCapture,
            rawPackets = extra.packets,
            bleError = ble.error,
            isBluetoothEnabled = extra.btEnabled,
            bleCapabilities = ble.capabilities,
            bleProtocolName = ble.protocolName,
            liveTelemetry = ble.telemetry,
            protocolStatus = protocolDecoder.status,
            reminderPrefs = ex.reminderPrefs,
            stepStreakDays = HealthMath.currentStepStreak(data.activities, prefs.goals.dailySteps, todayDate),
            sleepStreakDays = HealthMath.currentSleepStreak(data.sleep, prefs.goals.dailySleepMinutes, todayDate),
            personalBestSteps = HealthMath.personalBestSteps(data.activities),
            updateState = ex.updateState,
            appRepoUrl = updateChecker.repoHtmlUrl,
            sleepSyncNote = ble.sleepSyncStatus.statusMessage,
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
            goals = prefsRepo.currentUserGoals
        )
    )

    init {
        viewModelScope.launch {
            healthRepo.deleteDemoFixtures()
            healthRepo.deleteHealthConnectData()
            prefsRepo.setDemoModeEnabled(false)
            gymRepo.ensureStarterRoutinesSeeded()
            gymExtrasRepo.ensureStarterCircuitsSeeded()
            gymRepo.setBundledLibrary(ExerciseAssetLoader.loadBundledExercises(appContext))
            seedAwardsBaselineIfNeeded()
            refreshRecordCount()
            BackgroundSyncScheduler.applyEnabled(appContext, prefsRepo.backgroundSyncEnabled.first())
        }
        observeLiveSensorReadings()
        observeLiveTelemetry()
        observeSyncedActivitySlots()
        observeSyncedVitals()
        observeSleepSyncStatus()
        observeBatteryAlerts()
        smartScaleManager.onScaleConnected = { address, _ ->
            gymExtrasPrefs.setLastScaleAddress(address)
        }
        observeSmartScaleReadings()
        syncSmartScaleAutoListen()
        observeWorkoutHeartRateLifecycle()
        startAutoVitalsLoop()
        maybeAutoReconnectPairedDevice()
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
        maybeAutoReconnectPairedDevice()
        syncSmartScaleAutoListen()
        maybeRunScheduledAutoVitals()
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
        viewModelScope.launch {
            prefsRepo.setBackgroundSyncEnabled(enabled)
            BackgroundSyncScheduler.applyEnabled(appContext, enabled)
            showToast(if (enabled) "Auto sync on (every 30 min)" else "Auto sync off", ToastTone.INFO)
        }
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
            showToast("Added ${FormatUtils.steps(stepsToAdd)} ${if (stepsToAdd == 1) "step" else "steps"}", ToastTone.SUCCESS)
        }
    }

    fun startBleScan() = bleTransport.startScan()
    fun stopBleScan() = bleTransport.stopScan()
    private fun currentScaleProfile(): SmartScaleManager.ScaleProfile {
        val latestWeight = bodyMeasures.value
            .filter { it.key == BodyMeasureKey.WEIGHT }
            .maxByOrNull { it.dateEpochMs }?.value ?: 70.0
        return SmartScaleManager.ScaleProfile(
            heightCm = calcHeightCm.value,
            ageYears = calcAge.value,
            isMale = calcIsMale.value,
            initialWeightKg = latestWeight,
            targetWeightKg = targetWeightKg.value ?: latestWeight
        )
    }

    private fun syncSmartScaleAutoListen() {
        smartScaleManager.configureAutoListen(
            enabled = autoWeighInEnabled.value,
            knownAddress = lastScaleAddress.value,
            provider = ::currentScaleProfile
        )
    }

    fun setAutoWeighInEnabled(enabled: Boolean) {
        gymExtrasPrefs.setAutoWeighInEnabled(enabled)
        syncSmartScaleAutoListen()
        showToast(if (enabled) "Auto weigh-in on" else "Auto weigh-in off", ToastTone.INFO)
    }

    fun startScaleWeighIn() {
        val p = currentScaleProfile()
        smartScaleManager.startWeighIn(
            heightCm = p.heightCm,
            ageYears = p.ageYears,
            isMale = p.isMale,
            initialWeightKg = p.initialWeightKg,
            targetWeightKg = p.targetWeightKg
        )
    }
    fun stopScaleWeighIn() = smartScaleManager.stopWeighIn()

    private fun observeSmartScaleReadings() {
        viewModelScope.launch {
            var lastSavedImpedanceEpochMs = 0L
            smartScaleManager.state.collect { st ->
                val reading = st.latestReading ?: return@collect
                if (!reading.isStabilized) return@collect

                val imp = reading.impedanceOhm
                if (imp != null && reading.timestampEpochMs > lastSavedImpedanceEpochMs) {
                    lastSavedImpedanceEpochMs = reading.timestampEpochMs
                    val report = com.qorehealth.core.domain.usecase.BodyCompositionMath.calculate(
                        com.qorehealth.core.domain.usecase.BodyCompositionInput(
                            weightKg = reading.weightKg,
                            heightCm = calcHeightCm.value.toDouble(),
                            ageYears = calcAge.value,
                            isMale = calcIsMale.value,
                            impedanceOhm = imp
                        )
                    )
                    gymExtrasRepo.upsertBodyMeasure(
                        BodyMeasureEntry(
                            id = "scale-weight-${reading.timestampEpochMs}",
                            dateEpochMs = reading.timestampEpochMs,
                            key = BodyMeasureKey.WEIGHT,
                            value = reading.weightKg,
                            note = "${reading.sourceProtocol} · $imp Ω"
                        )
                    )
                    if (report != null) {
                        gymExtrasRepo.upsertBodyMeasure(
                            BodyMeasureEntry(
                                id = "scale-bf-${reading.timestampEpochMs}",
                                dateEpochMs = reading.timestampEpochMs,
                                key = BodyMeasureKey.BODY_FAT,
                                value = report.bodyFatPercent,
                                note = "BIA from $imp Ω"
                            )
                        )
                    }
                    lastSavedScaleWeightEpochMs = reading.timestampEpochMs
                    val savedMsg = "Saved ${"%.2f".format(java.util.Locale.US, reading.weightKg)} kg · Full scan"
                    showToast(savedMsg, ToastTone.SUCCESS)
                    notifyScaleSaveIfBackground(savedMsg)
                    checkNewlyUnlockedAwards()
                    return@collect
                }

                if (reading.timestampEpochMs <= lastSavedScaleWeightEpochMs) return@collect
                // Deduplicate rapid repeated locked frames from the same weigh-in window.
                if (reading.timestampEpochMs - lastSavedScaleWeightEpochMs < 8_000L) return@collect
                lastSavedScaleWeightEpochMs = reading.timestampEpochMs
                gymExtrasRepo.upsertBodyMeasure(
                    BodyMeasureEntry(
                        id = "scale-weight-${reading.timestampEpochMs}",
                        dateEpochMs = reading.timestampEpochMs,
                        key = BodyMeasureKey.WEIGHT,
                        value = reading.weightKg,
                        note = reading.sourceProtocol
                    )
                )
                val savedMsg = "Weigh-in saved: ${"%.2f".format(java.util.Locale.US, reading.weightKg)} kg"
                showToast(savedMsg, ToastTone.SUCCESS)
                notifyScaleSaveIfBackground(savedMsg)
                checkNewlyUnlockedAwards()
            }
        }
    }

    private fun notifyScaleSaveIfBackground(message: String) {
        runCatching {
            val info = android.app.ActivityManager.RunningAppProcessInfo()
            android.app.ActivityManager.getMyMemoryState(info)
            if (info.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                androidx.core.content.ContextCompat.checkSelfPermission(
                    appContext,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) return
            val nm = appContext.getSystemService(android.app.NotificationManager::class.java) ?: return
            val chId = "qore_scale_saves"
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O &&
                nm.getNotificationChannel(chId) == null
            ) {
                nm.createNotificationChannel(
                    android.app.NotificationChannel(
                        chId,
                        "Smart scale weigh-ins",
                        android.app.NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
            val n = androidx.core.app.NotificationCompat.Builder(appContext, chId)
                .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
                .setContentTitle("Body composition updated")
                .setContentText(message)
                .setAutoCancel(true)
                .build()
            nm.notify(8810, n)
        }
    }
    fun refreshBluetoothState() = bleTransport.refreshBluetoothState()
    fun clearBleError() = bleTransport.clearError()

    @Volatile
    private var manualDisconnectActive = false

    fun connectDevice(result: BleScanResult) {
        manualDisconnectActive = false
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

    fun reconnectPairedDevice() {
        val paired = uiState.value.pairedDevice ?: return
        manualDisconnectActive = false
        bleTransport.connect(
            BleScanResult(
                address = paired.address,
                name = paired.name,
                rssi = 0,
                lastSeenEpochMs = System.currentTimeMillis(),
                isConnectable = true
            )
        )
    }

    private fun maybeAutoReconnectPairedDevice() {
        if (manualDisconnectActive) return
        if (!bleTransport.isBluetoothEnabled.value) return
        if (bleTransport.connectionState.value != BleConnectionState.DISCONNECTED) return
        val hasConnect = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            androidx.core.content.ContextCompat.checkSelfPermission(
                appContext,
                android.Manifest.permission.BLUETOOTH_CONNECT
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (!hasConnect) return
        viewModelScope.launch {
            if (!prefsRepo.backgroundSyncEnabled.first()) return@launch
            val paired = prefsRepo.pairedDevice.first() ?: return@launch
            if (manualDisconnectActive || !bleTransport.isBluetoothEnabled.value) return@launch
            if (bleTransport.connectionState.value != BleConnectionState.DISCONNECTED) return@launch
            bleTransport.connect(
                BleScanResult(
                    address = paired.address,
                    name = paired.name,
                    rssi = 0,
                    lastSeenEpochMs = System.currentTimeMillis(),
                    isConnectable = true
                )
            )
        }
    }

    fun disconnectDevice() {
        manualDisconnectActive = true
        bleTransport.disconnect()
    }

    fun unpairDevice() {
        val oldAddr = uiState.value.pairedDevice?.address ?: bleTransport.connectedDevice.value?.address
        manualDisconnectActive = true
        bleTransport.disconnect()
        bleTransport.clearSyncedCaches()
        bleTransport.clearError()
        lastPersistedActivitySig = null
        lastPersistedVitalsRevision = 0L
        lastSeenSleepRevision = 0L
        if (oldAddr != null) {
            batteryAlertPrefs.edit().remove("tier_$oldAddr").apply()
        }
        _lowBatteryPrompt.value = null
        DeviceBatteryNotifier.cancel(appContext)
        BackgroundSyncScheduler.cancel(appContext)
        viewModelScope.launch {
            prefsRepo.setPairedDevice(null)
            showToast("Device removed", ToastTone.INFO)
        }
    }

    fun dismissLowBatteryPrompt() {
        _lowBatteryPrompt.value = null
    }

    private fun observeBatteryAlerts() {
        viewModelScope.launch {
            bleTransport.batteryReading.collect { reading ->
                if (reading == null) return@collect
                QoreWidgetProvider.refreshAll(appContext)
                val addr = bleTransport.connectedDevice.value?.address
                    ?: prefsRepo.pairedDevice.first()?.address
                    ?: return@collect
                batteryHistoryStore.record(
                    addr,
                    BatterySample(
                        timestampEpochMs = System.currentTimeMillis(),
                        percent = reading.percent,
                        isCharging = reading.isCharging
                    )
                )
                val key = "tier_$addr"
                if (reading.isCharging || reading.percent >= BATTERY_RECOVERY_RESET_PERCENT) {
                    if (batteryAlertPrefs.getInt(key, 0) != 0) {
                        batteryAlertPrefs.edit().remove(key).apply()
                    }
                    _lowBatteryPrompt.value = null
                    DeviceBatteryNotifier.cancel(appContext)
                    return@collect
                }
                if (reading.percent > LOW_BATTERY_PERCENT) return@collect
                val nextTier = if (reading.percent <= CRITICAL_BATTERY_PERCENT) CRITICAL_BATTERY_PERCENT else LOW_BATTERY_PERCENT
                val prevTier = batteryAlertPrefs.getInt(key, 0)
                if (prevTier == 0 || (nextTier == CRITICAL_BATTERY_PERCENT && prevTier > CRITICAL_BATTERY_PERCENT)) {
                    batteryAlertPrefs.edit().putInt(key, nextTier).apply()
                    val deviceName = bleTransport.connectedDevice.value?.name
                        ?: prefsRepo.pairedDevice.first()?.name
                        ?: "Your device"
                    val isCritical = nextTier == CRITICAL_BATTERY_PERCENT
                    _lowBatteryPrompt.value = LowBatteryPrompt(
                        deviceName = deviceName,
                        percent = reading.percent,
                        isCritical = isCritical
                    )
                    DeviceBatteryNotifier.notifyLowBattery(
                        context = appContext,
                        deviceName = deviceName,
                        percent = reading.percent,
                        isCritical = isCritical
                    )
                }
            }
        }
    }

    fun readStandardDeviceInfo() {
        bleTransport.readStandardInfoIfPresent()
        showToast("Syncing band data…", ToastTone.INFO)
    }

    fun startManualHeartRateCheck() {
        if (bleTransport.connectionState.value != BleConnectionState.CONNECTED) {
            showToast("Connect your band first.", ToastTone.ERROR)
            return
        }
        bleTransport.startLiveCheck(RealTimeReadingType.HEART_RATE)
    }

    fun startManualSpo2Check() {
        if (bleTransport.connectionState.value != BleConnectionState.CONNECTED) {
            showToast("Connect your band first.", ToastTone.ERROR)
            return
        }
        bleTransport.startLiveCheck(RealTimeReadingType.SPO2)
    }

    fun stopManualVitalCheck() {
        bleTransport.stopLiveCheck()
    }

    fun setAutoVitalsEnabled(enabled: Boolean) {
        gymExtrasPrefs.setAutoVitalsEnabled(enabled)
        if (enabled && lastAutoVitalsCheckEpochMs == 0L) {
            recordAutoVitalsCheckTimestamp(System.currentTimeMillis())
        }
    }

    private fun recordAutoVitalsCheckTimestamp(epochMs: Long) {
        lastAutoVitalsCheckEpochMs = epochMs
        gymExtrasPrefs.setLastAutoVitalsCheckEpochMs(epochMs)
    }

    private var lastPersistedActivitySig: String? = null
    private var lastPersistedVitalsRevision: Long = 0L
    private var lastSeenSleepRevision: Long = 0L

    private fun observeSyncedVitals() {
        viewModelScope.launch {
            bleTransport.syncedVitals.collect { synced ->
                val ts = synced.updatedAtEpochMs ?: return@collect
                if (synced.revision <= lastPersistedVitalsRevision) return@collect
                lastPersistedVitalsRevision = synced.revision

                val tz = TimeZone.currentSystemDefault()
                var anyUpdated = false
                for ((dateIso, dayVitals) in synced.byDateIso) {
                    if (dayVitals.isEmpty) continue
                    val targetDate = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: continue
                    if (dayVitals.hrSamplesByMinuteSlot.isNotEmpty()) {
                        val samples = dayVitals.hrSamplesByMinuteSlot.map { (slot, bpm) ->
                            val totalMin = slot * 5
                            val localDt = LocalDateTime(
                                year = targetDate.year,
                                monthNumber = targetDate.monthNumber,
                                dayOfMonth = targetDate.dayOfMonth,
                                hour = (totalMin / 60).coerceIn(0, 23),
                                minute = (totalMin % 60).coerceIn(0, 59)
                            )
                            val epochMs = localDt.toInstant(tz).toEpochMilliseconds()
                            HeartRateSample(
                                id = "ble-hr-log-$targetDate-$slot",
                                timestampEpochMs = epochMs,
                                timeZoneId = tz.id,
                                bpm = bpm,
                                source = DataSource.DEVICE_BLE
                            )
                        }
                        healthRepo.replaceBleHeartRateLogSamples(targetDate, samples)
                    }

                    val daySamples = healthRepo.observeHeartRateSamples(targetDate, includeDemo = false).first()
                    val existing = healthRepo.observeVitalsForDate(targetDate, includeDemo = false).first()
                    val sleepSession = healthRepo.observeSleepForDate(targetDate, includeDemo = false).first()
                    val avgHr = daySamples.map { it.bpm }.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
                        ?: existing?.avgHeartRateBpm
                    val restingHr = HealthMath.estimateRestingHeartRate(daySamples, sleepSession)
                        ?: existing?.restingHeartRateBpm
                    val minHr = daySamples.minOfOrNull { it.bpm } ?: existing?.minHeartRateBpm
                    val maxHr = daySamples.maxOfOrNull { it.bpm } ?: existing?.maxHeartRateBpm
                    val avgHrv = dayVitals.hrvByHalfHourSlot.values.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
                        ?: existing?.hrvMs
                    val latestStress = dayVitals.stressByHalfHourSlot.maxByOrNull { it.key }?.value
                        ?: existing?.stressScore
                    val avgSpo2 = dayVitals.spo2ValuesPercent.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
                        ?: existing?.spo2Percent

                    if (avgHr != null || restingHr != null || avgHrv != null || latestStress != null || avgSpo2 != null) {
                        healthRepo.upsertVitals(
                            VitalsSummary(
                                id = existing?.id ?: "ble-vitals-$targetDate",
                                timestampEpochMs = ts,
                                timeZoneId = tz.id,
                                date = targetDate,
                                avgHeartRateBpm = avgHr,
                                restingHeartRateBpm = restingHr,
                                minHeartRateBpm = minHr,
                                maxHeartRateBpm = maxHr,
                                hrvMs = avgHrv,
                                spo2Percent = avgSpo2,
                                stressScore = latestStress,
                                source = DataSource.DEVICE_BLE
                            )
                        )
                        anyUpdated = true
                    }
                }
                if (anyUpdated) {
                    refreshRecordCount()
                    QoreWidgetProvider.refreshAll(appContext)
                }
            }
        }
    }

    private var lastPersistedTelemetryHrEpochMs: Long = 0L
    private var lastPersistedTelemetrySpo2EpochMs: Long = 0L
    private var lastWorkoutTelemetryHrEpochMs: Long = 0L

    private fun observeLiveTelemetry() {
        viewModelScope.launch {
            bleTransport.liveTelemetry.collect { telemetry ->
                val tz = TimeZone.currentSystemDefault()
                val deviceAddr = bleTransport.connectedDevice.value?.address ?: return@collect
                val hrTs = telemetry.lastHrEpochMs
                val hrBpm = telemetry.lastHrBpm
                if (hrTs != null && hrBpm != null && hrTs > lastWorkoutTelemetryHrEpochMs) {
                    lastWorkoutTelemetryHrEpochMs = hrTs
                    if (isWorkoutHrStreamingActive()) {
                        appendWorkoutHrSample(hrBpm, hrTs)
                    }
                }
                if (hrTs != null && hrBpm != null && hrTs - lastPersistedTelemetryHrEpochMs >= TELEMETRY_PERSIST_INTERVAL_MS) {
                    lastPersistedTelemetryHrEpochMs = hrTs
                    val today = Clock.System.now().toLocalDateTime(tz).date
                    healthRepo.upsertHeartRateSamples(
                        listOf(
                            HeartRateSample(
                                id = "ble-hr-$hrTs",
                                timestampEpochMs = hrTs,
                                timeZoneId = tz.id,
                                bpm = hrBpm,
                                source = DataSource.DEVICE_BLE
                            )
                        )
                    )
                    val todaySamples = healthRepo.observeHeartRateSamples(today, includeDemo = false).first()
                    val existing = healthRepo.observeVitalsForDate(today, includeDemo = false).first()
                    val avg = todaySamples.map { it.bpm }.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: hrBpm
                    val min = todaySamples.minOfOrNull { it.bpm } ?: hrBpm
                    val max = todaySamples.maxOfOrNull { it.bpm } ?: hrBpm
                    healthRepo.upsertVitals(
                        VitalsSummary(
                            id = existing?.id ?: "ble-vitals-$today",
                            timestampEpochMs = hrTs,
                            timeZoneId = tz.id,
                            date = today,
                            avgHeartRateBpm = avg,
                            restingHeartRateBpm = existing?.restingHeartRateBpm,
                            minHeartRateBpm = min,
                            maxHeartRateBpm = max,
                            hrvMs = telemetry.lastHrvRmssdMs ?: existing?.hrvMs,
                            spo2Percent = existing?.spo2Percent,
                            stressScore = existing?.stressScore,
                            source = DataSource.DEVICE_BLE
                        )
                    )
                    healthRepo.saveSyncCheckpoint(
                        SyncCheckpoint(
                            deviceAddress = deviceAddr,
                            lastSyncEpochMs = hrTs,
                            lastSyncTimeZoneId = tz.id,
                            recordsSynced = 1,
                            statusMessage = "Live heart rate $hrBpm bpm"
                        )
                    )
                }

                val spTs = telemetry.lastSpo2EpochMs
                val spVal = telemetry.lastSpo2Percent
                if (spTs != null && spVal != null && spTs - lastPersistedTelemetrySpo2EpochMs >= TELEMETRY_PERSIST_INTERVAL_MS) {
                    lastPersistedTelemetrySpo2EpochMs = spTs
                    val today = Clock.System.now().toLocalDateTime(tz).date
                    val existing = healthRepo.observeVitalsForDate(today, includeDemo = false).first()
                    healthRepo.upsertVitals(
                        VitalsSummary(
                            id = existing?.id ?: "ble-vitals-$today",
                            timestampEpochMs = spTs,
                            timeZoneId = tz.id,
                            date = today,
                            avgHeartRateBpm = existing?.avgHeartRateBpm,
                            restingHeartRateBpm = existing?.restingHeartRateBpm,
                            minHeartRateBpm = existing?.minHeartRateBpm,
                            maxHeartRateBpm = existing?.maxHeartRateBpm,
                            hrvMs = existing?.hrvMs,
                            spo2Percent = spVal,
                            stressScore = existing?.stressScore,
                            source = DataSource.DEVICE_BLE
                        )
                    )
                }
            }
        }
    }

    private fun observeSyncedActivitySlots() {
        viewModelScope.launch {
            bleTransport.syncedActivitySlots.collect { slots ->
                if (slots.isEmpty()) return@collect
                val sig = slots.joinToString("|") { "${it.dedupKey}:${it.steps}:${it.distanceMeters}:${it.caloriesCal}" }
                if (sig == lastPersistedActivitySig) return@collect
                lastPersistedActivitySig = sig

                val tz = TimeZone.currentSystemDefault()
                val now = Clock.System.now().toEpochMilliseconds()
                val deviceAddr = bleTransport.connectedDevice.value?.address ?: "ble-band"
                val byDate = slots.groupBy { slot ->
                    runCatching { LocalDate(slot.year, slot.month, slot.day) }.getOrNull()
                }
                var daysSaved = 0
                for ((date, daySlots) in byDate) {
                    if (date == null) continue
                    val totalSteps = daySlots.sumOf { it.steps }
                    val totalDist = daySlots.sumOf { it.distanceMeters }.toDouble()
                    val totalKcal = (daySlots.sumOf { it.caloriesCal } / 1000.0).roundToInt()
                    val byHour = IntArray(24)
                    daySlots.forEach { slot -> byHour[slot.hour] += slot.steps }
                    val hourly = (0..23).mapNotNull { h -> if (byHour[h] > 0) HourlySteps(h, byHour[h]) else null }
                    val existing = healthRepo.observeActivityForDate(date, includeDemo = false).first()
                        ?.takeIf { it.source == DataSource.DEVICE_BLE }
                    healthRepo.upsertActivity(
                        ActivityRecord(
                            id = existing?.id ?: "ble-act-$date",
                            timestampEpochMs = now,
                            timeZoneId = tz.id,
                            date = date,
                            steps = totalSteps,
                            distanceMeters = totalDist,
                            caloriesKcal = totalKcal,
                            activeMinutes = existing?.activeMinutes ?: 0,
                            hourlyBreakdown = hourly,
                            source = DataSource.DEVICE_BLE
                        )
                    )
                    daysSaved++
                }
                if (daysSaved > 0) {
                    healthRepo.saveSyncCheckpoint(
                        SyncCheckpoint(
                            deviceAddress = deviceAddr,
                            lastSyncEpochMs = now,
                            lastSyncTimeZoneId = tz.id,
                            recordsSynced = slots.size,
                            statusMessage = "Synced $daysSaved ${if (daysSaved == 1) "day" else "days"} of activity"
                        )
                    )
                    refreshRecordCount()
                    QoreWidgetProvider.refreshAll(appContext)
                }
            }
        }
    }

    private fun observeSleepSyncStatus() {
        viewModelScope.launch {
            bleTransport.sleepSyncStatus.collect { status ->
                if (status.lastCheckedEpochMs == null || status.revision <= lastSeenSleepRevision) return@collect
                lastSeenSleepRevision = status.revision

                val zoneId = java.time.ZoneId.systemDefault()
                val tzId = TimeZone.currentSystemDefault().id
                val baseDate = status.syncDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    ?: Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
                var savedCount = 0
                for (night in status.parsedNights) {
                    val nightDate = baseDate.minus(DatePeriod(days = night.daysAgo))
                    val midnightZdt = java.time.LocalDate
                        .of(nightDate.year, nightDate.monthNumber, nightDate.dayOfMonth)
                        .atStartOfDay(zoneId)
                    val startMin = night.sleepStartMin
                    val endMin = if (night.sleepEndMin <= startMin) night.sleepEndMin + 1440 else night.sleepEndMin
                    val startEpochMs = midnightZdt.plusMinutes(startMin.toLong()).toInstant().toEpochMilli()

                    var cursorMs = startEpochMs
                    var deepSum = 0
                    var lightSum = 0
                    var remSum = 0
                    var awakeSum = 0
                    val segments = mutableListOf<SleepStageSegment>()
                    for (block in night.stages) {
                        val stageType = when (block.stage) {
                            QoreSleepStageKind.DEEP -> {
                                deepSum += block.durationMinutes
                                SleepStageType.DEEP
                            }
                            QoreSleepStageKind.LIGHT -> {
                                lightSum += block.durationMinutes
                                SleepStageType.LIGHT
                            }
                            QoreSleepStageKind.REM -> {
                                remSum += block.durationMinutes
                                SleepStageType.REM
                            }
                            QoreSleepStageKind.AWAKE -> {
                                awakeSum += block.durationMinutes
                                SleepStageType.AWAKE
                            }
                        }
                        val segEndMs = cursorMs + block.durationMinutes * 60_000L
                        segments.add(SleepStageSegment(stage = stageType, startEpochMs = cursorMs, endEpochMs = segEndMs))
                        cursorMs = segEndMs
                    }
                    val asleepMinutes = deepSum + lightSum + remSum
                    val totalDurationMinutes = if (asleepMinutes > 0) asleepMinutes else (endMin - startMin).coerceAtLeast(1)
                    val endEpochMs = if (segments.isNotEmpty()) {
                        segments.last().endEpochMs
                    } else {
                        midnightZdt.plusMinutes(endMin.toLong()).toInstant().toEpochMilli()
                    }
                    val savedSleep = SleepSession(
                        id = "ble-sleep-$nightDate",
                        date = nightDate,
                        startEpochMs = startEpochMs,
                        endEpochMs = endEpochMs,
                        timeZoneId = tzId,
                        totalDurationMinutes = totalDurationMinutes,
                        deepMinutes = deepSum.takeIf { it > 0 },
                        lightMinutes = lightSum.takeIf { it > 0 },
                        remMinutes = remSum.takeIf { it > 0 },
                        awakeMinutes = awakeSum.takeIf { it > 0 },
                        sleepScore = null,
                        stages = segments,
                        source = DataSource.DEVICE_BLE
                    )
                    healthRepo.upsertSleep(savedSleep)
                    // Recompute resting HR using the real sleep window once overnight samples are present
                    val dayHr = healthRepo.observeHeartRateSamples(nightDate, includeDemo = false).first()
                    val rhr = HealthMath.estimateRestingHeartRate(dayHr, savedSleep)
                    val existingVitals = healthRepo.observeVitalsForDate(nightDate, includeDemo = false).first()
                    if (rhr != null && existingVitals != null) {
                        healthRepo.upsertVitals(existingVitals.copy(restingHeartRateBpm = rhr))
                    }
                    savedCount++
                }
                val coveredDates = status.parsedNights.map { baseDate.minus(DatePeriod(days = it.daysAgo)) }.toSet()
                var savedNaps = 0
                for (nap in status.parsedNaps) {
                    val napDate = baseDate.minus(DatePeriod(days = nap.daysAgo))
                    if (napDate in coveredDates) continue
                    val midnightZdt = java.time.LocalDate
                        .of(napDate.year, napDate.monthNumber, napDate.dayOfMonth)
                        .atStartOfDay(zoneId)
                    val startMin = nap.sleepStartMin
                    val endMin = if (nap.sleepEndMin <= startMin) nap.sleepEndMin + 1440 else nap.sleepEndMin
                    val startEpochMs = midnightZdt.plusMinutes(startMin.toLong()).toInstant().toEpochMilli()
                    var cursorMs = startEpochMs
                    var deepSum = 0
                    var lightSum = 0
                    var remSum = 0
                    var awakeSum = 0
                    val segments = mutableListOf<SleepStageSegment>()
                    for (block in nap.stages) {
                        val stageType = when (block.stage) {
                            QoreSleepStageKind.DEEP -> { deepSum += block.durationMinutes; SleepStageType.DEEP }
                            QoreSleepStageKind.LIGHT -> { lightSum += block.durationMinutes; SleepStageType.LIGHT }
                            QoreSleepStageKind.REM -> { remSum += block.durationMinutes; SleepStageType.REM }
                            QoreSleepStageKind.AWAKE -> { awakeSum += block.durationMinutes; SleepStageType.AWAKE }
                        }
                        val nextMs = cursorMs + block.durationMinutes * 60_000L
                        segments.add(SleepStageSegment(stage = stageType, startEpochMs = cursorMs, endEpochMs = nextMs))
                        cursorMs = nextMs
                    }
                    val totalMin = (deepSum + lightSum + remSum + awakeSum).coerceAtLeast(1)
                    healthRepo.upsertSleep(
                        SleepSession(
                            id = "ble-nap-$napDate",
                            date = napDate,
                            startEpochMs = startEpochMs,
                            endEpochMs = cursorMs,
                            timeZoneId = tzId,
                            totalDurationMinutes = totalMin,
                            deepMinutes = deepSum.takeIf { it > 0 },
                            lightMinutes = lightSum.takeIf { it > 0 },
                            remMinutes = remSum.takeIf { it > 0 },
                            awakeMinutes = awakeSum.takeIf { it > 0 },
                            sleepScore = null,
                            stages = segments,
                            source = DataSource.DEVICE_BLE
                        )
                    )
                    savedNaps++
                }
                if (savedCount > 0 || savedNaps > 0) {
                    refreshRecordCount()
                    QoreWidgetProvider.refreshAll(appContext)
                    val toastText = when {
                        savedCount > 0 && savedNaps > 0 ->
                            "Synced $savedCount sleep ${if (savedCount == 1) "night" else "nights"} & $savedNaps ${if (savedNaps == 1) "nap" else "naps"}"
                        savedCount > 0 ->
                            "Synced $savedCount sleep ${if (savedCount == 1) "night" else "nights"}"
                        else ->
                            "Synced $savedNaps ${if (savedNaps == 1) "nap" else "naps"}"
                    }
                    showToast(toastText, ToastTone.SUCCESS)
                } else {
                    status.statusMessage?.let { showToast(it, ToastTone.INFO) }
                }
            }
        }
    }

    private fun observeLiveSensorReadings() {
        viewModelScope.launch {
            bleTransport.liveSensorStatus.collect { status ->
                val tz = TimeZone.currentSystemDefault()
                val deviceAddr = bleTransport.connectedDevice.value?.address ?: return@collect
                val hrTs = status.lastHrEpochMs
                val hrBpm = status.lastHrBpm
                if (hrTs != null && hrBpm != null && hrTs > lastPersistedHrEpochMs) {
                    lastPersistedHrEpochMs = hrTs
                    val today = Clock.System.now().toLocalDateTime(tz).date
                    healthRepo.upsertHeartRateSamples(
                        listOf(
                            HeartRateSample(
                                id = "ble-hr-$hrTs",
                                timestampEpochMs = hrTs,
                                timeZoneId = tz.id,
                                bpm = hrBpm,
                                source = DataSource.DEVICE_BLE
                            )
                        )
                    )
                    val todaySamples = healthRepo.observeHeartRateSamples(today, includeDemo = false).first()
                    val existing = healthRepo.observeVitalsForDate(today, includeDemo = false).first()
                    val avg = todaySamples.map { it.bpm }.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: hrBpm
                    val min = todaySamples.minOfOrNull { it.bpm } ?: hrBpm
                    val max = todaySamples.maxOfOrNull { it.bpm } ?: hrBpm
                    healthRepo.upsertVitals(
                        VitalsSummary(
                            id = existing?.id ?: "ble-vitals-$today",
                            timestampEpochMs = hrTs,
                            timeZoneId = tz.id,
                            date = today,
                            avgHeartRateBpm = avg,
                            restingHeartRateBpm = existing?.restingHeartRateBpm,
                            minHeartRateBpm = min,
                            maxHeartRateBpm = max,
                            hrvMs = existing?.hrvMs,
                            spo2Percent = existing?.spo2Percent,
                            stressScore = existing?.stressScore,
                            source = DataSource.DEVICE_BLE
                        )
                    )
                    healthRepo.saveSyncCheckpoint(
                        SyncCheckpoint(
                            deviceAddress = deviceAddr,
                            lastSyncEpochMs = hrTs,
                            lastSyncTimeZoneId = tz.id,
                            recordsSynced = 1,
                            statusMessage = "Heart rate $hrBpm bpm"
                        )
                    )
                    refreshRecordCount()
                    QoreWidgetProvider.refreshAll(appContext)
                    if (isWorkoutHrStreamingActive()) {
                        appendWorkoutHrSample(hrBpm, hrTs)
                    } else {
                        showToast("Heart rate: $hrBpm bpm", ToastTone.SUCCESS)
                    }
                }

                val spTs = status.lastSpo2EpochMs
                val spVal = status.lastSpo2Percent
                if (spTs != null && spVal != null && spTs > lastPersistedSpo2EpochMs) {
                    lastPersistedSpo2EpochMs = spTs
                    val today = Clock.System.now().toLocalDateTime(tz).date
                    val existing = healthRepo.observeVitalsForDate(today, includeDemo = false).first()
                    healthRepo.upsertVitals(
                        VitalsSummary(
                            id = existing?.id ?: "ble-vitals-$today",
                            timestampEpochMs = spTs,
                            timeZoneId = tz.id,
                            date = today,
                            avgHeartRateBpm = existing?.avgHeartRateBpm,
                            restingHeartRateBpm = existing?.restingHeartRateBpm,
                            minHeartRateBpm = existing?.minHeartRateBpm,
                            maxHeartRateBpm = existing?.maxHeartRateBpm,
                            hrvMs = existing?.hrvMs,
                            spo2Percent = spVal,
                            stressScore = existing?.stressScore,
                            source = DataSource.DEVICE_BLE
                        )
                    )
                    healthRepo.saveSyncCheckpoint(
                        SyncCheckpoint(
                            deviceAddress = deviceAddr,
                            lastSyncEpochMs = spTs,
                            lastSyncTimeZoneId = tz.id,
                            recordsSynced = 1,
                            statusMessage = "SpO₂ $spVal%"
                        )
                    )
                    refreshRecordCount()
                    QoreWidgetProvider.refreshAll(appContext)
                    showToast("SpO₂: $spVal%", ToastTone.SUCCESS)
                }
            }
        }
    }

    private fun maybeRunScheduledAutoVitals() {
        if (autoVitalsInFlight) return
        if (isWorkoutHrStreamingActive()) return
        if (!gymExtrasPrefs.autoVitalsEnabled.value) return
        if (bleTransport.connectionState.value != BleConnectionState.CONNECTED) return
        if (bleTransport.liveSensorStatus.value.activeType != null) return
        val now = System.currentTimeMillis()
        if (lastAutoVitalsCheckEpochMs == 0L) {
            recordAutoVitalsCheckTimestamp(now)
            return
        }
        if (now - lastAutoVitalsCheckEpochMs < AUTO_VITALS_INTERVAL_MS) return
        autoVitalsInFlight = true
        recordAutoVitalsCheckTimestamp(now)
        viewModelScope.launch {
            try {
                bleTransport.startLiveCheck(RealTimeReadingType.HEART_RATE)
                var waitedMs = 0L
                while (bleTransport.liveSensorStatus.value.activeType != null && waitedMs < 45_000L) {
                    delay(500L)
                    waitedMs += 500L
                }
                if (
                    gymExtrasPrefs.autoVitalsEnabled.value &&
                    bleTransport.connectionState.value == BleConnectionState.CONNECTED &&
                    bleTransport.liveSensorStatus.value.activeType == null
                ) {
                    delay(800L)
                    bleTransport.startLiveCheck(RealTimeReadingType.SPO2)
                }
            } finally {
                autoVitalsInFlight = false
            }
        }
    }

    private fun startAutoVitalsLoop() {
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                maybeRunScheduledAutoVitals()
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
            gymExtrasRepo.deleteAllExtras()
            gymRepo.ensureStarterRoutinesSeeded()
            gymExtrasRepo.ensureStarterCircuitsSeeded()
            bleTransport.clearSyncedCaches()
            lastPersistedActivitySig = null
            lastPersistedVitalsRevision = 0L
            lastSeenSleepRevision = 0L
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
            "sleep" -> "Connect a wearable band to track sleep trends."
            "device" -> "Tap Find Devices to discover nearby bands, watches, or rings."
            "more" -> "Manage goals, reminders, themes, and in-app updates here."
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
        capture: RawGattCapture?,
        liveBattery: QoreBatteryReading?
    ): PairedDeviceInfo {
        var battery = base.batteryPercent
        var firmware = base.firmwareVersion
        if (capture != null && capture.deviceAddress.equals(base.address, ignoreCase = true)) {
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
        }
        // Directly observe latest verified 0x03 / SIG battery state so 200-packet log rotation never clears it
        if (liveBattery != null) {
            battery = liveBattery.percent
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
            if (picked.isEmpty()) {
                showToast("No ${place.label} exercises found for those muscles", ToastTone.INFO)
                return@launch
            }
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
                checkNewlyUnlockedAwards()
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

    // --- Expanded Workouts (Places, Templates, Notes, Circuits, Recovery, Body, Photos, Journal, Pass, Nutrition, Backup/Import) ---
    fun setEffortScale(scale: EffortScale) = gymExtrasPrefs.setEffortScale(scale)
    fun setDeloadPercent(percent: Int) = gymExtrasPrefs.setDeloadPercent(percent)
    fun setVoiceCoachEnabled(enabled: Boolean) = gymExtrasPrefs.setVoiceCoachEnabled(enabled)
    fun setRestSoundUri(uri: String?) = gymExtrasPrefs.setRestSoundUri(uri)
    fun setActivePlaceId(id: String?) = gymExtrasPrefs.setActivePlaceId(id)
    fun setNutritionEnabled(enabled: Boolean) = gymExtrasPrefs.setNutritionEnabled(enabled)
    fun setFastingStartMs(epochMs: Long?) = gymExtrasPrefs.setFastingStartMs(epochMs)
    fun setCalcProfile(heightCm: Int, age: Int, isMale: Boolean) = gymExtrasPrefs.setCalcProfile(heightCm, age, isMale)
    fun setTargetWeightKg(kg: Double?) {
        gymExtrasPrefs.setTargetWeightKg(kg)
        val saved = gymExtrasPrefs.targetWeightKg.value
        val msg = if (saved != null) {
            "Target weight set to ${"%.1f".format(java.util.Locale.US, saved)} kg"
        } else {
            "Using suggested target weight"
        }
        showToast(msg, ToastTone.SUCCESS)
    }

    fun setTrainingGoalOverride(goal: BodyTrainingGoal?) {
        gymExtrasPrefs.setTrainingGoalOverride(goal)
        val label = goal?.label ?: "Auto (from body)"
        showToast("Training goal: $label", ToastTone.INFO)
    }

    fun importProgramTemplate(template: ProgramTemplate) {
        viewModelScope.launch {
            val routines = GymProgramsCatalog.toRoutines(template)
            routines.forEach { gymRepo.upsertRoutine(it) }
            val n = routines.size
            showToast("Added $n ${if (n == 1) "routine" else "routines"} from ${template.name}", ToastTone.SUCCESS)
        }
    }

    fun saveCustomPlace(place: CustomPlace) {
        viewModelScope.launch {
            gymExtrasRepo.upsertPlace(place)
            showToast("Saved place ${place.name}", ToastTone.SUCCESS)
        }
    }

    fun deleteCustomPlace(id: String) {
        viewModelScope.launch {
            gymExtrasRepo.deletePlace(id)
            if (gymExtrasPrefs.activePlaceId.value == id) gymExtrasPrefs.setActivePlaceId(null)
            showToast("Place deleted", ToastTone.INFO)
        }
    }

    fun saveExerciseNoteMedia(entry: ExerciseNoteMedia) {
        viewModelScope.launch {
            gymExtrasRepo.upsertNoteMedia(entry)
            showToast("Exercise note saved", ToastTone.SUCCESS)
        }
    }

    fun saveCircuit(circuit: CircuitDef) {
        viewModelScope.launch {
            gymExtrasRepo.upsertCircuit(circuit)
            showToast("Saved circuit ${circuit.name}", ToastTone.SUCCESS)
        }
    }

    fun deleteCircuit(id: String) {
        viewModelScope.launch {
            gymExtrasRepo.deleteCircuit(id)
            showToast("Circuit deleted", ToastTone.INFO)
        }
    }

    fun saveRecoverySession(rec: RecoverySessionRecord) {
        viewModelScope.launch {
            gymExtrasRepo.saveRecoverySession(rec)
            showToast("Logged ${rec.title}", ToastTone.SUCCESS)
            checkNewlyUnlockedAwards()
        }
    }

    fun saveBodyMeasure(entry: BodyMeasureEntry) {
        viewModelScope.launch {
            gymExtrasRepo.upsertBodyMeasure(entry)
            showToast("Logged ${entry.key.displayName}", ToastTone.SUCCESS)
            checkNewlyUnlockedAwards()
        }
    }

    fun saveScaleWeighIn(weightKg: Double, bodyFatPercent: Double?) {
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch {
            gymExtrasRepo.upsertBodyMeasure(
                BodyMeasureEntry(
                    id = "scale-weight-$nowMs",
                    dateEpochMs = nowMs,
                    key = BodyMeasureKey.WEIGHT,
                    value = weightKg,
                    note = "Logged via Body Composition"
                )
            )
            if (bodyFatPercent != null && bodyFatPercent in 3.0..65.0) {
                gymExtrasRepo.upsertBodyMeasure(
                    BodyMeasureEntry(
                        id = "scale-bf-$nowMs",
                        dateEpochMs = nowMs,
                        key = BodyMeasureKey.BODY_FAT,
                        value = bodyFatPercent,
                        note = "Logged via Body Composition"
                    )
                )
            }
            showToast("Saved ${"%.2f".format(java.util.Locale.US, weightKg)} kg", ToastTone.SUCCESS)
            checkNewlyUnlockedAwards()
        }
    }

    fun deleteBodyMeasure(id: String) {
        viewModelScope.launch {
            gymExtrasRepo.deleteBodyMeasure(id)
            showToast("Entry deleted", ToastTone.INFO)
        }
    }

    fun saveProgressPhoto(entry: ProgressPhotoEntry) {
        viewModelScope.launch {
            gymExtrasRepo.upsertProgressPhoto(entry)
            showToast("Progress photo saved", ToastTone.SUCCESS)
        }
    }

    fun deleteProgressPhoto(id: String) {
        viewModelScope.launch {
            gymExtrasRepo.deleteProgressPhoto(id)
            showToast("Photo deleted", ToastTone.INFO)
        }
    }

    fun saveJournalEntry(entry: JournalEntry) {
        viewModelScope.launch {
            gymExtrasRepo.upsertJournalEntry(entry)
            showToast("Journal entry saved", ToastTone.SUCCESS)
            checkNewlyUnlockedAwards()
        }
    }

    fun dismissCelebrationMedal(badgeId: String) {
        gymExtrasPrefs.markAwardSeen(badgeId)
        _pendingCelebrationMedals.value = _pendingCelebrationMedals.value.filterNot { it.id == badgeId }
    }

    private suspend fun computeCurrentAwards(): List<AwardBadge> {
        val sessions = gymRepo.observeGymSessions().first()
        val plan = gymRepo.observeWeeklyPlan().first()
        val plannedRest = com.qorehealth.core.domain.usecase.GymMath.orderedWeekDays
            .filter { day -> plan.firstOrNull { it.dayOfWeek == day }?.routineId == null }
            .toSet()
        val streak = GymAwardsEngine.computeRestDayAwareStreak(sessions, _todayDate.value, plannedRest)
        val bodyCount = gymExtrasRepo.observeBodyMeasures().first().size
        val recCount = gymExtrasRepo.observeRecoverySessions().first().size
        val journalCount = gymExtrasRepo.observeJournalEntries().first().size
        return GymAwardsEngine.computeAwards(sessions, streak, bodyCount, recCount, journalCount)
    }

    private suspend fun seedAwardsBaselineIfNeeded() {
        if (!gymExtrasPrefs.isAwardsSeeded()) {
            val unlocked = computeCurrentAwards().filter { it.unlocked }.map { it.id }.toSet()
            gymExtrasPrefs.markAwardsSeeded(unlocked)
        }
    }

    private suspend fun checkNewlyUnlockedAwards() {
        if (!gymExtrasPrefs.isAwardsSeeded()) {
            seedAwardsBaselineIfNeeded()
        }
        val seen = gymExtrasPrefs.getSeenAwardIds()
        val queuedIds = _pendingCelebrationMedals.value.map { it.id }.toSet()
        val fresh = computeCurrentAwards().filter { it.unlocked && it.id !in seen && it.id !in queuedIds }
        if (fresh.isNotEmpty()) {
            _pendingCelebrationMedals.value = _pendingCelebrationMedals.value + fresh
        }
    }

    fun deleteJournalEntry(id: String) {
        viewModelScope.launch {
            gymExtrasRepo.deleteJournalEntry(id)
            showToast("Journal entry deleted", ToastTone.INFO)
        }
    }

    fun saveGymPass(pass: GymPassEntry) {
        viewModelScope.launch {
            gymExtrasRepo.upsertGymPass(pass)
            showToast("Saved pass ${pass.name}", ToastTone.SUCCESS)
        }
    }

    fun deleteGymPass(id: String) {
        viewModelScope.launch {
            gymExtrasRepo.deleteGymPass(id)
            showToast("Pass removed", ToastTone.INFO)
        }
    }

    fun addFoodLog(name: String, slot: MealSlot, kcal: Int, protein: Double, carbs: Double, fat: Double) {
        viewModelScope.launch {
            gymExtrasRepo.upsertFoodLog(
                NutritionFoodLog(
                    id = "food-${System.currentTimeMillis()}-${(0..999).random()}",
                    dateIso = _todayDate.value.toString(),
                    slot = slot,
                    name = name,
                    caloriesKcal = kcal.coerceAtLeast(0),
                    proteinGrams = protein.coerceAtLeast(0.0),
                    carbsGrams = carbs.coerceAtLeast(0.0),
                    fatGrams = fat.coerceAtLeast(0.0)
                )
            )
            showToast("Logged $name", ToastTone.SUCCESS)
        }
    }

    fun deleteFoodLog(id: String) {
        viewModelScope.launch { gymExtrasRepo.deleteFoodLog(id) }
    }

    fun addWaterMl(deltaMl: Int) {
        viewModelScope.launch { gymExtrasRepo.addWaterMl(_todayDate.value.toString(), deltaMl) }
    }

    fun saveSupplement(supp: SupplementDef) {
        viewModelScope.launch { gymExtrasRepo.upsertSupplement(supp) }
    }

    fun toggleSupplementTaken(supp: SupplementDef) {
        viewModelScope.launch {
            val nextTaken = !supp.takenToday
            val nextStock = if (nextTaken) (supp.stockCount - 1).coerceAtLeast(0) else supp.stockCount + 1
            gymExtrasRepo.upsertSupplement(supp.copy(takenToday = nextTaken, stockCount = nextStock))
        }
    }

    fun deleteSupplement(id: String) {
        viewModelScope.launch { gymExtrasRepo.deleteSupplement(id) }
    }

    fun parseAndAddMealText(rawText: String, slot: MealSlot) {
        val items = GymBackupAndImport.parseMealTextOffline(rawText)
        if (items.isEmpty()) {
            showToast("Couldn't find kcal values in pasted text.", ToastTone.ERROR)
            return
        }
        viewModelScope.launch {
            items.forEachIndexed { idx, it ->
                gymExtrasRepo.upsertFoodLog(
                    NutritionFoodLog(
                        id = "ai-food-${System.currentTimeMillis()}-$idx",
                        dateIso = _todayDate.value.toString(),
                        slot = slot,
                        name = it.name,
                        caloriesKcal = it.caloriesKcal,
                        proteinGrams = it.proteinGrams,
                        carbsGrams = it.carbsGrams,
                        fatGrams = it.fatGrams
                    )
                )
            }
            showToast("Added ${items.size} meal item${if (items.size == 1) "" else "s"}", ToastTone.SUCCESS)
        }
    }

    fun importParsedSessions(sessions: List<GymSessionRecord>) {
        viewModelScope.launch {
            sessions.forEach { gymRepo.saveGymSession(it) }
            refreshRecordCount()
            QoreWidgetProvider.refreshAll(appContext)
            showToast("Imported ${sessions.size} workout sessions", ToastTone.SUCCESS)
        }
    }

    suspend fun buildFullBackupBundle(): FullBackupBundle = FullBackupBundle(
        exportedAtEpochMs = System.currentTimeMillis(),
        healthBundleJson = healthRepo.exportAsJson(includeDemo = false),
        gymSessions = gymRepo.observeGymSessions().first(),
        routines = gymRepo.observeRoutines().first(),
        weeklyPlan = gymRepo.observeWeeklyPlan().first(),
        customExercises = gymRepo.observeAllExercises().first().filter { it.isCustom },
        places = gymExtrasRepo.observePlaces().first(),
        circuits = gymExtrasRepo.observeCircuits().first(),
        recoveryLogs = gymExtrasRepo.observeRecoverySessions().first(),
        bodyMeasures = gymExtrasRepo.observeBodyMeasures().first(),
        journalEntries = gymExtrasRepo.observeJournalEntries().first(),
        gymPasses = gymExtrasRepo.observeGymPasses().first(),
        noteMedia = gymExtrasRepo.observeNoteMediaMap().first().values.toList()
    )

    fun restoreFullBackup(uri: android.net.Uri) {
        viewModelScope.launch {
            val bundle = BackupZipHelper.readBackupZip(appContext, uri)
            if (bundle == null) {
                showToast("Couldn't read backup ZIP file.", ToastTone.ERROR)
                return@launch
            }
            bundle.customExercises.forEach { gymRepo.upsertCustomExercise(it) }
            bundle.routines.forEach { gymRepo.upsertRoutine(it) }
            bundle.weeklyPlan.forEach { gymRepo.setWeeklyPlanDay(it.dayOfWeek, it.routineId) }
            bundle.gymSessions.forEach { gymRepo.saveGymSession(it) }
            bundle.places.forEach { gymExtrasRepo.upsertPlace(it) }
            bundle.circuits.forEach { gymExtrasRepo.upsertCircuit(it) }
            bundle.recoveryLogs.forEach { gymExtrasRepo.saveRecoverySession(it) }
            bundle.bodyMeasures.forEach { gymExtrasRepo.upsertBodyMeasure(it) }
            bundle.journalEntries.forEach { gymExtrasRepo.upsertJournalEntry(it) }
            bundle.gymPasses.forEach { gymExtrasRepo.upsertGymPass(it) }
            bundle.noteMedia.forEach { gymExtrasRepo.upsertNoteMedia(it) }
            val restoredHealth = healthRepo.restoreHealthBundleJson(bundle.healthBundleJson)
            refreshRecordCount()
            QoreWidgetProvider.refreshAll(appContext)
            val sc = bundle.gymSessions.size
            showToast(
                "Restored $sc ${if (sc == 1) "session" else "sessions"} & $restoredHealth health ${if (restoredHealth == 1) "record" else "records"}",
                ToastTone.SUCCESS
            )
        }
    }

    fun importGpxRoute(title: String, points: List<com.qorehealth.core.domain.model.RoutePoint>) {
        if (points.size < 2) {
            showToast("GPX file needs at least 2 track points.", ToastTone.ERROR)
            return
        }
        viewModelScope.launch {
            var totalMeters = 0.0
            for (i in 1 until points.size) {
                totalMeters += HealthMath.haversineMeters(
                    points[i - 1].latitude, points[i - 1].longitude,
                    points[i].latitude, points[i].longitude
                )
            }
            val startMs = points.first().epochMs
            val durMin = (((points.last().epochMs - startMs) / 60_000L).toInt()).coerceAtLeast(1)
            val id = "gpx-${startMs}-${(0..999).random()}"
            val tz = TimeZone.currentSystemDefault().id
            healthRepo.upsertWorkout(
                WorkoutSession(
                    id = id,
                    title = title.ifBlank { "Imported Route" },
                    category = "Run",
                    startEpochMs = startMs,
                    durationMinutes = durMin,
                    distanceMeters = totalMeters,
                    caloriesKcal = null,
                    avgHeartRateBpm = null,
                    timeZoneId = tz,
                    source = DataSource.MANUAL
                )
            )
            healthRepo.upsertWorkoutDetail(
                WorkoutDetail(
                    workoutId = id,
                    steps = null,
                    avgPaceSecPerKm = HealthMath.computePaceSecPerKm(totalMeters, durMin * 60_000L),
                    splits = emptyList(),
                    routePoints = points
                )
            )
            refreshRecordCount()
            showToast("Imported GPX (${FormatUtils.distanceKm(totalMeters)})", ToastTone.SUCCESS)
        }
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

    private data class BleExtra(
        val error: BleError?,
        val sleepStatus: SleepSyncStatus,
        val battery: QoreBatteryReading?,
        val capabilities: Set<WearableCapability>,
        val protocolName: String?,
        val telemetry: LiveFitnessTelemetry
    )

    private data class BleBundle(
        val connectionState: BleConnectionState,
        val scanResults: List<BleScanResult>,
        val connectedDevice: BleScanResult?,
        val gattCapture: RawGattCapture?,
        val error: BleError?,
        val sleepSyncStatus: SleepSyncStatus,
        val batteryReading: QoreBatteryReading?,
        val capabilities: Set<WearableCapability>,
        val protocolName: String?,
        val telemetry: LiveFitnessTelemetry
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

    private data class ExtraUiBundle(
        val meta: MetaBundle,
        val toast: QoreToastMessage?,
        val updateState: AppUpdateState,
        val reminderPrefs: ReminderPrefs
    )

    data class LowBatteryPrompt(
        val deviceName: String,
        val percent: Int,
        val isCritical: Boolean
    )

    private fun isWorkoutHrStreamingActive(): Boolean {
        val cardioRunning = liveWorkoutController.state.value.phase == LiveWorkoutPhase.RUNNING
        val gymRunning = liveGymController.state.value.let { it.isActive && !it.isPaused }
        return cardioRunning || gymRunning
    }

    private fun appendWorkoutHrSample(bpm: Int, epochMs: Long) {
        if (bpm !in 30..240) return
        workoutHrSamples.add(bpm)
        val avg = workoutHrSamples.average().roundToInt()
        val min = workoutHrSamples.minOrNull() ?: bpm
        val max = workoutHrSamples.maxOrNull() ?: bpm
        val recent = workoutHrSamples.takeLast(40)
        _workoutLiveHr.value = _workoutLiveHr.value.copy(
            currentBpm = bpm,
            lastUpdatedEpochMs = epochMs,
            avgBpm = avg,
            minBpm = min,
            maxBpm = max,
            recentSamplesBpm = recent,
            isMeasuring = _workoutLiveHr.value.isContinuousStream,
            statusNote = null
        )
        if (liveWorkoutController.state.value.phase == LiveWorkoutPhase.RUNNING) {
            liveWorkoutController.recordHeartRateSample(bpm)
        }
    }

    fun requestWorkoutHeartRateNow() {
        if (bleTransport.connectionState.value != BleConnectionState.CONNECTED) {
            showToast("Connect your band or HR strap first.", ToastTone.INFO)
            return
        }
        val protocolName = bleTransport.activeProtocolName.value
        val caps = bleTransport.activeCapabilities.value
        val isContinuousSig = protocolName != "QRing / Pebble Qore" && WearableCapability.HEART_RATE in caps
        if (isContinuousSig) {
            showToast("Listening for live heart rate stream…", ToastTone.INFO)
            return
        }
        if (bleTransport.liveSensorStatus.value.activeType == null) {
            workoutStartedLiveCheck = true
            _workoutLiveHr.value = _workoutLiveHr.value.copy(isMeasuring = true, statusNote = "Measuring…")
            bleTransport.startLiveCheck(RealTimeReadingType.HEART_RATE)
        }
    }

    private fun observeWorkoutHeartRateLifecycle() {
        viewModelScope.launch {
            combine(
                liveWorkoutController.state,
                liveGymController.state,
                bleTransport.connectionState,
                bleTransport.activeCapabilities,
                bleTransport.activeProtocolName
            ) { cardio, gym, conn, caps, protoName ->
                WorkoutHrInputs(
                    anyActive = cardio.isActive || gym.isActive,
                    anyRunning = (cardio.phase == LiveWorkoutPhase.RUNNING) || (gym.isActive && !gym.isPaused),
                    connected = conn == BleConnectionState.CONNECTED,
                    caps = caps,
                    protocolName = protoName
                )
            }.collect { input ->
                // Clear buffered session HR stats when starting a brand-new workout.
                if (input.anyActive && !workoutSessionWasActive) {
                    workoutHrSamples.clear()
                    _workoutLiveHr.value = WorkoutLiveHeartRate()
                }
                workoutSessionWasActive = input.anyActive

                if (!input.anyActive) {
                    workoutHrJob?.cancel()
                    workoutHrJob = null
                    if (workoutStartedLiveCheck && bleTransport.liveSensorStatus.value.activeType == RealTimeReadingType.HEART_RATE) {
                        bleTransport.stopLiveCheck()
                    }
                    workoutStartedLiveCheck = false
                    workoutHrSamples.clear()
                    _workoutLiveHr.value = WorkoutLiveHeartRate()
                    return@collect
                }

                val deviceName = bleTransport.connectedDevice.value?.name ?: prefsRepo.pairedDevice.first()?.name
                if (!input.connected) {
                    workoutHrJob?.cancel()
                    workoutHrJob = null
                    workoutStartedLiveCheck = false
                    _workoutLiveHr.value = _workoutLiveHr.value.copy(
                        isConnected = false,
                        isMeasuring = false,
                        isContinuousStream = false,
                        deviceName = deviceName,
                        statusNote = "Connect your band or HR strap"
                    )
                    return@collect
                }

                val isContinuousSig = input.protocolName != "QRing / Pebble Qore" &&
                    WearableCapability.HEART_RATE in input.caps
                _workoutLiveHr.value = _workoutLiveHr.value.copy(
                    isConnected = true,
                    isContinuousStream = isContinuousSig,
                    deviceName = deviceName,
                    statusNote = if (!input.anyRunning && _workoutLiveHr.value.currentBpm == null) "Paused" else _workoutLiveHr.value.statusNote
                )

                if (!input.anyRunning) {
                    workoutHrJob?.cancel()
                    workoutHrJob = null
                    if (workoutStartedLiveCheck && bleTransport.liveSensorStatus.value.activeType == RealTimeReadingType.HEART_RATE) {
                        bleTransport.stopLiveCheck()
                    }
                    workoutStartedLiveCheck = false
                    _workoutLiveHr.value = _workoutLiveHr.value.copy(isMeasuring = false)
                    return@collect
                }

                if (isContinuousSig) {
                    workoutHrJob?.cancel()
                    workoutHrJob = null
                    _workoutLiveHr.value = _workoutLiveHr.value.copy(
                        isMeasuring = true,
                        statusNote = if (_workoutLiveHr.value.currentBpm == null) "Waiting for stream…" else null
                    )
                    bleTransport.liveTelemetry.value.let { t ->
                        val ts = t.lastHrEpochMs
                        val bpm = t.lastHrBpm
                        if (ts != null && bpm != null && System.currentTimeMillis() - ts <= 15_000L && workoutHrSamples.isEmpty()) {
                            appendWorkoutHrSample(bpm, ts)
                        }
                    }
                    return@collect
                }

                // Oudmon / Pebble Qore: politely poll verified 0x69 HR command every ~15s between readings.
                if (workoutHrJob?.isActive != true) {
                    workoutHrJob = viewModelScope.launch {
                        while (isWorkoutHrStreamingActive() && bleTransport.connectionState.value == BleConnectionState.CONNECTED) {
                            if (bleTransport.liveSensorStatus.value.activeType == null) {
                                workoutStartedLiveCheck = true
                                _workoutLiveHr.value = _workoutLiveHr.value.copy(
                                    isMeasuring = true,
                                    statusNote = if (_workoutLiveHr.value.currentBpm == null) "Measuring…" else null
                                )
                                bleTransport.startLiveCheck(RealTimeReadingType.HEART_RATE)
                                var waitedMs = 0L
                                while (bleTransport.liveSensorStatus.value.activeType != null && waitedMs < 45_000L) {
                                    delay(400L)
                                    waitedMs += 400L
                                }
                                workoutStartedLiveCheck = false
                                val lastMsg = bleTransport.liveSensorStatus.value.statusMessage
                                _workoutLiveHr.value = _workoutLiveHr.value.copy(
                                    isMeasuring = false,
                                    statusNote = if (_workoutLiveHr.value.currentBpm == null) {
                                        lastMsg?.takeIf { it.contains("snug", ignoreCase = true) || it.contains("No ", ignoreCase = true) }
                                            ?: "Waiting for next reading…"
                                    } else {
                                        null
                                    }
                                )
                            }
                            delay(WORKOUT_HR_POLL_INTERVAL_MS)
                        }
                    }
                }
            }
        }
    }

    private data class WorkoutHrInputs(
        val anyActive: Boolean,
        val anyRunning: Boolean,
        val connected: Boolean,
        val caps: Set<WearableCapability>,
        val protocolName: String?
    )

    companion object {
        private const val AUTO_VITALS_INTERVAL_MS = 30 * 60_000L
        private const val TELEMETRY_PERSIST_INTERVAL_MS = 15_000L
        private const val WORKOUT_HR_POLL_INTERVAL_MS = 15_000L
        const val LOW_BATTERY_PERCENT = 20
        const val CRITICAL_BATTERY_PERCENT = 10
        const val BATTERY_RECOVERY_RESET_PERCENT = 25
    }
}
