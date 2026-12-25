package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.ExerciseHistoryPoint
import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.ExerciseStats
import com.qorehealth.core.domain.model.GymProgressStats
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.ProgressionSuggestion
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WeightUnit
import com.qorehealth.core.domain.model.WorkoutSetLog
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure, deterministic strength-training calculations for Qore Health's Workouts hub.
 * All PR, 1RM, volume, progression, and consistency stats derive strictly from real saved sessions.
 */
object GymMath {

    private const val KG_TO_LB = 2.2046226218

    private val KG_PLATES = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    private val LB_PLATES = listOf(45.0, 35.0, 25.0, 10.0, 5.0, 2.5)

    fun kgToDisplay(weightKg: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) weightKg else weightKg * KG_TO_LB

    fun displayToKg(displayWeight: Double, unit: WeightUnit): Double =
        if (unit == WeightUnit.KG) displayWeight else displayWeight / KG_TO_LB

    fun formatWeight(weightKg: Double): String {
        val rounded = (weightKg * 100.0).roundToInt() / 100.0
        return when {
            rounded % 1.0 == 0.0 -> "${rounded.toInt()}"
            (rounded * 10.0) % 1.0 == 0.0 -> String.format(java.util.Locale.US, "%.1f", rounded)
            else -> String.format(java.util.Locale.US, "%.2f", rounded)
        }
    }

    /** Formats a kg value in the chosen display unit (no unit suffix), rounding lb to 0.5 and kg to 0.1. */
    fun formatWeightValueForUnit(weightKg: Double, unit: WeightUnit): String {
        val value = kgToDisplay(weightKg, unit)
        val rounded = if (unit == WeightUnit.LB) {
            (value * 2.0).roundToInt() / 2.0
        } else {
            (value * 10.0).roundToInt() / 10.0
        }
        return if (rounded % 1.0 == 0.0) "${rounded.toInt()}" else "$rounded"
    }

    fun formatWeightWithUnit(weightKg: Double, unit: WeightUnit): String =
        "${formatWeightValueForUnit(weightKg, unit)} ${unit.label}"

    fun formatSetCount(count: Int): String = if (count == 1) "1 set" else "$count sets"

    fun formatWorkingSetCount(count: Int): String =
        if (count == 1) "1 working set" else "$count working sets"

    fun formatVolumeShort(volumeKg: Double, unit: WeightUnit = WeightUnit.KG): String {
        val converted = kgToDisplay(volumeKg, unit)
        return when {
            unit == WeightUnit.KG && converted >= 1_000.0 -> {
                val tons = (converted / 100.0).roundToInt() / 10.0
                "$tons t"
            }
            unit == WeightUnit.LB && converted >= 10_000.0 -> {
                val k = (converted / 100.0).roundToInt() / 10.0
                "${k}k lb"
            }
            else -> "${converted.roundToInt()} ${unit.label}"
        }
    }

    /** Exact greedy plate loading per side for a standard barbell. */
    fun computePlatesPerSide(targetWeight: Double, barWeight: Double, unit: WeightUnit): List<Double> {
        if (!targetWeight.isFinite() || !barWeight.isFinite() || targetWeight <= barWeight) return emptyList()
        var perSide = (targetWeight - barWeight) / 2.0
        val plates = if (unit == WeightUnit.KG) KG_PLATES else LB_PLATES
        val result = mutableListOf<Double>()
        for (plate in plates) {
            while (perSide + 0.01 >= plate) {
                result.add(plate)
                perSide -= plate
            }
        }
        return result
    }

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
     * Checks whether [candidate] beats the user's prior best estimated 1RM
     * for an exercise (only returns true when real prior history exists).
     */
    fun isNewPersonalRecord(candidate: WorkoutSetLog, priorBest1RmKg: Double?): Boolean {
        if (priorBest1RmKg == null || priorBest1RmKg <= 0.0) return false
        if (!candidate.completed || candidate.type == SetType.WARMUP) return false
        val est = estimate1RmKg(candidate.weightKg, candidate.reps)
        return est > priorBest1RmKg + 0.05
    }

