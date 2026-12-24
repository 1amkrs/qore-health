package com.qorehealth.android.data

import android.content.Context
import com.qorehealth.core.domain.model.PairedDeviceInfo
import com.qorehealth.core.domain.model.ThemeMode
import com.qorehealth.core.domain.model.UserGoals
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

    override suspend fun clearAllPreferences() {
        prefs.edit().clear().apply()
        _demoModeEnabled.value = false
        _themeMode.value = ThemeMode.SYSTEM
        _dynamicColorEnabled.value = true
        _userGoals.value = UserGoals()
        _pairedDevice.value = null
        _backgroundSyncEnabled.value = true
        _onboardingCompleted.value = false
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
    }
}
