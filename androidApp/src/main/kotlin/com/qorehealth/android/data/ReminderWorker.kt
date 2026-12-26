package com.qorehealth.android.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.qorehealth.android.MainActivity
import com.qorehealth.android.R
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.core.domain.model.ReminderPrefs
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.domain.usecase.HealthMath
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

object ReminderScheduler {
    const val WORK_MORNING = "qore_morning_sleep_reminder"
    const val WORK_EVENING = "qore_evening_step_reminder"
    const val CHANNEL_ID = "qore_health_reminders"
    const val KEY_TYPE = "reminder_type"
    const val TYPE_MORNING = "morning"
    const val TYPE_EVENING = "evening"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily Check-ins",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Optional morning sleep and evening step check-ins."
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    fun applyPrefs(context: Context, prefs: ReminderPrefs) {
        ensureChannel(context)
        val wm = WorkManager.getInstance(context)
        if (prefs.morningSleepEnabled) {
            scheduleNext(wm, WORK_MORNING, TYPE_MORNING, prefs.morningHour, prefs.morningMinute)
        } else {
            wm.cancelUniqueWork(WORK_MORNING)
        }
        if (prefs.eveningStepsEnabled) {
            scheduleNext(wm, WORK_EVENING, TYPE_EVENING, prefs.eveningHour, prefs.eveningMinute)
        } else {
            wm.cancelUniqueWork(WORK_EVENING)
        }
    }

    fun scheduleNext(
        workManager: WorkManager,
        uniqueName: String,
        type: String,
        hour: Int,
        minute: Int
    ) {
        val delayMs = millisUntilNextLocalTime(hour, minute)
        val req = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_TYPE to type))
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, req)
    }

    private fun millisUntilNextLocalTime(hour: Int, minute: Int): Long {
        val now = LocalDateTime.now()
        var target = now.toLocalDate().atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!target.isAfter(now.plusSeconds(30))) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).toMillis().coerceAtLeast(60_000L)
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params), KoinComponent {

    private val healthRepo: HealthRepository by inject()
    private val prefsRepo: AppPreferencesRepository by inject()

    override suspend fun doWork(): Result {
        val type = inputData.getString(ReminderScheduler.KEY_TYPE) ?: return Result.success()
        val prefs = prefsRepo.reminderPrefs.first()
        val goals = prefsRepo.userGoals.first()
        val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        if (canNotify) {
            ReminderScheduler.ensureChannel(applicationContext)
            when (type) {
                ReminderScheduler.TYPE_MORNING -> if (prefs.morningSleepEnabled) {
                    val sleep = healthRepo.observeSleepSessions(includeDemo = false).first()
                        .firstOrNull { it.date == today }
                    val text = if (sleep != null) {
                        val h = sleep.totalDurationMinutes / 60
                        val m = sleep.totalDurationMinutes % 60
                        "You slept ${h}h ${m}m. Open Qore Health to review your night."
                    } else {
                        "Sync your device to check last night's sleep."
                    }
                    postNotification(1001, "Morning check-in", text)
                }
                ReminderScheduler.TYPE_EVENING -> if (prefs.eveningStepsEnabled) {
                    val merged = HealthMath.mergeActivitiesByDate(
                        healthRepo.observeActivities(includeDemo = false).first()
                    )
                    val todaySteps = merged.firstOrNull { it.date == today }?.steps ?: 0
                    val remaining = (goals.dailySteps - todaySteps).coerceAtLeast(0)
                    val text = when {
                        todaySteps >= goals.dailySteps -> "Step goal hit (${FormatUtils.steps(todaySteps)} steps today)."
                        todaySteps > 0 -> "${FormatUtils.steps(todaySteps)} steps today. ${FormatUtils.steps(remaining)} left for your goal."
                        else -> "Sync your device or log a walk to check today's progress."
                    }
                    postNotification(1002, "Evening check-in", text)
                }
            }
        }

        // Re-schedule for tomorrow cleanly
        val wm = WorkManager.getInstance(applicationContext)
        if (type == ReminderScheduler.TYPE_MORNING && prefs.morningSleepEnabled) {
            ReminderScheduler.scheduleNext(wm, ReminderScheduler.WORK_MORNING, type, prefs.morningHour, prefs.morningMinute)
        } else if (type == ReminderScheduler.TYPE_EVENING && prefs.eveningStepsEnabled) {
            ReminderScheduler.scheduleNext(wm, ReminderScheduler.WORK_EVENING, type, prefs.eveningHour, prefs.eveningMinute)
        }

        return Result.success()
    }

    private fun postNotification(id: Int, title: String, text: String) {
        val intent = Intent(applicationContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            applicationContext,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(applicationContext).notify(id, notif) }
    }
}

object DeviceBatteryNotifier {
    private const val CHANNEL_ID = "qore_device_battery"
    private const val NOTIFICATION_ID = 1003

    fun notifyLowBattery(context: Context, deviceName: String, percent: Int, isCritical: Boolean) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!canNotify) return

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (nm?.getNotificationChannel(CHANNEL_ID) == null) {
                nm?.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Device Battery Alerts",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Alerts when your connected health device battery runs low."
                    }
                )
            }
        }

        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = if (isCritical) "Critical device battery" else "Low device battery"
        val body = "$deviceName is at $percent%. Charge it soon to keep tracking."
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(if (isCritical) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif) }
    }

    fun cancel(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
    }
}
