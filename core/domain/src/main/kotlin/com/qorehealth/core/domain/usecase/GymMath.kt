package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.ExerciseStats
import com.qorehealth.core.domain.model.GymProgressStats
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WorkoutSetLog
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt

/**
 * Pure, deterministic strength-training calculations for Qore Health's Workouts tab.
 * All PR, 1RM, volume, and consistency stats derive strictly from real saved sessions.
 */
object GymMath {

    /** Epley estimated 1RM in kg; returns weight itself when reps == 1. */
    fun estimate1RmKg(weightKg: Double, reps: Int): Double {
        if (!weightKg.isFinite() || weightKg <= 0.0 || reps <= 0) return 0.0
        if (reps == 1) return weightKg
        return weightKg * (1.0 + (reps / 30.0))
    }

    /** Total completed non-warmup volume (kg * reps). */
    fun entryVolumeKg(entry: ExerciseLogEntry): Double =
        entry.sets
            .filter { it.completed && it.type != SetType.WARMUP && it.weightKg > 0.0 && it.reps > 0 }
            .sumOf { it.weightKg * it.reps }

    fun sessionVolumeKg(entries: List<ExerciseLogEntry>): Double =
        entries.sumOf { entryVolumeKg(it) }

    fun completedWorkingSets(entries: List<ExerciseLogEntry>): Int =
        entries.sumOf { entry ->
            entry.sets.count { it.completed && it.type != SetType.WARMUP }
        }

    /**
     * Checks whether [candidate] beats the user's prior best weight or estimated 1RM
     * for an exercise (only returns true when there is real prior history to beat!).
     */
    fun isNewPersonalRecord(candidate: WorkoutSetLog, priorBest1RmKg: Double?): Boolean {
        if (priorBest1RmKg == null || priorBest1RmKg <= 0.0) return false
        if (!candidate.completed || candidate.type == SetType.WARMUP) return false
        val est = estimate1RmKg(candidate.weightKg, candidate.reps)
        return est > priorBest1RmKg + 0.05
    }

    fun formatVolumeShort(volumeKg: Double): String = when {
        volumeKg >= 1_000.0 -> {
            val tons = volumeKg / 1_000.0
            val rounded = (tons * 10.0).roundToInt() / 10.0
            "$rounded t"
        }
        else -> "${volumeKg.roundToInt()} kg"
    }

    fun formatWeight(weightKg: Double): String {
        val rounded = (weightKg * 10.0).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "$rounded"
    }

    fun computeExerciseStats(
        exerciseId: String,
        sessions: List<GymSessionRecord>
    ): ExerciseStats {
        val matching = sessions
            .sortedByDescending { it.startedAtEpochMs }
            .mapNotNull { s -> s.entries.firstOrNull { it.exerciseId == exerciseId }?.let { s to it } }
        if (matching.isEmpty()) {
            return ExerciseStats(exerciseId, 0, null, null, 0.0, null)
        }
        var bestWeight = 0.0
        var best1Rm = 0.0
        var totalVol = 0.0
        for ((_, entry) in matching) {
            for (set in entry.sets) {
                if (!set.completed || set.type == SetType.WARMUP) continue
                if (set.weightKg > bestWeight) bestWeight = set.weightKg
                val e1 = estimate1RmKg(set.weightKg, set.reps)
                if (e1 > best1Rm) best1Rm = e1
                totalVol += set.weightKg * set.reps
            }
        }
        val latestSets = matching.first().second.sets.filter { it.completed }
        val summary = if (latestSets.isEmpty()) {
            null
        } else {
            latestSets.take(4).joinToString(" · ") { set ->
                if (set.weightKg > 0.0) "${formatWeight(set.weightKg)}×${set.reps}" else "${set.reps} reps"
            }
        }
        return ExerciseStats(
            exerciseId = exerciseId,
            sessionCount = matching.size,
            bestWeightKg = bestWeight.takeIf { it > 0.0 },
            bestEstimated1RmKg = best1Rm.takeIf { it > 0.0 },
            totalVolumeKg = totalVol,
            lastPerformedSummary = summary
        )
    }

