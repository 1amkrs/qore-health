package com.qorehealth.android.workout

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.qorehealth.android.data.GymExtrasPrefs
import com.qorehealth.android.widget.QoreWidgetProvider
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.LiveGymSessionState
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutSetLog
import com.qorehealth.core.domain.repository.GymRepository
import com.qorehealth.core.domain.usecase.GymCalculators
import com.qorehealth.core.domain.usecase.GymMath
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

class LiveGymController(
    private val context: Context,
    private val gymRepo: GymRepository,
    private val extrasPrefs: GymExtrasPrefs? = null,
    private val voiceCoach: RestVoiceCoach? = null
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(LiveGymSessionState())
    val state: StateFlow<LiveGymSessionState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var restJob: Job? = null
    private var lastPersistedMs = 0L
    private var announcedTenSec = false

    init {
        restoreDraftIfPresent()
    }

    fun startFromRoutine(
        routine: RoutineDef,
        catalog: List<ExerciseDef>,
        history: List<GymSessionRecord>
    ) {
        val byId = catalog.associateBy { it.id }
        val entries = routine.exercises.mapNotNull { target ->
            val ex = byId[target.exerciseId] ?: return@mapNotNull null
            buildEntryWithHistory(ex, target.targetSets, target.targetReps, target.restSeconds, history)
        }
        beginSession(
            title = routine.name,
            routineId = routine.id,
            entries = entries
        )
    }

    fun startFromExercises(
        title: String,
        exercises: List<ExerciseDef>,
        history: List<GymSessionRecord>,
        defaultSets: Int = 3,
        defaultReps: Int = 10,
        defaultRestSeconds: Int = 90
    ) {
        val entries = exercises.map { ex ->
            buildEntryWithHistory(ex, defaultSets, defaultReps, defaultRestSeconds, history)
        }
        beginSession(title = title, routineId = null, entries = entries)
    }

    fun startEmpty(title: String = "Strength session") {
        beginSession(title = title, routineId = null, entries = emptyList())
    }

    private fun buildEntryWithHistory(
        ex: ExerciseDef,
        setsCount: Int,
        defaultReps: Int,
        restSeconds: Int,
        history: List<GymSessionRecord>
    ): ExerciseLogEntry {
        val lastSets = history
            .sortedByDescending { it.startedAtEpochMs }
            .firstNotNullOfOrNull { s -> s.entries.firstOrNull { it.exerciseId == ex.id } }
            ?.sets
            ?.filter { it.completed }
            .orEmpty()
        val deloadPct = extrasPrefs?.deloadPercent?.value ?: 0
        val sets = (1..setsCount.coerceAtLeast(1)).map { idx ->
            val prev = lastSets.getOrNull(idx - 1) ?: lastSets.lastOrNull()
            val rawWeight = prev?.weightKg ?: 0.0
            val finalWeight = if (deloadPct > 0 && rawWeight > 0.0) {
                GymCalculators.deloadWeightKg(rawWeight, deloadPct, WeightUnit.KG)
            } else rawWeight
            WorkoutSetLog(
                setNumber = idx,
                type = SetType.WORKING,
                reps = prev?.reps ?: defaultReps,
                weightKg = finalWeight,
                completed = false
            )
        }
        return ExerciseLogEntry(
            exerciseId = ex.id,
            exerciseName = ex.name,
            primaryMuscle = ex.primaryMuscle,
            sets = sets,
            restSeconds = restSeconds
        )
    }

    private fun beginSession(
        title: String,
        routineId: String?,
        entries: List<ExerciseLogEntry>
    ) {
        stopTimers()
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        lastPersistedMs = 0L
        _state.value = LiveGymSessionState(
            isActive = true,
            isPaused = false,
            routineId = routineId,
            title = title,
            startedAtEpochMs = nowWall,
            startedAtElapsedMs = nowElapsed,
            pausedTotalMs = 0L,
            pausedAtElapsedMs = null,
            elapsedMs = 0L,
            entries = entries,
            activeExerciseIndex = 0,
            defaultRestSeconds = entries.firstOrNull()?.restSeconds ?: 90,
            restRemainingSeconds = 0,
            restTotalSeconds = entries.firstOrNull()?.restSeconds ?: 90,
            restRunning = false
        )
        startTicker()
        persistDraft()
    }

    fun togglePause() {
        val cur = _state.value
        if (!cur.isActive) return
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!cur.isPaused) {
            val elapsed = HealthMath.activeElapsedMs(cur.startedAtElapsedMs, cur.pausedTotalMs, null, nowElapsed, isStarted = cur.isActive)
            tickerJob?.cancel()
            tickerJob = null
            _state.value = cur.copy(isPaused = true, pausedAtElapsedMs = nowElapsed, elapsedMs = elapsed)
        } else {
            val pausedAt = cur.pausedAtElapsedMs ?: nowElapsed
            val added = (nowElapsed - pausedAt).coerceAtLeast(0L)
            _state.value = cur.copy(isPaused = false, pausedAtElapsedMs = null, pausedTotalMs = cur.pausedTotalMs + added)
            startTicker()
        }
        persistDraft()
    }

    fun selectExercise(index: Int) {
        val cur = _state.value
        if (index in cur.entries.indices) {
            _state.value = cur.copy(activeExerciseIndex = index)
            persistDraft()
        }
    }

    fun addExercise(exercise: ExerciseDef, history: List<GymSessionRecord>) {
        val cur = _state.value
        if (!cur.isActive) return
        val entry = buildEntryWithHistory(exercise, 3, 10, cur.defaultRestSeconds, history)
        val updated = cur.entries + entry
        _state.value = cur.copy(entries = updated, activeExerciseIndex = updated.lastIndex)
        persistDraft()
    }

    fun swapExercise(index: Int, replacement: ExerciseDef, history: List<GymSessionRecord>) {
        val cur = _state.value
        if (index !in cur.entries.indices) return
        val old = cur.entries[index]
        val fresh = buildEntryWithHistory(replacement, old.sets.size.coerceAtLeast(1), 10, old.restSeconds, history)
        val updated = cur.entries.toMutableList().apply { set(index, fresh) }
        _state.value = cur.copy(entries = updated)
        persistDraft()
    }

    fun removeExercise(index: Int) {
        val cur = _state.value
        if (index !in cur.entries.indices) return
        val removingActive = index == cur.activeExerciseIndex
        val updated = cur.entries.toMutableList().apply { removeAt(index) }
        val newIdx = cur.activeExerciseIndex.coerceIn(0, (updated.size - 1).coerceAtLeast(0))
        _state.value = cur.copy(entries = updated, activeExerciseIndex = newIdx)
        if (removingActive && cur.restRunning) {
            skipRest()
        } else {
            persistDraft()
        }
    }

    fun addSet(exerciseIndex: Int) {
        val cur = _state.value
        val entry = cur.entries.getOrNull(exerciseIndex) ?: return
        val last = entry.sets.lastOrNull()
        val newSet = WorkoutSetLog(
            setNumber = entry.sets.size + 1,
            type = SetType.WORKING,
            reps = last?.reps ?: 8,
            weightKg = last?.weightKg ?: 0.0,
            completed = false
        )
        val updatedEntries = cur.entries.toMutableList().apply {
            set(exerciseIndex, entry.copy(sets = entry.sets + newSet))
        }
        _state.value = cur.copy(entries = updatedEntries)
        persistDraft()
    }

    fun removeSet(exerciseIndex: Int, setIndex: Int) {
        val cur = _state.value
        val entry = cur.entries.getOrNull(exerciseIndex) ?: return
        if (setIndex !in entry.sets.indices || entry.sets.size <= 1) return
        val remaining = entry.sets.toMutableList().apply { removeAt(setIndex) }
            .mapIndexed { i, s -> s.copy(setNumber = i + 1) }
        val updatedEntries = cur.entries.toMutableList().apply {
            set(exerciseIndex, entry.copy(sets = remaining))
        }
        _state.value = cur.copy(entries = updatedEntries)
        persistDraft()
    }

    fun updateSet(
        exerciseIndex: Int,
        setIndex: Int,
        reps: Int? = null,
        weightKg: Double? = null,
        type: SetType? = null,
        rpe: Float? = null,
        clearRpe: Boolean = false
    ) {
        val cur = _state.value
        val entry = cur.entries.getOrNull(exerciseIndex) ?: return
        val old = entry.sets.getOrNull(setIndex) ?: return
        val updatedSet = old.copy(
            reps = (reps ?: old.reps).coerceIn(0, 999),
            weightKg = (weightKg ?: old.weightKg).coerceIn(0.0, 999.0),
            type = type ?: old.type,
            rpe = if (clearRpe) null else (rpe ?: old.rpe)
        )
        val updatedSets = entry.sets.toMutableList().apply { set(setIndex, updatedSet) }
        val updatedEntries = cur.entries.toMutableList().apply {
            set(exerciseIndex, entry.copy(sets = updatedSets))
        }
        _state.value = cur.copy(entries = updatedEntries)
        persistDraft()
    }

    fun toggleSupersetWithPrevious(exerciseIndex: Int) {
        val cur = _state.value
        if (exerciseIndex <= 0 || exerciseIndex !in cur.entries.indices) return
        val prev = cur.entries[exerciseIndex - 1]
        val entry = cur.entries[exerciseIndex]
        val updated = cur.entries.toMutableList()
        if (entry.supersetGroupId != null && entry.supersetGroupId == prev.supersetGroupId) {
            updated[exerciseIndex] = entry.copy(supersetGroupId = null)
        } else {
            val groupId = prev.supersetGroupId ?: ((cur.entries.mapNotNull { it.supersetGroupId }.maxOrNull() ?: 0) + 1)
            updated[exerciseIndex - 1] = prev.copy(supersetGroupId = groupId)
            updated[exerciseIndex] = entry.copy(supersetGroupId = groupId)
        }
        _state.value = cur.copy(entries = updated)
        persistDraft()
    }

    fun refreshOnResume() {
        val cur = _state.value
        if (!cur.isActive) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsed = HealthMath.activeElapsedMs(cur.startedAtElapsedMs, cur.pausedTotalMs, cur.pausedAtElapsedMs, nowElapsed, isStarted = true)
        val endMs = cur.restEndsAtElapsedMs
        if (cur.restRunning && endMs != null) {
            val rem = ((endMs - nowElapsed + 999L) / 1_000L).toInt().coerceAtLeast(0)
            if (rem == 0) {
                RestTimerReceiver.cancel(context)
            }
            _state.value = cur.copy(
                elapsedMs = elapsed,
                restRemainingSeconds = rem,
                restRunning = rem > 0,
                restEndsAtElapsedMs = if (rem > 0) endMs else null,
                restEndsAtWallEpochMs = if (rem > 0) cur.restEndsAtWallEpochMs else null
            )
        } else {
            _state.value = cur.copy(elapsedMs = elapsed)
        }
    }

    fun toggleSetCompleted(
        exerciseIndex: Int,
        setIndex: Int,
        priorBest1RmKg: Double?
    ) {
        val cur = _state.value
        val entry = cur.entries.getOrNull(exerciseIndex) ?: return
        val old = entry.sets.getOrNull(setIndex) ?: return
        val nextDone = !old.completed
        val candidate = old.copy(completed = nextDone)
        val isPr = nextDone && GymMath.isNewPersonalRecord(candidate, priorBest1RmKg)
        val updatedSet = candidate.copy(isPr = isPr)
        val updatedSets = entry.sets.toMutableList().apply { set(setIndex, updatedSet) }
        val updatedEntries = cur.entries.toMutableList().apply {
            set(exerciseIndex, entry.copy(sets = updatedSets))
        }
        _state.value = cur.copy(entries = updatedEntries)
        if (nextDone) {
            // If this exercise is part of a superset pair, advance to the paired exercise first
            val ssId = entry.supersetGroupId
            val nextPartnerIdx = if (ssId != null) {
                cur.entries.indices.firstOrNull { it != exerciseIndex && cur.entries[it].supersetGroupId == ssId }
            } else null
            if (nextPartnerIdx != null && nextPartnerIdx > exerciseIndex) {
                _state.value = _state.value.copy(activeExerciseIndex = nextPartnerIdx)
            } else {
                startRestTimer(entry.restSeconds.coerceAtLeast(15))
            }
        }
        persistDraft()
    }

    fun startRestTimer(seconds: Int) {
        val dur = seconds.coerceIn(15, 600)
        val nowElapsed = SystemClock.elapsedRealtime()
        val endElapsed = nowElapsed + dur * 1_000L
        val endWall = System.currentTimeMillis() + dur * 1_000L
        val exName = _state.value.entries.getOrNull(_state.value.activeExerciseIndex)?.exerciseName ?: "next set"
        val customSound = extrasPrefs?.restSoundUri?.value
        announcedTenSec = false
        RestTimerReceiver.schedule(context, endWall, exName, customSound)
        voiceCoach?.speak("Rest $dur seconds", extrasPrefs?.voiceCoachEnabled?.value == true)
        _state.value = _state.value.copy(
            defaultRestSeconds = dur,
            restTotalSeconds = dur,
            restRemainingSeconds = dur,
            restEndsAtElapsedMs = endElapsed,
            restEndsAtWallEpochMs = endWall,
            restRunning = true
        )
        launchRestTicker()
        persistDraft()
    }

    private fun launchRestTicker() {
        restJob?.cancel()
        restJob = scope.launch {
            while (_state.value.restRunning) {
                delay(500L)
                val end = _state.value.restEndsAtElapsedMs ?: break
                val next = ((end - SystemClock.elapsedRealtime() + 999L) / 1_000L).toInt().coerceAtLeast(0)
                if (next == 10 && !announcedTenSec) {
                    announcedTenSec = true
                    voiceCoach?.speak("10 seconds left", extrasPrefs?.voiceCoachEnabled?.value == true)
                }
                _state.value = _state.value.copy(
                    restRemainingSeconds = next,
                    restRunning = next > 0,
                    restEndsAtElapsedMs = if (next > 0) end else null,
                    restEndsAtWallEpochMs = if (next > 0) _state.value.restEndsAtWallEpochMs else null
                )
                if (next == 0) {
                    // Cancel AlarmManager duplicate alert when countdown completes while in foreground.
                    RestTimerReceiver.cancel(context)
                    vibrateRestFinished()
                    voiceCoach?.speak("Time to lift", extrasPrefs?.voiceCoachEnabled?.value == true)
                    persistDraft()
                    break
                }
            }
        }
    }

    fun adjustRest(deltaSeconds: Int) {
        val cur = _state.value
        val base = if (cur.restRunning) cur.restRemainingSeconds else cur.defaultRestSeconds
        val updated = (base + deltaSeconds).coerceIn(15, 600)
        startRestTimer(updated)
    }

    fun skipRest() {
        restJob?.cancel()
        restJob = null
        RestTimerReceiver.cancel(context)
        _state.value = _state.value.copy(
            restRunning = false,
            restRemainingSeconds = 0,
            restEndsAtElapsedMs = null,
            restEndsAtWallEpochMs = null
        )
        persistDraft()
    }

    suspend fun finishSession(notes: String = ""): GymSessionRecord? {
        val cur = _state.value
        if (!cur.isActive) return null
        val totalSets = GymMath.completedWorkingSets(cur.entries)
        val completedEntries = cur.entries.filter { e -> e.sets.any { it.completed } }
        if (completedEntries.isEmpty()) return null
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsedMs = HealthMath.activeElapsedMs(cur.startedAtElapsedMs, cur.pausedTotalMs, cur.pausedAtElapsedMs, nowElapsed, isStarted = true)
        val totalVolume = GymMath.sessionVolumeKg(cur.entries)
        val prCount = cur.entries.sumOf { e -> e.sets.count { it.completed && it.isPr } }
        val durationMin = (elapsedMs / 60_000.0).roundToInt().coerceAtLeast(1)

        val record = GymSessionRecord(
            workoutId = "gym-${cur.startedAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis()}",
            title = cur.title.ifBlank { "Strength session" },
            startedAtEpochMs = cur.startedAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            durationMinutes = durationMin,
            entries = completedEntries,
            totalVolumeKg = totalVolume,
            totalSets = totalSets,
            prCount = prCount,
            notes = notes.trim(),
            routineId = cur.routineId
        )
        gymRepo.saveGymSession(record)
        RestTimerReceiver.cancel(context)
        stopTimers()
        clearDraft()
        _state.value = LiveGymSessionState()
        QoreWidgetProvider.refreshAll(context)
        return record
    }

    fun discardSession() {
        RestTimerReceiver.cancel(context)
        stopTimers()
        clearDraft()
        _state.value = LiveGymSessionState()
    }

    private fun vibrateRestFinished() {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createOneShot(240L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (_state.value.isActive && !_state.value.isPaused) {
                val cur = _state.value
                val elapsed = HealthMath.activeElapsedMs(cur.startedAtElapsedMs, cur.pausedTotalMs, null, SystemClock.elapsedRealtime(), isStarted = true)
                _state.value = cur.copy(elapsedMs = elapsed)
                if (elapsed - lastPersistedMs >= 5_000L) {
                    lastPersistedMs = elapsed
                    persistDraft()
                }
                delay(1_000L)
            }
        }
    }

    private fun stopTimers() {
        tickerJob?.cancel()
        tickerJob = null
        restJob?.cancel()
        restJob = null
    }

    private fun persistDraft() {
        val cur = _state.value
        if (!cur.isActive) {
            clearDraft()
            return
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val pausedAtWall = cur.pausedAtElapsedMs?.let { nowWall - (nowElapsed - it) }
        val payload = GymDraft(
            isPaused = cur.isPaused,
            routineId = cur.routineId,
            title = cur.title,
            startedAtEpochMs = cur.startedAtEpochMs,
            pausedTotalMs = cur.pausedTotalMs,
            pausedAtWallEpochMs = pausedAtWall,
            entries = cur.entries,
            activeExerciseIndex = cur.activeExerciseIndex,
            defaultRestSeconds = cur.defaultRestSeconds,
            restTotalSeconds = cur.restTotalSeconds,
            restEndsAtWallEpochMs = if (cur.restRunning) cur.restEndsAtWallEpochMs else null
        )
        runCatching {
            prefs.edit().putString(KEY_DRAFT, json.encodeToString(payload)).apply()
        }
    }

    private fun restoreDraftIfPresent() {
        val raw = prefs.getString(KEY_DRAFT, null) ?: return
        val draft = runCatching { json.decodeFromString<GymDraft>(raw) }.getOrNull() ?: return
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val startedElapsed = nowElapsed - (nowWall - draft.startedAtEpochMs).coerceAtLeast(0L)
        val pausedAtElapsed = draft.pausedAtWallEpochMs?.let {
            nowElapsed - (nowWall - it).coerceAtLeast(0L)
        }
        val elapsed = HealthMath.activeElapsedMs(startedElapsed, draft.pausedTotalMs, pausedAtElapsed, nowElapsed, isStarted = true)
        val restEndWall = draft.restEndsAtWallEpochMs
        val restRemSec = restEndWall?.let { ((it - nowWall + 999L) / 1_000L).toInt().coerceAtLeast(0) } ?: 0
        val restActive = restRemSec > 0
        val restEndElapsed = if (restActive) nowElapsed + (restEndWall!! - nowWall).coerceAtLeast(0L) else null
        _state.value = LiveGymSessionState(
            isActive = true,
            isPaused = draft.isPaused,
            routineId = draft.routineId,
            title = draft.title,
            startedAtEpochMs = draft.startedAtEpochMs,
            startedAtElapsedMs = startedElapsed,
            pausedTotalMs = draft.pausedTotalMs,
            pausedAtElapsedMs = pausedAtElapsed,
            elapsedMs = elapsed,
            entries = draft.entries,
            activeExerciseIndex = draft.activeExerciseIndex.coerceIn(0, (draft.entries.size - 1).coerceAtLeast(0)),
            defaultRestSeconds = draft.defaultRestSeconds,
            restRemainingSeconds = restRemSec,
            restTotalSeconds = draft.restTotalSeconds.coerceAtLeast(draft.defaultRestSeconds),
            restEndsAtElapsedMs = restEndElapsed,
            restEndsAtWallEpochMs = if (restActive) restEndWall else null,
            restRunning = restActive
        )
        if (!draft.isPaused) {
            startTicker()
        }
        if (restActive) {
            launchRestTicker()
        }
    }

    private fun clearDraft() {
        prefs.edit().remove(KEY_DRAFT).apply()
    }

    @Serializable
    private data class GymDraft(
        val isPaused: Boolean,
        val routineId: String?,
        val title: String,
        val startedAtEpochMs: Long,
        val pausedTotalMs: Long,
        val pausedAtWallEpochMs: Long?,
        val entries: List<ExerciseLogEntry>,
        val activeExerciseIndex: Int,
        val defaultRestSeconds: Int,
        val restTotalSeconds: Int = defaultRestSeconds,
        val restEndsAtWallEpochMs: Long? = null
    )

    companion object {
        private const val PREFS_NAME = "qore_live_gym_draft"
        private const val KEY_DRAFT = "gym_draft_json"
    }
}
