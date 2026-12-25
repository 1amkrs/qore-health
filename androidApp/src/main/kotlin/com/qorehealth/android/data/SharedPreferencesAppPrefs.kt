package com.qorehealth.android.data

import android.content.Context
import com.qorehealth.core.domain.model.CalorieMode
import com.qorehealth.core.domain.model.EquipmentPlace
import com.qorehealth.core.domain.model.HealthConnectSourceSummary
import com.qorehealth.core.domain.model.HealthConnectSyncPrefs
import com.qorehealth.core.domain.model.PairedDeviceInfo
import com.qorehealth.core.domain.model.ReminderPrefs
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.TrainingScheduleMode
import com.qorehealth.core.domain.model.UserGoals
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SharedPreferencesAppPrefs(
    context: Context
) : AppPreferencesRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _demoModeEnabled = MutableStateFlow(prefs.getBoolean(KEY_DEMO_MODE, false))
    override val demoModeEnabled: Flow<Boolean> = _demoModeEnabled.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)!!)
        }.getOrDefault(ThemeMode.SYSTEM)
    )
    override val themeMode: Flow<ThemeMode> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(prefs.getBoolean(KEY_DYNAMIC_COLOR, true))
    override val dynamicColorEnabled: Flow<Boolean> = _dynamicColorEnabled.asStateFlow()

    private val _userGoals = MutableStateFlow(loadGoals())
    override val userGoals: Flow<UserGoals> = _userGoals.asStateFlow()

    private val _pairedDevice = MutableStateFlow(loadPairedDevice())
    override val pairedDevice: Flow<PairedDeviceInfo?> = _pairedDevice.asStateFlow()

    private val _backgroundSyncEnabled = MutableStateFlow(prefs.getBoolean(KEY_BG_SYNC, true))
    override val backgroundSyncEnabled: Flow<Boolean> = _backgroundSyncEnabled.asStateFlow()

    private val _onboardingCompleted = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDING_DONE, false))
    override val onboardingCompleted: Flow<Boolean> = _onboardingCompleted.asStateFlow()
    override val currentThemeMode: ThemeMode get() = _themeMode.value
    override val currentDynamicColorEnabled: Boolean get() = _dynamicColorEnabled.value
    override val currentOnboardingCompleted: Boolean get() = _onboardingCompleted.value

    private val _hcPrefs = MutableStateFlow(loadHcPrefs())
    override val healthConnectPrefs: Flow<HealthConnectSyncPrefs> = _hcPrefs.asStateFlow()

    private val _hcResolvedCalorieMode = MutableStateFlow(
        runCatching {
            CalorieMode.valueOf(prefs.getString(KEY_HC_CALORIE_MODE, CalorieMode.ACTIVE.name)!!)
        }.getOrDefault(CalorieMode.ACTIVE)
    )
    private val _weightUnit = MutableStateFlow(
        runCatching {
            WeightUnit.valueOf(prefs.getString(KEY_WEIGHT_UNIT, WeightUnit.KG.name)!!)
        }.getOrDefault(WeightUnit.KG)
    )
    override val weightUnit: Flow<WeightUnit> = _weightUnit.asStateFlow()

    private val _equipmentPlace = MutableStateFlow(
        runCatching {
            EquipmentPlace.valueOf(prefs.getString(KEY_EQUIPMENT_PLACE, EquipmentPlace.ALL.name)!!)
        }.getOrDefault(EquipmentPlace.ALL)
    )
    override val equipmentPlace: Flow<EquipmentPlace> = _equipmentPlace.asStateFlow()

    private val _scheduleMode = MutableStateFlow(
        runCatching {
            TrainingScheduleMode.valueOf(prefs.getString(KEY_SCHEDULE_MODE, TrainingScheduleMode.FIXED_WEEK.name)!!)
        }.getOrDefault(TrainingScheduleMode.FIXED_WEEK)
    )
    override val trainingScheduleMode: Flow<TrainingScheduleMode> = _scheduleMode.asStateFlow()
    override val healthConnectResolvedCalorieMode: Flow<CalorieMode> = _hcResolvedCalorieMode.asStateFlow()

    private val _hcSources = MutableStateFlow(loadHcSources())
    override val healthConnectSources: Flow<List<HealthConnectSourceSummary>> = _hcSources.asStateFlow()

    private val _reminderPrefs = MutableStateFlow(loadReminderPrefs())
    override val reminderPrefs: Flow<ReminderPrefs> = _reminderPrefs.asStateFlow()

    override suspend fun setDemoModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DEMO_MODE, enabled).apply()
        _demoModeEnabled.value = enabled
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    override suspend fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, enabled).apply()
        _dynamicColorEnabled.value = enabled
    }

    override suspend fun updateGoals(goals: UserGoals) {
        prefs.edit().putString(KEY_GOALS, json.encodeToString(goals)).apply()
        _userGoals.value = goals
    }

    override suspend fun setPairedDevice(device: PairedDeviceInfo?) {
        if (device == null) {
            prefs.edit().remove(KEY_PAIRED_DEVICE).apply()
        } else {
            prefs.edit().putString(KEY_PAIRED_DEVICE, json.encodeToString(device)).apply()
        }
        _pairedDevice.value = device
    }

    override suspend fun setBackgroundSyncEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_SYNC, enabled).apply()
        _backgroundSyncEnabled.value = enabled
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, completed).apply()
        _onboardingCompleted.value = completed
    }

    override suspend fun updateHealthConnectPrefs(prefs: HealthConnectSyncPrefs) {
        this.prefs.edit().putString(KEY_HC_PREFS, json.encodeToString(prefs)).apply()
        _hcPrefs.value = prefs
    }

    override suspend fun saveHealthConnectSyncMeta(
        resolvedCalorieMode: CalorieMode,
        sources: List<HealthConnectSourceSummary>
    ) {
        prefs.edit()
            .putString(KEY_HC_CALORIE_MODE, resolvedCalorieMode.name)
            .putString(KEY_HC_SOURCES, json.encodeToString(sources))
            .apply()
        _hcResolvedCalorieMode.value = resolvedCalorieMode
        _hcSources.value = sources
    }

    override suspend fun updateReminderPrefs(prefs: ReminderPrefs) {
        this.prefs.edit().putString(KEY_REMINDERS, json.encodeToString(prefs)).apply()
        _reminderPrefs.value = prefs
    }

    override suspend fun setWeightUnit(unit: WeightUnit) {
        prefs.edit().putString(KEY_WEIGHT_UNIT, unit.name).apply()
        _weightUnit.value = unit
    }

    override suspend fun setEquipmentPlace(place: EquipmentPlace) {
        prefs.edit().putString(KEY_EQUIPMENT_PLACE, place.name).apply()
        _equipmentPlace.value = place
    }

    override suspend fun setTrainingScheduleMode(mode: TrainingScheduleMode) {
        prefs.edit().putString(KEY_SCHEDULE_MODE, mode.name).apply()
        _scheduleMode.value = mode
    }

    override suspend fun clearAllPreferences() {
        prefs.edit().clear().apply()
        _demoModeEnabled.value = false
        _themeMode.value = ThemeMode.SYSTEM
        _dynamicColorEnabled.value = true
        _userGoals.value = UserGoals()
        _pairedDevice.value = null
        _backgroundSyncEnabled.value = true
        _onboardingCompleted.value = false
        _hcPrefs.value = HealthConnectSyncPrefs()
        _hcResolvedCalorieMode.value = CalorieMode.ACTIVE
        _hcSources.value = emptyList()
        _reminderPrefs.value = ReminderPrefs()
        _weightUnit.value = WeightUnit.KG
        _equipmentPlace.value = EquipmentPlace.ALL
        _scheduleMode.value = TrainingScheduleMode.FIXED_WEEK
    }

    private fun loadReminderPrefs(): ReminderPrefs {
        val raw = prefs.getString(KEY_REMINDERS, null) ?: return ReminderPrefs()
        return runCatching { json.decodeFromString<ReminderPrefs>(raw) }
            .getOrDefault(ReminderPrefs())
    }

    private fun loadHcPrefs(): HealthConnectSyncPrefs {
        val raw = prefs.getString(KEY_HC_PREFS, null) ?: return HealthConnectSyncPrefs()
        return runCatching { json.decodeFromString<HealthConnectSyncPrefs>(raw) }
            .getOrDefault(HealthConnectSyncPrefs())
    }

    private fun loadHcSources(): List<HealthConnectSourceSummary> {
        val raw = prefs.getString(KEY_HC_SOURCES, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<HealthConnectSourceSummary>>(raw) }
            .getOrDefault(emptyList())
    }

    private fun loadGoals(): UserGoals {
        val raw = prefs.getString(KEY_GOALS, null) ?: return UserGoals()
        return runCatching { json.decodeFromString<UserGoals>(raw) }.getOrDefault(UserGoals())
    }

    private fun loadPairedDevice(): PairedDeviceInfo? {
        val raw = prefs.getString(KEY_PAIRED_DEVICE, null) ?: return null
        return runCatching { json.decodeFromString<PairedDeviceInfo>(raw) }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "qore_health_local_prefs"
        private const val KEY_DEMO_MODE = "demo_mode_enabled"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color_enabled"
        private const val KEY_GOALS = "user_goals_json"
        private const val KEY_PAIRED_DEVICE = "paired_device_json"
        private const val KEY_BG_SYNC = "bg_sync_enabled"
        private const val KEY_ONBOARDING_DONE = "onboarding_completed"
        private const val KEY_HC_PREFS = "hc_sync_prefs_json"
        private const val KEY_HC_CALORIE_MODE = "hc_resolved_calorie_mode"
        private const val KEY_HC_SOURCES = "hc_sources_json"
        private const val KEY_REMINDERS = "reminder_prefs_json"
        private const val KEY_WEIGHT_UNIT = "gym_weight_unit"
        private const val KEY_EQUIPMENT_PLACE = "gym_equipment_place"
        private const val KEY_SCHEDULE_MODE = "gym_schedule_mode"
    }
}