    /** Computes overall + current-week progress and a daily heatmap intensity map (1..3). */
    fun computeGymProgressStats(
        sessions: List<GymSessionRecord>,
        today: LocalDate,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): GymProgressStats {
        if (sessions.isEmpty()) {
            return GymProgressStats(
                totalSessions = 0,
                totalSets = 0,
                totalVolumeKg = 0.0,
                totalPrs = 0,
                weeklySessions = 0,
                weeklySets = 0,
                weeklyVolumeKg = 0.0,
                weeklyPrs = 0,
                streakDays = 0,
                activeDatesThisWeek = emptySet(),
                dailyIntensityMap = emptyMap()
            )
        }
        val daysSinceMonday = today.dayOfWeek.ordinal // Monday=0 .. Sunday=6
        val weekStart = today.minus(DatePeriod(days = daysSinceMonday))

        val dated = sessions.map { s ->
            val d = Instant.fromEpochMilliseconds(s.startedAtEpochMs).toLocalDateTime(timeZone).date
            d to s
        }
        val thisWeek = dated.filter { (d, _) -> d >= weekStart && d <= today }

        val activeDates = dated.map { it.first }.toSet()
        var cursor = if (today in activeDates) today else today.minus(DatePeriod(days = 1))
        var streak = 0
        while (cursor in activeDates) {
            streak++
            cursor = cursor.minus(DatePeriod(days = 1))
        }

        val dailyIntensity = dated.groupBy { it.first }.mapValues { (_, list) ->
            val sets = list.sumOf { it.second.totalSets }
            when {
                sets >= 16 -> 3
                sets >= 8 -> 2
                else -> 1
            }
        }

        return GymProgressStats(
            totalSessions = sessions.size,
            totalSets = sessions.sumOf { it.totalSets },
            totalVolumeKg = sessions.sumOf { it.totalVolumeKg },
            totalPrs = sessions.sumOf { it.prCount },
            weeklySessions = thisWeek.size,
            weeklySets = thisWeek.sumOf { it.second.totalSets },
            weeklyVolumeKg = thisWeek.sumOf { it.second.totalVolumeKg },
            weeklyPrs = thisWeek.sumOf { it.second.prCount },
            streakDays = streak,
            activeDatesThisWeek = thisWeek.map { it.first.dayOfWeek }.toSet(),
            dailyIntensityMap = dailyIntensity
        )
    }

    /** Picks a balanced workout list for selected muscle groups (max 6 exercises total). */
    fun buildMuscleFocusExercises(
        selectedMuscles: Set<MuscleGroup>,
        catalog: List<ExerciseDef>,
        maxExercises: Int = 6
    ): List<ExerciseDef> {
        if (selectedMuscles.isEmpty()) return emptyList()
        val picked = mutableListOf<ExerciseDef>()
        val muscles = selectedMuscles.toList()
        // Round-robin across selected muscles so Push/Pull pairs stay balanced
        var round = 0
        while (picked.size < maxExercises) {
            var addedThisRound = false
            for (muscle in muscles) {
                if (picked.size >= maxExercises) break
                val candidates = catalog.filter { it.primaryMuscle == muscle && it !in picked }
                val next = candidates.firstOrNull()
                if (next != null) {
                    picked.add(next)
                    addedThisRound = true
                }
            }
            round++
            if (!addedThisRound || round > maxExercises) break
        }
        return picked
    }

    /** Returns the ordered 7-day Monday..Sunday list. */
    val orderedWeekDays: List<DayOfWeek> = listOf(
        DayOfWeek.MONDAY,
        DayOfWeek.TUESDAY,
        DayOfWeek.WEDNESDAY,
        DayOfWeek.THURSDAY,
        DayOfWeek.FRIDAY,
        DayOfWeek.SATURDAY,
        DayOfWeek.SUNDAY
    )
}
