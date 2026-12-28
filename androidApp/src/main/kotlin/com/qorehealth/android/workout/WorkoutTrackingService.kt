package com.qorehealth.android.workout

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.qorehealth.android.MainActivity
import com.qorehealth.android.R
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.core.domain.model.LiveWorkoutPhase
import com.qorehealth.core.domain.model.LiveWorkoutState
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

class WorkoutTrackingService : Service() {

    private val controller: LiveWorkoutController by inject()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> controller.pause()
            ACTION_RESUME -> controller.resume()
            ACTION_FINISH -> {
                controller.finishToSummary()
                stopSelf()
                return START_NOT_STICKY
            }
        }

        val current = controller.state.value
        val fgsType = computeAllowedForegroundTypes(current)
        if (fgsType == 0 || !current.isActive) {
            // Avoid ForegroundServiceDidNotStartInTimeException or SecurityException when permissions aren't granted
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = buildNotification(current)
        val started = runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.isSuccess
        if (!started) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (collectJob == null) {
            collectJob = serviceScope.launch {
                val nm = getSystemService(NotificationManager::class.java)
                controller.state.collectLatest { st ->
                    if (!st.isActive || st.phase == LiveWorkoutPhase.SUMMARY) {
                        ServiceCompat.stopForeground(this@WorkoutTrackingService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        nm?.notify(NOTIFICATION_ID, buildNotification(st))
                    }
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        collectJob?.cancel()
        collectJob = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun computeAllowedForegroundTypes(state: LiveWorkoutState): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        var mask = 0
        if (controller.canStartForegroundLocation(state.trackGps)) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            controller.canStartForegroundHealth(state.trackSteps)
        ) {
            mask = mask or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        }
        return mask
    }

    private fun buildNotification(state: LiveWorkoutState): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_WORKOUT, true)
        }
        val openPending = PendingIntent.getActivity(
            this,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleAction = if (state.phase == LiveWorkoutPhase.RUNNING) {
            NotificationCompat.Action(
                0,
                "Pause",
                servicePendingIntent(ACTION_PAUSE, 11)
            )
        } else {
            NotificationCompat.Action(
                0,
                "Resume",
                servicePendingIntent(ACTION_RESUME, 12)
            )
        }
        val finishAction = NotificationCompat.Action(
            0,
            "Finish",
            servicePendingIntent(ACTION_FINISH, 13)
        )

        val statusLabel = if (state.phase == LiveWorkoutPhase.PAUSED) "Paused" else "Live"
        val details = buildList {
            add(HealthMath.formatTimer(state.elapsedMs))
            state.liveHeartRateBpm?.let { add("$it bpm") }
            if (state.trackGps && state.distanceMeters > 0.0) {
                add(FormatUtils.distanceKm(state.distanceMeters))
            }
            if (state.trackSteps && state.steps > 0) {
                add("${FormatUtils.steps(state.steps)} steps")
            }
        }.joinToString(" · ")

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("${state.category.displayName} · $statusLabel")
            .setContentText(details)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(toggleAction)
            .addAction(finishAction)
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, WorkoutTrackingService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val existing = nm.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Live workouts",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Ongoing timer and controls while a workout is active."
                setShowBadge(false)
            }
        )
    }

    companion object {
        const val CHANNEL_ID = "qore_live_workout"
        const val NOTIFICATION_ID = 4102
        const val ACTION_SYNC = "com.qorehealth.android.workout.ACTION_SYNC"
        const val ACTION_PAUSE = "com.qorehealth.android.workout.ACTION_PAUSE"
        const val ACTION_RESUME = "com.qorehealth.android.workout.ACTION_RESUME"
        const val ACTION_FINISH = "com.qorehealth.android.workout.ACTION_FINISH"
        const val EXTRA_OPEN_WORKOUT = "open_active_workout"
    }
}
