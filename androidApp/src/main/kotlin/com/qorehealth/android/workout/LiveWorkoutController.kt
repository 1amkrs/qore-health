package com.qorehealth.android.workout

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.qorehealth.android.widget.QoreWidgetProvider
import com.qorehealth.core.domain.model.DataSource
import com.qorehealth.core.domain.model.GpsStatus
import com.qorehealth.core.domain.model.LiveWorkoutPhase
import com.qorehealth.core.domain.model.LiveWorkoutState
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.WorkoutCategory
import com.qorehealth.core.domain.model.WorkoutDetail
import com.qorehealth.core.domain.model.WorkoutGoal
import com.qorehealth.core.domain.model.WorkoutSession
import com.qorehealth.core.domain.model.WorkoutSplit
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

class LiveWorkoutController(
    private val context: Context,
    private val healthRepo: HealthRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    private val _state = MutableStateFlow(LiveWorkoutState())
    val state: StateFlow<LiveWorkoutState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var countdownJob: Job? = null
    private var gpsListening = false
    private var stepsListening = false
    private var stepSegmentBaseline: Float? = null
    private var lastPersistedElapsedMs = 0L
    private var lastAcceptedRoutePoint: RoutePoint? = null
    private val recentPaceWindow = ArrayDeque<RoutePoint>()

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            onNewLocation(location)
        }

        override fun onProviderDisabled(provider: String) {
            if (_state.value.trackGps && _state.value.phase == LiveWorkoutPhase.RUNNING) {
                _state.value = _state.value.copy(gpsStatus = GpsStatus.UNAVAILABLE)
            }
        }

        override fun onProviderEnabled(provider: String) {
            if (_state.value.trackGps && _state.value.phase == LiveWorkoutPhase.RUNNING) {
                _state.value = _state.value.copy(gpsStatus = GpsStatus.SEARCHING)
            }
        }
    }

    private val stepListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val value = event?.values?.firstOrNull() ?: return
            val cur = _state.value
            if (cur.phase != LiveWorkoutPhase.RUNNING || !cur.trackSteps) return
            val baseline = stepSegmentBaseline
            if (baseline == null) {
                stepSegmentBaseline = value
                return
            }
            val delta = (value - baseline).roundToInt()
            if (delta > 0) {
                stepSegmentBaseline = value
                _state.value = cur.copy(steps = cur.steps + delta)
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    init {
        restoreDraftIfPresent()
    }

    fun hasStepSensor(): Boolean = stepSensor != null

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasActivityRecognitionPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canStartForegroundLocation(trackGps: Boolean): Boolean =
        trackGps && hasLocationPermission()

    fun canStartForegroundHealth(trackSteps: Boolean): Boolean =
        trackSteps && hasStepSensor() && hasActivityRecognitionPermission()

    fun startWorkout(
        category: WorkoutCategory,
        goal: WorkoutGoal,
        trackGps: Boolean,
        trackSteps: Boolean,
        useCountdown: Boolean
    ) {
        stopAllTracking()
        val effectiveGps = category.isOutdoor && trackGps && hasLocationPermission()
        val effectiveSteps = trackSteps && hasStepSensor() && hasActivityRecognitionPermission()
        val initialGpsStatus = when {
            !trackGps || !category.isOutdoor -> GpsStatus.OFF
            !hasLocationPermission() -> GpsStatus.DENIED
            locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) != true -> GpsStatus.UNAVAILABLE
            else -> GpsStatus.SEARCHING
        }

        lastAcceptedRoutePoint = null
        recentPaceWindow.clear()
        lastPersistedElapsedMs = 0L

        if (useCountdown) {
            _state.value = LiveWorkoutState(
                phase = LiveWorkoutPhase.COUNTDOWN,
                countdownSeconds = 3,
                category = category,
                goal = goal,
                trackGps = effectiveGps,
                trackSteps = effectiveSteps,
                gpsStatus = initialGpsStatus
            )
            countdownJob = scope.launch {
                for (sec in 3 downTo 1) {
                    _state.value = _state.value.copy(countdownSeconds = sec)
                    delay(900L)
                }
                beginRunning()
            }
        } else {
            _state.value = LiveWorkoutState(
                phase = LiveWorkoutPhase.COUNTDOWN,
                countdownSeconds = 0,
                category = category,
                goal = goal,
                trackGps = effectiveGps,
                trackSteps = effectiveSteps,
                gpsStatus = initialGpsStatus
            )
            beginRunning()
        }
    }

    fun skipCountdown() {
        if (_state.value.phase != LiveWorkoutPhase.COUNTDOWN) return
        countdownJob?.cancel()
        countdownJob = null
        beginRunning()
    }

    private fun beginRunning() {
        val cur = _state.value
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        _state.value = cur.copy(
            phase = LiveWorkoutPhase.RUNNING,
            countdownSeconds = 0,
            startedAtEpochMs = nowWall,
            startedAtElapsedMs = nowElapsed,
            pausedTotalMs = 0L,
            pausedAtElapsedMs = null,
            elapsedMs = 0L
        )
        startSensorsForRunning()
        startTicker()
        persistDraft()
        syncTrackingService()
    }

    fun pause() {
        val cur = _state.value
        if (cur.phase != LiveWorkoutPhase.RUNNING) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsed = HealthMath.activeElapsedMs(cur.startedAtElapsedMs, cur.pausedTotalMs, null, nowElapsed, isStarted = cur.startedAtEpochMs > 0L)
        stopSensors()
        tickerJob?.cancel()
        tickerJob = null
        _state.value = cur.copy(
            phase = LiveWorkoutPhase.PAUSED,
            pausedAtElapsedMs = nowElapsed,
            elapsedMs = elapsed,
            currentPaceSecPerKm = null
        )
        persistDraft()
        syncTrackingService()
    }

    fun resume() {
        val cur = _state.value
        if (cur.phase != LiveWorkoutPhase.PAUSED) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val pausedAt = cur.pausedAtElapsedMs ?: nowElapsed
        val addedPause = (nowElapsed - pausedAt).coerceAtLeast(0L)
        // Break route continuity across pauses by clearing last accepted point for speed jump checks
        // while keeping distance intact.
        lastAcceptedRoutePoint = null
        recentPaceWindow.clear()
        _state.value = cur.copy(
            phase = LiveWorkoutPhase.RUNNING,
            pausedTotalMs = cur.pausedTotalMs + addedPause,
            pausedAtElapsedMs = null
        )
        startSensorsForRunning()
        startTicker()
        persistDraft()
        syncTrackingService()
    }

    fun togglePause() {
        when (_state.value.phase) {
            LiveWorkoutPhase.RUNNING -> pause()
            LiveWorkoutPhase.PAUSED -> resume()
            else -> Unit
        }
    }

    fun recordLap(): Boolean {
        val cur = _state.value
        if (cur.phase != LiveWorkoutPhase.RUNNING && cur.phase != LiveWorkoutPhase.PAUSED) return false
        val nowElapsed = SystemClock.elapsedRealtime()
        val currentElapsed = HealthMath.activeElapsedMs(
            cur.startedAtElapsedMs,
            cur.pausedTotalMs,
            cur.pausedAtElapsedMs,
            nowElapsed,
            isStarted = cur.startedAtEpochMs > 0L
        )
        val splitDuration = (currentElapsed - cur.lastLapElapsedMs).coerceAtLeast(0L)
        if (splitDuration < 1_000L) return false
        val splitDistance = if (cur.trackGps) {
            (cur.distanceMeters - cur.lastLapDistanceMeters).coerceAtLeast(0.0)
        } else {
            null
        }
        val splitPace = splitDistance?.let { HealthMath.computePaceSecPerKm(it, splitDuration) }
        val newSplit = WorkoutSplit(
            index = cur.splits.size + 1,
            durationMs = splitDuration,
            distanceMeters = splitDistance,
            avgPaceSecPerKm = splitPace,
            isAutoKm = false
        )
        _state.value = cur.copy(
            elapsedMs = currentElapsed,
            splits = cur.splits + newSplit,
            lastLapElapsedMs = currentElapsed,
            lastLapDistanceMeters = cur.distanceMeters
        )
        persistDraft()
        return true
    }

    fun toggleScreenLock() {
        val cur = _state.value
        if (!cur.isActive) return
        _state.value = cur.copy(screenLocked = !cur.screenLocked)
    }

    fun recordHeartRateSample(bpm: Int) {
        if (bpm !in 30..240) return
        val cur = _state.value
        if (cur.phase != LiveWorkoutPhase.RUNNING) return
        val updatedSamples = if (cur.heartRateSamplesBpm.size >= MAX_HR_SAMPLES) {
            cur.heartRateSamplesBpm.drop(1) + bpm
        } else {
            cur.heartRateSamplesBpm + bpm
        }
        val avg = updatedSamples.average().roundToInt()
        val max = maxOf(cur.maxHeartRateBpm ?: bpm, bpm)
        _state.value = cur.copy(
            liveHeartRateBpm = bpm,
            avgHeartRateBpm = avg,
            maxHeartRateBpm = max,
            heartRateSamplesBpm = updatedSamples
        )
    }

    fun finishToSummary() {
        val cur = _state.value
        if (cur.phase != LiveWorkoutPhase.RUNNING && cur.phase != LiveWorkoutPhase.PAUSED) return
        val nowElapsed = SystemClock.elapsedRealtime()
        val finalElapsed = HealthMath.activeElapsedMs(
            cur.startedAtElapsedMs,
            cur.pausedTotalMs,
            cur.pausedAtElapsedMs,
            nowElapsed,
            isStarted = cur.startedAtEpochMs > 0L
        )
        stopAllTracking()
        val avgPace = if (cur.trackGps) HealthMath.computePaceSecPerKm(cur.distanceMeters, finalElapsed) else null
        _state.value = cur.copy(
            phase = LiveWorkoutPhase.SUMMARY,
            elapsedMs = finalElapsed,
            pausedAtElapsedMs = nowElapsed,
            currentPaceSecPerKm = null,
            avgPaceSecPerKm = avgPace,
            screenLocked = false
        )
        persistDraft()
        stopTrackingService()
    }

    suspend fun saveSummary(title: String, caloriesKcal: Int?): WorkoutSession? {
        val cur = _state.value
        if (cur.phase != LiveWorkoutPhase.SUMMARY) return null
        val tz = TimeZone.currentSystemDefault()
        val workoutId = "live-workout-${cur.startedAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis()}"
        val durationMin = ((cur.elapsedMs / 60_000.0).roundToInt()).coerceAtLeast(1)
        val distance = cur.distanceMeters.takeIf { cur.trackGps && it >= 10.0 }
        val avgPace = distance?.let { HealthMath.computePaceSecPerKm(it, cur.elapsedMs) }
        val session = WorkoutSession(
            id = workoutId,
            title = title.trim().ifBlank { cur.category.displayName },
            category = cur.category.displayName,
            startEpochMs = cur.startedAtEpochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            durationMinutes = durationMin,
            distanceMeters = distance,
            caloriesKcal = caloriesKcal?.takeIf { it > 0 },
            avgHeartRateBpm = cur.avgHeartRateBpm ?: cur.liveHeartRateBpm,
            timeZoneId = tz.id,
            source = DataSource.MANUAL
        )
        healthRepo.upsertWorkout(session)
        val hasDetail = cur.steps > 0 || avgPace != null || cur.splits.isNotEmpty() || cur.routePoints.size >= 2
        if (hasDetail) {
            healthRepo.upsertWorkoutDetail(
                WorkoutDetail(
                    workoutId = workoutId,
                    steps = cur.steps.takeIf { it > 0 },
                    avgPaceSecPerKm = avgPace,
                    splits = cur.splits,
                    routePoints = cur.routePoints
                )
            )
        }
        clearDraft()
        _state.value = LiveWorkoutState()
        QoreWidgetProvider.refreshAll(context)
        return session
    }

    fun discardWorkout() {
        stopAllTracking()
        stopTrackingService()
        clearDraft()
        _state.value = LiveWorkoutState()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (_state.value.phase == LiveWorkoutPhase.RUNNING) {
                val cur = _state.value
                val nowElapsed = SystemClock.elapsedRealtime()
                val elapsed = HealthMath.activeElapsedMs(cur.startedAtElapsedMs, cur.pausedTotalMs, null, nowElapsed, isStarted = cur.startedAtEpochMs > 0L)
                val avgPace = if (cur.trackGps) HealthMath.computePaceSecPerKm(cur.distanceMeters, elapsed) else null
                _state.value = cur.copy(elapsedMs = elapsed, avgPaceSecPerKm = avgPace)
                if (elapsed - lastPersistedElapsedMs >= 5_000L) {
                    lastPersistedElapsedMs = elapsed
                    persistDraft()
                }
                delay(1_000L)
            }
        }
    }

    private fun startSensorsForRunning() {
        val cur = _state.value
        if (cur.trackGps && hasLocationPermission() && !gpsListening) {
            val lm = locationManager
            if (lm != null && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                runCatching {
                    lm.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        1_500L,
                        2f,
                        locationListener,
                        Looper.getMainLooper()
                    )
                    gpsListening = true
                    _state.value = _state.value.copy(gpsStatus = GpsStatus.SEARCHING)
                }.onFailure {
                    _state.value = _state.value.copy(gpsStatus = GpsStatus.UNAVAILABLE)
                }
            } else {
                _state.value = _state.value.copy(gpsStatus = GpsStatus.UNAVAILABLE)
            }
        }
        if (cur.trackSteps && stepSensor != null && hasActivityRecognitionPermission() && !stepsListening) {
            stepSegmentBaseline = null
            sensorManager?.registerListener(stepListener, stepSensor, SensorManager.SENSOR_DELAY_UI)
            stepsListening = true
        }
    }

    private fun onNewLocation(location: Location) {
        val cur = _state.value
        if (cur.phase != LiveWorkoutPhase.RUNNING || !cur.trackGps) return
        val point = RoutePoint(
            latitude = location.latitude,
            longitude = location.longitude,
            epochMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else 999f
        )
        val prev = lastAcceptedRoutePoint
        val maxSpeed = cur.category.maxSpeedMps.takeIf { it > 0.0 } ?: 15.0
        if (!HealthMath.isPlausibleRouteStep(prev, point, maxAccuracyMeters = 25f, maxSpeedMps = maxSpeed)) {
            if (point.accuracyMeters in 0.1f..25f && cur.gpsStatus != GpsStatus.LOCKED) {
                _state.value = cur.copy(gpsStatus = GpsStatus.LOCKED)
            }
            return
        }

        val addedDist = if (prev != null) {
            HealthMath.haversineMeters(prev.latitude, prev.longitude, point.latitude, point.longitude)
        } else {
            0.0
        }
        lastAcceptedRoutePoint = point
        recentPaceWindow.addLast(point)
        val paceCutoff = point.epochMs - 60_000L
        while (recentPaceWindow.isNotEmpty() && recentPaceWindow.first().epochMs < paceCutoff) {
            recentPaceWindow.removeFirst()
        }
        val updatedPoints = if (cur.routePoints.size < MAX_ROUTE_POINTS) {
            cur.routePoints + point
        } else {
            cur.routePoints
        }
        val newDistance = cur.distanceMeters + addedDist
        val nowElapsed = SystemClock.elapsedRealtime()
        val elapsed = HealthMath.activeElapsedMs(cur.startedAtElapsedMs, cur.pausedTotalMs, null, nowElapsed, isStarted = cur.startedAtEpochMs > 0L)
        val rollingPace = HealthMath.computeRecentPaceSecPerKm(recentPaceWindow.toList())
        val avgPace = HealthMath.computePaceSecPerKm(newDistance, elapsed)

        var newSplits = cur.splits
        var newAutoKmCount = cur.autoKmCount
        var newLastLapElapsed = cur.lastLapElapsedMs
        var newLastLapDist = cur.lastLapDistanceMeters
        val targetNextKm = (cur.autoKmCount + 1) * 1_000.0
        if (newDistance >= targetNextKm) {
            val splitDuration = (elapsed - cur.lastLapElapsedMs).coerceAtLeast(1_000L)
            val splitDist = (newDistance - cur.lastLapDistanceMeters).coerceAtLeast(1.0)
            newAutoKmCount++
            newSplits = newSplits + WorkoutSplit(
                index = newSplits.size + 1,
                durationMs = splitDuration,
                distanceMeters = splitDist,
                avgPaceSecPerKm = HealthMath.computePaceSecPerKm(splitDist, splitDuration),
                isAutoKm = true
            )
            newLastLapElapsed = elapsed
            newLastLapDist = newDistance
        }

        _state.value = cur.copy(
            gpsStatus = GpsStatus.LOCKED,
            distanceMeters = newDistance,
            routePoints = updatedPoints,
            elapsedMs = elapsed,
            currentPaceSecPerKm = rollingPace,
            avgPaceSecPerKm = avgPace,
            splits = newSplits,
            autoKmCount = newAutoKmCount,
            lastLapElapsedMs = newLastLapElapsed,
            lastLapDistanceMeters = newLastLapDist
        )
    }

    private fun stopSensors() {
        if (gpsListening) {
            runCatching { locationManager?.removeUpdates(locationListener) }
            gpsListening = false
        }
        if (stepsListening) {
            runCatching { sensorManager?.unregisterListener(stepListener) }
            stepsListening = false
            stepSegmentBaseline = null
        }
    }

    private fun stopAllTracking() {
        countdownJob?.cancel()
        countdownJob = null
        tickerJob?.cancel()
        tickerJob = null
        stopSensors()
    }

    private fun syncTrackingService() {
        val cur = _state.value
        val canFgs = canStartForegroundLocation(cur.trackGps) || canStartForegroundHealth(cur.trackSteps)
        if (!canFgs) return
        val intent = Intent(context, WorkoutTrackingService::class.java).apply {
            action = WorkoutTrackingService.ACTION_SYNC
        }
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private fun stopTrackingService() {
        runCatching {
            context.stopService(Intent(context, WorkoutTrackingService::class.java))
        }
    }

    private fun persistDraft() {
        val cur = _state.value
        if (cur.phase == LiveWorkoutPhase.IDLE || cur.phase == LiveWorkoutPhase.COUNTDOWN) {
            clearDraft()
            return
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val pausedAtWall = cur.pausedAtElapsedMs?.let { nowWall - (nowElapsed - it) }
        val payload = DraftPayload(
            phase = cur.phase,
            category = cur.category,
            goal = cur.goal,
            trackGps = cur.trackGps,
            trackSteps = cur.trackSteps,
            startedAtEpochMs = cur.startedAtEpochMs,
            pausedTotalMs = cur.pausedTotalMs,
            pausedAtWallEpochMs = pausedAtWall,
            elapsedMs = cur.elapsedMs,
            distanceMeters = cur.distanceMeters,
            steps = cur.steps,
            liveHeartRateBpm = cur.liveHeartRateBpm,
            avgHeartRateBpm = cur.avgHeartRateBpm,
            maxHeartRateBpm = cur.maxHeartRateBpm,
            heartRateSamplesBpm = cur.heartRateSamplesBpm,
            splits = cur.splits,
            routePoints = cur.routePoints,
            lastLapElapsedMs = cur.lastLapElapsedMs,
            lastLapDistanceMeters = cur.lastLapDistanceMeters,
            autoKmCount = cur.autoKmCount
        )
        runCatching {
            prefs.edit().putString(KEY_DRAFT, json.encodeToString(payload)).apply()
        }
    }

    private fun restoreDraftIfPresent() {
        val raw = prefs.getString(KEY_DRAFT, null) ?: return
        val draft = runCatching { json.decodeFromString<DraftPayload>(raw) }.getOrNull() ?: return
        if (draft.phase == LiveWorkoutPhase.IDLE || draft.phase == LiveWorkoutPhase.COUNTDOWN) return

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val startedElapsed = nowElapsed - (nowWall - draft.startedAtEpochMs).coerceAtLeast(0L)
        val pausedAtElapsed = draft.pausedAtWallEpochMs?.let {
            nowElapsed - (nowWall - it).coerceAtLeast(0L)
        }
        val elapsed = if (draft.phase == LiveWorkoutPhase.SUMMARY) {
            draft.elapsedMs
        } else {
            HealthMath.activeElapsedMs(startedElapsed, draft.pausedTotalMs, pausedAtElapsed, nowElapsed, isStarted = true)
        }
        val avgPace = if (draft.trackGps) HealthMath.computePaceSecPerKm(draft.distanceMeters, elapsed) else null

        _state.value = LiveWorkoutState(
            phase = draft.phase,
            category = draft.category,
            goal = draft.goal,
            trackGps = draft.trackGps && hasLocationPermission(),
            trackSteps = draft.trackSteps && hasStepSensor() && hasActivityRecognitionPermission(),
            gpsStatus = if (draft.trackGps && hasLocationPermission()) GpsStatus.SEARCHING else GpsStatus.OFF,
            startedAtEpochMs = draft.startedAtEpochMs,
            startedAtElapsedMs = startedElapsed,
            pausedTotalMs = draft.pausedTotalMs,
            pausedAtElapsedMs = pausedAtElapsed,
            elapsedMs = elapsed,
            distanceMeters = draft.distanceMeters,
            avgPaceSecPerKm = avgPace,
            steps = draft.steps,
            liveHeartRateBpm = draft.liveHeartRateBpm,
            avgHeartRateBpm = draft.avgHeartRateBpm,
            maxHeartRateBpm = draft.maxHeartRateBpm,
            heartRateSamplesBpm = draft.heartRateSamplesBpm,
            splits = draft.splits,
            routePoints = draft.routePoints,
            lastLapElapsedMs = draft.lastLapElapsedMs,
            lastLapDistanceMeters = draft.lastLapDistanceMeters,
            autoKmCount = draft.autoKmCount
        )
        if (draft.phase == LiveWorkoutPhase.RUNNING) {
            startSensorsForRunning()
            startTicker()
            syncTrackingService()
        }
    }

    private fun clearDraft() {
        prefs.edit().remove(KEY_DRAFT).apply()
    }

    @Serializable
    private data class DraftPayload(
        val phase: LiveWorkoutPhase,
        val category: WorkoutCategory,
        val goal: WorkoutGoal,
        val trackGps: Boolean,
        val trackSteps: Boolean,
        val startedAtEpochMs: Long,
        val pausedTotalMs: Long,
        val pausedAtWallEpochMs: Long?,
        val elapsedMs: Long,
        val distanceMeters: Double,
        val steps: Int,
        val liveHeartRateBpm: Int? = null,
        val avgHeartRateBpm: Int? = null,
        val maxHeartRateBpm: Int? = null,
        val heartRateSamplesBpm: List<Int> = emptyList(),
        val splits: List<WorkoutSplit>,
        val routePoints: List<RoutePoint>,
        val lastLapElapsedMs: Long,
        val lastLapDistanceMeters: Double,
        val autoKmCount: Int
    )

    companion object {
        private const val PREFS_NAME = "qore_live_workout_draft"
        private const val KEY_DRAFT = "active_draft_json"
        private const val MAX_ROUTE_POINTS = 7_200
        private const val MAX_HR_SAMPLES = 180
    }
}
