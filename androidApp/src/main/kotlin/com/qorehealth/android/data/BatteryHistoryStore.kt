package com.qorehealth.android.data

import android.content.Context
import com.qorehealth.core.domain.usecase.BatterySample

/**
 * Lightweight on-device history of real battery readings per BLE device address,
 * used strictly to compute observed discharge time remaining.
 */
class BatteryHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(deviceAddress: String): List<BatterySample> {
        val raw = prefs.getString(keyFor(deviceAddress), null) ?: return emptyList()
        return raw.split(';')
            .mapNotNull { token ->
                val parts = token.split(',')
                if (parts.size != 3) return@mapNotNull null
                val ts = parts[0].toLongOrNull() ?: return@mapNotNull null
                val pct = parts[1].toIntOrNull()?.takeIf { it in 0..100 } ?: return@mapNotNull null
                val chg = parts[2] == "1"
                BatterySample(timestampEpochMs = ts, percent = pct, isCharging = chg)
            }
            .sortedBy { it.timestampEpochMs }
    }

    fun record(deviceAddress: String, sample: BatterySample): List<BatterySample> {
        val existing = load(deviceAddress).toMutableList()
        val last = existing.lastOrNull()
        val shouldAppend = last == null ||
            last.percent != sample.percent ||
            last.isCharging != sample.isCharging ||
            sample.timestampEpochMs - last.timestampEpochMs >= MIN_INTERVAL_MS
        if (!shouldAppend) return existing

        val cutoff = sample.timestampEpochMs - MAX_AGE_MS
        existing.removeAll { it.timestampEpochMs < cutoff }
        existing.add(sample)
        val trimmed = if (existing.size > MAX_SAMPLES) existing.takeLast(MAX_SAMPLES) else existing
        val encoded = trimmed.joinToString(";") { "${it.timestampEpochMs},${it.percent},${if (it.isCharging) 1 else 0}" }
        prefs.edit().putString(keyFor(deviceAddress), encoded).apply()
        return trimmed
    }

    private fun keyFor(address: String): String = "hist_${address.uppercase()}"

    private companion object {
        const val PREFS_NAME = "qore_battery_history"
        const val MAX_SAMPLES = 64
        const val MIN_INTERVAL_MS = 30 * 60_000L
        const val MAX_AGE_MS = 30L * 24L * 3_600_000L
    }
}
