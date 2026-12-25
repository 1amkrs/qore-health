package com.qorehealth.android.workout

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.qorehealth.android.MainActivity
import com.qorehealth.android.R

/**
 * Fires even when the phone is locked or Dozing so athletes never miss the end of a rest period.
 */
class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val exerciseName = intent.getStringExtra(EXTRA_EXERCISE_NAME).orEmpty().ifBlank { "next set" }
        val customSound = intent.getStringExtra(EXTRA_SOUND_URI)
        vibrate(context)
        postRestDoneNotification(context, exerciseName, customSound)
    }

    private fun vibrate(context: Context) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 220L, 120L, 260L), -1))
            }
        }
    }

    private fun postRestDoneNotification(context: Context, exerciseName: String, customSoundUri: String? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        ensureChannels(nm)
        val openPending = PendingIntent.getActivity(
            context,
            51,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_GYM, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val soundUri = customSoundUri?.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val notif = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Rest finished")
            .setContentText("Ready for $exerciseName")
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
        nm.notify(NOTIF_ALERT_ID, notif)
        if (!customSoundUri.isNullOrBlank()) {
            runCatching { RingtoneManager.getRingtone(context, soundUri)?.play() }
        }
    }

    companion object {
        const val CHANNEL_ALERT = "qore_rest_timer_alert"
        const val NOTIF_ALERT_ID = 4205
        const val EXTRA_EXERCISE_NAME = "exercise_name"
        const val EXTRA_SOUND_URI = "sound_uri"
        const val EXTRA_OPEN_GYM = "open_live_gym"
        private const val REQ_ALARM = 4209

        private fun ensureChannels(nm: NotificationManager) {
            if (nm.getNotificationChannel(CHANNEL_ALERT) == null) {
                val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ALERT, "Rest timer alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Sound and vibration when gym rest countdown reaches zero."
                        enableVibration(true)
                        setSound(
                            soundUri,
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_ALARM)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                    }
                )
            }
        }

        fun schedule(context: Context, triggerAtWallEpochMs: Long, exerciseName: String, customSoundUri: String? = null) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val pi = alarmPendingIntent(context, exerciseName, customSoundUri)
            runCatching {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtWallEpochMs, pi)
            }
        }

        fun cancel(context: Context) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            am.cancel(alarmPendingIntent(context, "", null))
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(NOTIF_ALERT_ID)
        }

        private fun alarmPendingIntent(context: Context, exerciseName: String, customSoundUri: String?): PendingIntent {
            val intent = Intent(context, RestTimerReceiver::class.java).apply {
                putExtra(EXTRA_EXERCISE_NAME, exerciseName)
                if (!customSoundUri.isNullOrBlank()) putExtra(EXTRA_SOUND_URI, customSoundUri)
            }
            return PendingIntent.getBroadcast(
                context,
                REQ_ALARM,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
