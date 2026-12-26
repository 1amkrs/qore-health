package com.qorehealth.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.qorehealth.android.MainActivity
import com.qorehealth.android.R
import com.qorehealth.android.ui.FormatUtils
import com.qorehealth.core.domain.repository.AppPreferencesRepository
import com.qorehealth.core.domain.repository.HealthRepository
import com.qorehealth.core.domain.usecase.HealthMath
import com.qorehealth.core.protocol.BleDeviceTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

/**
 * Clean, zero-clutter Material 3 Expressive home screen widget.
 * Displays real local today's steps + goal progress, heart rate, last night's sleep,
 * and paired device battery when available.
 */
class QoreWidgetProvider : AppWidgetProvider(), KoinComponent {

    private val healthRepo: HealthRepository by inject()
    private val prefsRepo: AppPreferencesRepository by inject()
    private val bleTransport: BleDeviceTransport by inject()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pending = goAsync()
        scope.launch {
            try {
                updateWidgets(context, appWidgetManager, appWidgetIds, healthRepo, prefsRepo, bleTransport)
            } finally {
                pending.finish()
            }
        }
    }

    companion object : KoinComponent {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, QoreWidgetProvider::class.java))
            if (ids.isEmpty()) return
            scope.launch {
                val healthRepo: HealthRepository by inject()
                val prefsRepo: AppPreferencesRepository by inject()
                val bleTransport: BleDeviceTransport by inject()
                runCatching { updateWidgets(context, mgr, ids, healthRepo, prefsRepo, bleTransport) }
            }
        }

        private suspend fun updateWidgets(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray,
            healthRepo: HealthRepository,
            prefsRepo: AppPreferencesRepository,
            bleTransport: BleDeviceTransport
        ) {
            val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
            val goals = prefsRepo.userGoals.first()
            val paired = prefsRepo.pairedDevice.first()
            val liveBatt = bleTransport.batteryReading.value
            val batteryPct = liveBatt?.percent ?: paired?.batteryPercent
            val isCharging = liveBatt?.isCharging == true
            val isLowBatt = batteryPct != null && batteryPct <= 20 && !isCharging
            val merged = HealthMath.mergeActivitiesByDate(
                healthRepo.observeActivities(includeDemo = false).first()
            )
            val todayActivity = merged.firstOrNull { it.date == today }
            val todayVitals = healthRepo.observeVitalsSummaries(includeDemo = false).first()
                .firstOrNull { it.date == today }
            val todaySleep = healthRepo.observeSleepSessions(includeDemo = false).first()
                .firstOrNull { it.date == today }

            val steps = todayActivity?.steps ?: 0
            val goal = goals.dailySteps.coerceAtLeast(1)
            val pct = ((steps.toFloat() / goal.toFloat()) * 100f).toInt().coerceIn(0, 100)
            val hrText = todayVitals?.avgHeartRateBpm?.let { "$it bpm" } ?: "–"
            val sleepText = todaySleep?.let { FormatUtils.durationHoursMinutes(it.totalDurationMinutes) } ?: "–"

            val openIntent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pendingOpen = PendingIntent.getActivity(
                context,
                4040,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openDeviceIntent = Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_TAB, "device")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pendingOpenDevice = PendingIntent.getActivity(
                context,
                4041,
                openDeviceIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            ids.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_qore_today).apply {
                    setTextViewText(R.id.widget_steps_value, FormatUtils.steps(steps))
                    setTextViewText(R.id.widget_steps_goal, "of ${FormatUtils.steps(goal)}")
                    setProgressBar(R.id.widget_steps_progress, 100, pct, false)
                    setTextViewText(R.id.widget_hr_value, hrText)
                    setTextViewText(R.id.widget_sleep_value, sleepText)
                    if (batteryPct != null) {
                        val battLabel = when {
                            isCharging -> "Charging $batteryPct%"
                            isLowBatt -> "Low $batteryPct%"
                            else -> "Band $batteryPct%"
                        }
                        setViewVisibility(R.id.widget_battery_pill, View.VISIBLE)
                        setTextViewText(R.id.widget_battery_pill, battLabel)
                        setInt(
                            R.id.widget_battery_pill,
                            "setBackgroundResource",
                            if (isLowBatt) R.drawable.widget_pill_rose else R.drawable.widget_pill_lavender
                        )
                        setOnClickPendingIntent(R.id.widget_battery_pill, pendingOpenDevice)
                    } else {
                        setViewVisibility(R.id.widget_battery_pill, View.GONE)
                    }
                    setOnClickPendingIntent(R.id.widget_root, pendingOpen)
                }
                manager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