    fun computeExerciseStats(
        exerciseId: String,
        sessions: List<GymSessionRecord>,
        unit: WeightUnit = WeightUnit.KG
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
                if (set.weightKg > 0.0) "${formatWeightWithUnit(set.weightKg, unit)}×${set.reps}" else "${set.reps} reps"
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

    /** Chronological (oldest -> newest) progression points for the Exercise Detail strength curve. */
    fun computeExerciseHistoryPoints(
        exerciseId: String,
        sessions: List<GymSessionRecord>,
        unit: WeightUnit = WeightUnit.KG
    ): List<ExerciseHistoryPoint> = sessions
        .sortedBy { it.startedAtEpochMs }
        .mapNotNull { s ->
            val entry = s.entries.firstOrNull { it.exerciseId == exerciseId } ?: return@mapNotNull null
            val working = entry.sets.filter { it.completed && it.type != SetType.WARMUP }
            if (working.isEmpty()) return@mapNotNull null
            val bestW = working.maxOfOrNull { it.weightKg } ?: 0.0
            val best1Rm = working.maxOfOrNull { estimate1RmKg(it.weightKg, it.reps) } ?: 0.0
            val vol = working.sumOf { it.weightKg * it.reps }
            val summary = working.take(4).joinToString(" · ") { set ->
                if (set.weightKg > 0.0) "${formatWeightWithUnit(set.weightKg, unit)}×${set.reps}" else "${set.reps} reps"
            }
            ExerciseHistoryPoint(
                epochMs = s.startedAtEpochMs,
                bestWeightKg = bestW,
                bestEstimated1RmKg = best1Rm,
                volumeKg = vol,
                summary = summary
            )
        }

    /**
     * Honest deterministic next-session progression suggestion based purely on the user's
     * last completed working sets for this exercise.
     */
    fun suggestNextProgression(
        exerciseId: String,
        sessions: List<GymSessionRecord>,
        unit: WeightUnit
    ): ProgressionSuggestion? {
        val recent = sessions
            .sortedByDescending { it.startedAtEpochMs }
            .mapNotNull { s -> s.entries.firstOrNull { it.exerciseId == exerciseId } }
            .firstOrNull { e -> e.sets.any { it.completed && it.type != SetType.WARMUP } }
            ?: return null
        val working = recent.sets.filter { it.completed && it.type != SetType.WARMUP }
        if (working.isEmpty()) return null
        val topWeightKg = working.maxOf { it.weightKg }
        val minReps = working.minOf { it.reps }
        val maxReps = working.maxOf { it.reps }

        return when {
            topWeightKg <= 0.0 -> ProgressionSuggestion(
                headline = "Try ${maxReps + 1} reps",
                detail = "Last session hit ${working.size} sets up to $maxReps reps.",
                suggestedReps = maxReps + 1
            )
            working.size >= 2 && minReps == maxReps && working.all { abs(it.weightKg - topWeightKg) < 0.05 } -> {
                val bumpDisplay = unit.step
                val nextKg = topWeightKg + displayToKg(bumpDisplay, unit)
                ProgressionSuggestion(
                    headline = "Try ${formatWeightWithUnit(nextKg, unit)} × $maxReps",
                    detail = "All ${working.size} working sets hit $maxReps reps cleanly.",
                    suggestedWeightKg = nextKg,
                    suggestedReps = maxReps
                )
            }
            else -> ProgressionSuggestion(
                headline = "Hold ${formatWeightWithUnit(topWeightKg, unit)} × ${minReps + 1}",
                detail = "Aim to match your top rep count across every working set.",
                suggestedWeightKg = topWeightKg,
                suggestedReps = minReps + 1
            )
        }
    }

    /** Completed non-warmup sets per muscle group over the trailing 7 days for the Muscle Map recovery view. */
    fun computeMuscleSetLoadLast7Days(
        sessions: List<GymSessionRecord>,
        today: LocalDate,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): Map<MuscleGroup, Int> {
        val cutoff = today.minus(DatePeriod(days = 6))
        val counts = mutableMapOf<MuscleGroup, Int>()
        for (s in sessions) {
            val d = Instant.fromEpochMilliseconds(s.startedAtEpochMs).toLocalDateTime(timeZone).date
            if (d < cutoff || d > today) continue
            for (entry in s.entries) {
                val completed = entry.sets.count { it.completed && it.type != SetType.WARMUP }
                if (completed > 0) {
                    counts[entry.primaryMuscle] = (counts[entry.primaryMuscle] ?: 0) + completed
                }
            }
        }
        return counts
    }

    /** Returns the next routine in rotation order after the most recently completed routine session. */
    fun resolveNextRotationRoutine(
        routines: List<RoutineDef>,
        sessions: List<GymSessionRecord>
    ): RoutineDef? {
        if (routines.isEmpty()) return null
        val last = sessions.maxByOrNull { it.startedAtEpochMs } ?: return routines.first()
        val lastIdx = when {
            last.routineId != null -> routines.indexOfFirst { it.id == last.routineId }
                .takeIf { it >= 0 } ?: routines.indexOfFirst { it.name.equals(last.title, ignoreCase = true) }
            else -> routines.indexOfFirst { it.name.equals(last.title, ignoreCase = true) }
        }
        return if (lastIdx < 0) routines.first() else routines[(lastIdx + 1) % routines.size]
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
        val daysSinceMonday = today.dayOfWeek.ordinal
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

    /** Picks a balanced workout list for selected muscle groups respecting optional equipment filter. */
    fun buildMuscleFocusExercises(
        selectedMuscles: Set<MuscleGroup>,
        catalog: List<ExerciseDef>,
        maxExercises: Int = 6,
        allowedEquipment: Set<EquipmentType>? = null
    ): List<ExerciseDef> {
        if (selectedMuscles.isEmpty()) return emptyList()
        val eligible = if (allowedEquipment == null) catalog else catalog.filter { it.equipment in allowedEquipment }
        val pool = if (eligible.isNotEmpty()) eligible else catalog
        val picked = mutableListOf<ExerciseDef>()
        val muscles = selectedMuscles.toList()
        var round = 0
        while (picked.size < maxExercises) {
            var addedThisRound = false
            for (muscle in muscles) {
                if (picked.size >= maxExercises) break
                val next = pool.firstOrNull { it.primaryMuscle == muscle && it !in picked }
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
