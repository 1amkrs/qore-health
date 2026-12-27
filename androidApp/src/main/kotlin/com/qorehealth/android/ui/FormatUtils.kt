package com.qorehealth.android.ui

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.text.NumberFormat
import java.util.Locale

object FormatUtils {
    private val numberFormat = ThreadLocal.withInitial { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    fun steps(value: Int): String = numberFormat.get()?.format(value) ?: value.toString()

    fun distanceKm(meters: Double): String = String.format(Locale.getDefault(), "%.1f km", meters / 1000.0)

    fun durationHoursMinutes(totalMinutes: Int): String {
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun shortDate(date: LocalDate): String {
        val dayOfWeek = date.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        val month = date.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
        return "$dayOfWeek, $month ${date.dayOfMonth}"
    }

    fun timeOfDay(epochMs: Long, tzId: String): String {
        val dt = runCatching {
            Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.of(tzId))
        }.getOrElse {
            Instant.fromEpochMilliseconds(epochMs).toLocalDateTime(TimeZone.currentSystemDefault())
        }
        val hour12 = when {
            dt.hour == 0 -> 12
            dt.hour > 12 -> dt.hour - 12
            else -> dt.hour
        }
        val suffix = if (dt.hour < 12) "AM" else "PM"
        return String.format(Locale.getDefault(), "%d:%02d %s", hour12, dt.minute, suffix)
    }

    fun greetingForHour(hour: Int): String = when (hour) {
        in 4..11 -> "Good morning,"
        in 12..16 -> "Good afternoon,"
        in 17..21 -> "Good evening,"
        else -> "Good night,"
    }

    fun relativeSyncTime(epochMs: Long?, nowMs: Long = System.currentTimeMillis()): String {
        if (epochMs == null) return "Never"
        val diffMin = ((nowMs - epochMs) / 60_000L).coerceAtLeast(0L)
        return when {
            diffMin < 1 -> "Just now"
            diffMin < 60 -> "${diffMin}m ago"
            diffMin < 1440 -> "${diffMin / 60}h ago"
            else -> "${diffMin / 1440}d ago"
        }
    }
}
