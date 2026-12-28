package com.qorehealth.android.data

import android.content.Context
import com.qorehealth.core.domain.model.EffortScale
import com.qorehealth.core.domain.usecase.BodyTrainingGoal
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local SharedPreferences store for expanded Workouts settings:
 * RPE/RIR scale, deload scaling %, custom rest alarm URI, voice coach,
 * active custom Place, fasting timer start, and optional Nutrition toggle (OFF by default).
 */
class GymExtrasPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("qore_gym_extras_prefs", Context.MODE_PRIVATE)

    private val _effortScale = MutableStateFlow(
        runCatching { EffortScale.valueOf(prefs.getString(KEY_EFFORT, EffortScale.RPE.name)!!) }
            .getOrDefault(EffortScale.RPE)
    )
    val effortScale: StateFlow<EffortScale> = _effortScale.asStateFlow()

    private val _deloadPercent = MutableStateFlow(prefs.getInt(KEY_DELOAD_PCT, 0))
    val deloadPercent: StateFlow<Int> = _deloadPercent.asStateFlow()

    private val _voiceCoachEnabled = MutableStateFlow(prefs.getBoolean(KEY_VOICE_COACH, false))
    val voiceCoachEnabled: StateFlow<Boolean> = _voiceCoachEnabled.asStateFlow()

    private val _restSoundUri = MutableStateFlow(prefs.getString(KEY_REST_SOUND, null))
    val restSoundUri: StateFlow<String?> = _restSoundUri.asStateFlow()

    private val _activePlaceId = MutableStateFlow(prefs.getString(KEY_ACTIVE_PLACE, null))
    val activePlaceId: StateFlow<String?> = _activePlaceId.asStateFlow()

    private val _nutritionEnabled = MutableStateFlow(prefs.getBoolean(KEY_NUTRITION_ENABLED, false))
    val nutritionEnabled: StateFlow<Boolean> = _nutritionEnabled.asStateFlow()

    private val _fastingStartMs = MutableStateFlow(prefs.getLong(KEY_FASTING_START, 0L).takeIf { it > 0L })
    val fastingStartMs: StateFlow<Long?> = _fastingStartMs.asStateFlow()

    private val _autoVitalsEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_VITALS, true))
    val autoVitalsEnabled: StateFlow<Boolean> = _autoVitalsEnabled.asStateFlow()

    private val _calcHeightCm = MutableStateFlow(prefs.getInt(KEY_CALC_HEIGHT_CM, 175).coerceIn(100, 250))
    val calcHeightCm: StateFlow<Int> = _calcHeightCm.asStateFlow()

    private val _calcAge = MutableStateFlow(prefs.getInt(KEY_CALC_AGE, 26).coerceIn(12, 110))
    val calcAge: StateFlow<Int> = _calcAge.asStateFlow()

    private val _calcIsMale = MutableStateFlow(prefs.getBoolean(KEY_CALC_IS_MALE, true))
    val calcIsMale: StateFlow<Boolean> = _calcIsMale.asStateFlow()

    private val _targetWeightKg = MutableStateFlow(
        if (prefs.contains(KEY_TARGET_WEIGHT_BITS)) {
            Double.fromBits(prefs.getLong(KEY_TARGET_WEIGHT_BITS, 0L))
                .takeIf { it.isFinite() && it in 25.0..250.0 }
        } else {
            null
        }
    )
    val targetWeightKg: StateFlow<Double?> = _targetWeightKg.asStateFlow()

    private val _trainingGoalOverride = MutableStateFlow(
        prefs.getString(KEY_TRAINING_GOAL_OVERRIDE, null)
            ?.let { raw -> runCatching { BodyTrainingGoal.valueOf(raw) }.getOrNull() }
    )
    val trainingGoalOverride: StateFlow<BodyTrainingGoal?> = _trainingGoalOverride.asStateFlow()

    private val _autoWeighInEnabled = MutableStateFlow(prefs.getBoolean(KEY_AUTO_WEIGH_IN, true))
    val autoWeighInEnabled: StateFlow<Boolean> = _autoWeighInEnabled.asStateFlow()

    private val _lastScaleAddress = MutableStateFlow(
        prefs.getString(KEY_LAST_SCALE_ADDRESS, null)?.takeIf { it.isNotBlank() }
    )
    val lastScaleAddress: StateFlow<String?> = _lastScaleAddress.asStateFlow()

    fun setAutoWeighInEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_WEIGH_IN, enabled).apply()
        _autoWeighInEnabled.value = enabled
    }

    fun setLastScaleAddress(address: String?) {
        val clean = address?.trim()?.takeIf { it.isNotBlank() }
        if (clean == null) prefs.edit().remove(KEY_LAST_SCALE_ADDRESS).apply()
        else prefs.edit().putString(KEY_LAST_SCALE_ADDRESS, clean).apply()
        _lastScaleAddress.value = clean
    }

    fun setTrainingGoalOverride(goal: BodyTrainingGoal?) {
        if (goal == null) {
            prefs.edit().remove(KEY_TRAINING_GOAL_OVERRIDE).apply()
        } else {
            prefs.edit().putString(KEY_TRAINING_GOAL_OVERRIDE, goal.name).apply()
        }
        _trainingGoalOverride.value = goal
    }

    fun setTargetWeightKg(kg: Double?) {
        val valid = kg?.takeIf { it.isFinite() }?.coerceIn(25.0, 250.0)
        if (valid == null) {
            prefs.edit().remove(KEY_TARGET_WEIGHT_BITS).apply()
            _targetWeightKg.value = null
        } else {
            val rounded = kotlin.math.round(valid * 10.0) / 10.0
            prefs.edit().putLong(KEY_TARGET_WEIGHT_BITS, rounded.toRawBits()).apply()
            _targetWeightKg.value = rounded
        }
    }

    fun setCalcProfile(heightCm: Int, age: Int, isMale: Boolean) {
        val h = heightCm.coerceIn(100, 250)
        val a = age.coerceIn(12, 110)
        prefs.edit()
            .putInt(KEY_CALC_HEIGHT_CM, h)
            .putInt(KEY_CALC_AGE, a)
            .putBoolean(KEY_CALC_IS_MALE, isMale)
            .apply()
        _calcHeightCm.value = h
        _calcAge.value = a
        _calcIsMale.value = isMale
    }

    fun setAutoVitalsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_VITALS, enabled).apply()
        _autoVitalsEnabled.value = enabled
    }

    fun getLastAutoVitalsCheckEpochMs(): Long = prefs.getLong(KEY_LAST_AUTO_VITALS, 0L)

    fun setLastAutoVitalsCheckEpochMs(epochMs: Long) {
        prefs.edit().putLong(KEY_LAST_AUTO_VITALS, epochMs).apply()
    }

    fun isAwardsSeeded(): Boolean = prefs.getBoolean(KEY_AWARDS_SEEDED, false)

    fun getSeenAwardIds(): Set<String> = prefs.getStringSet(KEY_SEEN_AWARDS, emptySet())?.toSet().orEmpty()

    fun markAwardsSeeded(initialUnlockedIds: Set<String>) {
        prefs.edit()
            .putBoolean(KEY_AWARDS_SEEDED, true)
            .putStringSet(KEY_SEEN_AWARDS, initialUnlockedIds.toHashSet())
            .apply()
    }

    fun markAwardSeen(id: String) {
        val next = getSeenAwardIds().toMutableSet().apply { add(id) }
        prefs.edit().putStringSet(KEY_SEEN_AWARDS, next).apply()
    }

    fun setEffortScale(scale: EffortScale) {
        prefs.edit().putString(KEY_EFFORT, scale.name).apply()
        _effortScale.value = scale
    }

    fun setDeloadPercent(percent: Int) {
        val clamped = percent.coerceIn(0, 50)
        prefs.edit().putInt(KEY_DELOAD_PCT, clamped).apply()
        _deloadPercent.value = clamped
    }

    fun setVoiceCoachEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE_COACH, enabled).apply()
        _voiceCoachEnabled.value = enabled
    }

    fun setRestSoundUri(uri: String?) {
        if (uri.isNullOrBlank()) prefs.edit().remove(KEY_REST_SOUND).apply()
        else prefs.edit().putString(KEY_REST_SOUND, uri).apply()
        _restSoundUri.value = uri?.takeIf { it.isNotBlank() }
    }

    fun setActivePlaceId(id: String?) {
        if (id.isNullOrBlank()) prefs.edit().remove(KEY_ACTIVE_PLACE).apply()
        else prefs.edit().putString(KEY_ACTIVE_PLACE, id).apply()
        _activePlaceId.value = id?.takeIf { it.isNotBlank() }
    }

    fun setNutritionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NUTRITION_ENABLED, enabled).apply()
        _nutritionEnabled.value = enabled
    }

    fun setFastingStartMs(epochMs: Long?) {
        if (epochMs == null || epochMs <= 0L) prefs.edit().remove(KEY_FASTING_START).apply()
        else prefs.edit().putLong(KEY_FASTING_START, epochMs).apply()
        _fastingStartMs.value = epochMs?.takeIf { it > 0L }
    }

    companion object {
        private const val KEY_EFFORT = "effort_scale"
        private const val KEY_DELOAD_PCT = "deload_percent"
        private const val KEY_VOICE_COACH = "voice_coach"
        private const val KEY_REST_SOUND = "rest_sound_uri"
        private const val KEY_ACTIVE_PLACE = "active_place_id"
        private const val KEY_NUTRITION_ENABLED = "nutrition_enabled"
        private const val KEY_FASTING_START = "fasting_start_ms"
        private const val KEY_AWARDS_SEEDED = "awards_seeded"
        private const val KEY_SEEN_AWARDS = "seen_award_ids"
        private const val KEY_AUTO_VITALS = "auto_vitals_enabled"
        private const val KEY_LAST_AUTO_VITALS = "last_auto_vitals_check_ms"
        private const val KEY_CALC_HEIGHT_CM = "calc_height_cm"
        private const val KEY_CALC_AGE = "calc_age"
        private const val KEY_CALC_IS_MALE = "calc_is_male"
        private const val KEY_TARGET_WEIGHT_BITS = "target_weight_kg_bits"
        private const val KEY_TRAINING_GOAL_OVERRIDE = "training_goal_override"
        private const val KEY_AUTO_WEIGH_IN = "auto_weigh_in_enabled"
        private const val KEY_LAST_SCALE_ADDRESS = "last_scale_address"
    }
}
