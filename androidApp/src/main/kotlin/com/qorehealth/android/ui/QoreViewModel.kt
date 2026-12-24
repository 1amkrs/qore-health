package com.qorehealth.android.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qorehealth.android.data.AppUpdateChecker
import com.qorehealth.android.data.AppUpdateState
import com.qorehealth.android.data.HealthConnectAvailability
import com.qorehealth.android.data.HealthConnectBridge
import com.qorehealth.android.ui.components.QoreToastMessage
import com.qorehealth.android.ui.components.ToastTone
import com.qorehealth.core.domain.model.ActivityRecord
import com.qorehealth.core.domain.model.HealthInsight
import com.qorehealth.core.domain.model.HeartRateSample
import com.qorehealth.core.domain.model.PairedDeviceInfo
import com.qorehealth.core.domain.model.SleepSession
import com.qorehealth.core.domain.model.SyncCheckpoint
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.TimeRange
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.VitalsSummary
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.domain.usecase.GenerateHealthInsightsUseCase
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

data class QoreUiState(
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
    val selectedActivity: ActivityRecord? = null,
    val workouts: List<WorkoutSession> = emptyList(),
    val heartRateSamples: List<HeartRateSample> = emptyList(),
    val vitalsSummaries: List<VitalsSummary> = emptyList(),
    val selectedVitals: VitalsSummary? = null,
    val sleepSessions: List<SleepSession> = emptyList(),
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
    val healthConnectSyncing: Boolean = false,
    val healthConnectPermissions: Set<String> = emptySet(),
    val updateState: AppUpdateState = AppUpdateState.Idle,
    val appRepoUrl: String = "https://github.com/1amkrs/qore-health",
    val recordCount: Int = 0,
    val toast: QoreToastMessage? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class QoreViewModel(
    private val healthRepo: HealthRepository,
    private val prefsRepo: AppPreferencesRepository,
    private val bleTransport: BleDeviceTransport,
    private val protocolDecoder: QoreProtocolDecoder,
    private val healthConnectBridge: HealthConnectBridge,
    private val updateChecker: AppUpdateChecker
) : ViewModel() {

    private val _selectedDate = MutableStateFlow(
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    )
    private val _activityRange = MutableStateFlow(TimeRange.DAY)
    private val _heartRange = MutableStateFlow(TimeRange.DAY)
    private val _sleepRange = MutableStateFlow(TimeRange.DAY)
    private val _dynamicColorEnabled = MutableStateFlow(true)
    private val _recordCount = MutableStateFlow(0)
    private val _toast = MutableStateFlow<QoreToastMessage?>(null)
    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    private val _hcGranted = MutableStateFlow(false)
    private val _hcSyncing = MutableStateFlow(false)
    private val healthConnectStatus = healthConnectBridge.checkAvailability()
    private var updateDownloadJob: Job? = null

    private val activitiesFlow = healthRepo.observeActivities(includeDemo = false)
    private val workoutsFlow = healthRepo.observeWorkouts(includeDemo = false)
    private val vitalsFlow = healthRepo.observeVitalsSummaries(includeDemo = false)
    private val sleepFlow = healthRepo.observeSleepSessions(includeDemo = false)
    private val hrSamplesFlow = _selectedDate.flatMapLatest { date ->
        healthRepo.observeHeartRateSamples(date = date, includeDemo = false)
    }

    private val healthDataFlow = combine(
        activitiesFlow,
        workoutsFlow,
        vitalsFlow,
        sleepFlow,
        hrSamplesFlow
    ) { activities, workouts, vitals, sleep, hrSamples ->
        HealthBundle(activities, workouts, vitals, sleep, hrSamples)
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
        _selectedDate,
        _activityRange,
        _heartRange,
        _sleepRange,
        _recordCount
    ) { date, actRange, hrRange, slRange, count ->
        ControlsBundle(date, actRange, hrRange, slRange, count)
    }

    private val metaFlow = combine(
        healthRepo.observeLatestSyncCheckpoint(),
        bleTransport.packetLog,
        bleTransport.isBluetoothEnabled,
        _dynamicColorEnabled,
        prefsRepo.onboardingCompleted
    ) { cp, packets, btEnabled, dynamicColor, onboarded ->
        MetaBundle(cp, packets, btEnabled, dynamicColor, onboarded)
    }

    val uiState: StateFlow<QoreUiState> = combine(
        healthDataFlow,
        prefsFlow,
        bleFlow,
        controlsFlow,
        combine(metaFlow, _toast, _updateState, _hcGranted, _hcSyncing) { meta, toast, upd, hcGranted, hcSyncing ->
            ExtraUiBundle(meta, toast, upd, hcGranted, hcSyncing)
        }
    ) { data, prefs, ble, controls, ex ->
        val extra = ex.meta
        val selectedActivity = data.activities.firstOrNull { it.date == controls.selectedDate }
            ?: data.activities.firstOrNull()
        val selectedVitals = data.vitals.firstOrNull { it.date == controls.selectedDate }
            ?: data.vitals.firstOrNull()
        val selectedSleep = data.sleep.firstOrNull { it.date == controls.selectedDate }
            ?: data.sleep.firstOrNull()

        val insights = GenerateHealthInsightsUseCase(
            todayActivity = selectedActivity,
            recentActivities = data.activities,
            latestVitals = selectedVitals,
            latestSleep = selectedSleep,
            goals = prefs.goals,
            isDemoMode = false
        )

        QoreUiState(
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
            selectedActivity = selectedActivity,
            workouts = data.workouts,
            heartRateSamples = data.hrSamples,
            vitalsSummaries = data.vitals,
            selectedVitals = selectedVitals,
            sleepSessions = data.sleep,
            selectedSleep = selectedSleep,
            insights = insights,
            latestCheckpoint = extra.checkpoint,
            pairedDevice = prefs.pairedDevice,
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
            healthConnectSyncing = ex.hcSyncing,
            healthConnectPermissions = healthConnectBridge.readPermissions,
            updateState = ex.updateState,
            appRepoUrl = updateChecker.repoHtmlUrl,
            recordCount = controls.recordCount,
            toast = ex.toast
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = QoreUiState(
            healthConnectAvailability = healthConnectStatus,
            healthConnectPermissions = healthConnectBridge.readPermissions
        )
    )

    init {
        viewModelScope.launch {
            healthRepo.deleteDemoFixtures()
            prefsRepo.setDemoModeEnabled(false)
            refreshRecordCount()
            val granted = healthConnectBridge.hasAnyReadPermission()
            _hcGranted.value = granted
            if (granted && uiState.value.backgroundSyncEnabled) {
                syncHealthConnect(showEmptyToast = false)
            }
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
        _dynamicColorEnabled.value = enabled
    }

    fun completeOnboarding(goals: UserGoals) {
        viewModelScope.launch {
            prefsRepo.updateGoals(goals)
            refreshRecordCount()
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun reopenOnboarding() {
        viewModelScope.launch { prefsRepo.setOnboardingCompleted(false) }
    }

    fun setBackgroundSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBackgroundSyncEnabled(enabled) }
    }

    fun updateGoals(goals: UserGoals) {
        viewModelScope.launch {
            prefsRepo.updateGoals(goals)
            showToast("Goals saved", ToastTone.SUCCESS)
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
        _hcGranted.value = hasAny
        if (hasAny) {
            syncHealthConnect(showEmptyToast = true)
        } else {
            showToast("Health Connect access wasn't granted", ToastTone.ERROR)
        }
    }

    fun syncHealthConnect(showEmptyToast: Boolean = true) {
        if (_hcSyncing.value) return
        viewModelScope.launch {
            _hcSyncing.value = true
            try {
                val result = healthConnectBridge.syncLastDays(days = 14, healthRepo = healthRepo)
                _hcGranted.value = healthConnectBridge.hasAnyReadPermission()
                refreshRecordCount()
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
            refreshRecordCount()
            showToast("All data deleted", ToastTone.SUCCESS)
        }
    }

    fun showToast(message: String, tone: ToastTone = ToastTone.INFO) {
        _toast.value = QoreToastMessage(text = message, tone = tone)
    }

    fun clearToast() {
        _toast.value = null
    }

    fun notifyMessage(message: String) {
        showToast(message, ToastTone.INFO)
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
        }
        _updateState.value = AppUpdateState.Idle
    }

    private fun refreshRecordCount() {
        viewModelScope.launch { _recordCount.value = healthRepo.getRecordCount() }
    }

    private data class HealthBundle(
        val activities: List<ActivityRecord>,
        val workouts: List<WorkoutSession>,
        val vitals: List<VitalsSummary>,
        val sleep: List<SleepSession>,
        val hrSamples: List<HeartRateSample>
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
        val hcGranted: Boolean,
        val hcSyncing: Boolean
    )
}
