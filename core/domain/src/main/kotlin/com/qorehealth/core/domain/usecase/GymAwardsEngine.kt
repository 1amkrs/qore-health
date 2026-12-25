package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.AwardBadge
import com.qorehealth.core.domain.model.AwardCategory
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.LevelProgress
import com.qorehealth.core.domain.model.MonthlyRecapStats
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RepRangePr
import com.qorehealth.core.domain.model.SessionComparison
import com.qorehealth.core.domain.model.SetType
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

/**
 * Pure deterministic analytics, rep-range PRs, rest-day-aware streaks,
 * monthly recap, session comparison, levels, and 18 original achievement medals.
 */
object GymAwardsEngine {

    fun computeLevel(
        totalSessions: Int,
        totalSets: Int,
        totalPrs: Int,
        streakDays: Int
    ): LevelProgress {
        val xp = totalSessions * 100 + totalSets * 10 + totalPrs * 75 + streakDays * 25
        val level = (xp / 500) + 1
        val into = xp % 500
        return LevelProgress(level = level, totalXp = xp, xpIntoLevel = into, xpForNextLevel = 500)
    }

    /** Rest-day-aware training streak: planned rest days do NOT break the streak. */
    fun computeRestDayAwareStreak(
        sessions: List<GymSessionRecord>,
        today: LocalDate,
        plannedRestDays: Set<DayOfWeek>,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): Int {
        if (sessions.isEmpty()) return 0
        val activeDates = sessions.map {
            Instant.fromEpochMilliseconds(it.startedAtEpochMs).toLocalDateTime(timeZone).date
        }.toSet()
        var cursor = today
        var streak = 0
        var graceToday = true
        repeat(365) {
            when {
                cursor in activeDates -> {
                    streak++
                    graceToday = false
                }
                graceToday && cursor == today -> {
                    graceToday = false
                }
                cursor.dayOfWeek in plannedRestDays -> {
                    // Rest days keep streak intact without inflating workout count
                }
                else -> return streak
            }
            cursor = cursor.minus(DatePeriod(days = 1))
        }
        return streak
    }

    fun computeAwards(
        sessions: List<GymSessionRecord>,
        streakDays: Int,
        bodyLogCount: Int,
        recoveryCount: Int,
        journalCount: Int
    ): List<AwardBadge> {
        val totalSessions = sessions.size
        val totalSets = sessions.sumOf { it.totalSets }
        val totalVolumeTons = (sessions.sumOf { it.totalVolumeKg } / 1000.0).toInt()
        val totalPrs = sessions.sumOf { it.prCount }
        fun b(id: String, title: String, desc: String, cat: AwardCategory, cur: Int, target: Int) =
            AwardBadge(id, title, desc, cat, cur.coerceAtMost(target), target, cur >= target)

        return listOf(
            b("first-session", "First Step", "Finish 1 strength session.", AwardCategory.SESSIONS, totalSessions, 1),
            b("sessions-5", "Finding Rhythm", "Finish 5 sessions.", AwardCategory.SESSIONS, totalSessions, 5),
            b("sessions-25", "Steady Builder", "Finish 25 sessions.", AwardCategory.SESSIONS, totalSessions, 25),
            b("sessions-50", "Half Century", "Finish 50 sessions.", AwardCategory.SESSIONS, totalSessions, 50),
            b("sessions-100", "Century Club", "Finish 100 sessions.", AwardCategory.SESSIONS, totalSessions, 100),
            b("sets-100", "100 Sets", "Log 100 working sets.", AwardCategory.VOLUME, totalSets, 100),
            b("sets-500", "500 Sets", "Log 500 working sets.", AwardCategory.VOLUME, totalSets, 500),
            b("sets-1000", "1,000 Sets", "Log 1,000 working sets.", AwardCategory.VOLUME, totalSets, 1000),
            b("vol-10t", "10 Tonnes", "Lift 10 tonnes cumulative.", AwardCategory.VOLUME, totalVolumeTons, 10),
            b("vol-50t", "50 Tonnes", "Lift 50 tonnes cumulative.", AwardCategory.VOLUME, totalVolumeTons, 50),
            b("vol-100t", "100 Tonnes", "Lift 100 tonnes cumulative.", AwardCategory.VOLUME, totalVolumeTons, 100),
            b("streak-3", "Three-Day Spark", "Hit a 3-day training streak.", AwardCategory.CONSISTENCY, streakDays, 3),
            b("streak-7", "Full Week", "Hit a 7-day training streak.", AwardCategory.CONSISTENCY, streakDays, 7),
            b("streak-30", "Monthly Habit", "Hit a 30-day training streak.", AwardCategory.CONSISTENCY, streakDays, 30),
            b("pr-1", "Record Breaker", "Beat your first estimated 1RM PR.", AwardCategory.RECORDS, totalPrs, 1),
            b("pr-10", "Rising Curve", "Hit 10 personal records.", AwardCategory.RECORDS, totalPrs, 10),
            b("body-1", "Baseline Logged", "Record your first body measurement.", AwardCategory.EXPLORE, bodyLogCount, 1),
            b("recovery-1", "Recovery First", "Complete a guided recovery timer.", AwardCategory.EXPLORE, recoveryCount, 1),
            b("journal-1", "Reflective Lifter", "Write your first journal entry.", AwardCategory.EXPLORE, journalCount, 1)
        )
    }

    /** Computes best recorded weight across standard rep targets (1RM, 3RM, 5RM, 8RM, 10RM, 12RM). */
    fun computeRepRangePrs(exerciseId: String, sessions: List<GymSessionRecord>): List<RepRangePr> {
        val targets = listOf(1, 3, 5, 8, 10, 12)
        return targets.mapNotNull { target ->
            var best: RepRangePr? = null
            for (s in sessions) {
                val entry = s.entries.firstOrNull { it.exerciseId == exerciseId } ?: continue
                for (set in entry.sets) {
                    if (!set.completed || set.type == SetType.WARMUP || set.weightKg <= 0.0) continue
                    if (set.reps >= target) {
                        if (best == null || set.weightKg > best.weightKg) {
                            best = RepRangePr(target, "${target}RM", set.weightKg, set.reps, s.startedAtEpochMs)
                        }
                    }
                }
            }
            best
        }
    }

    fun computeMonthlyRecap(
        sessions: List<GymSessionRecord>,
        today: LocalDate,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): MonthlyRecapStats {
        val thisMonth = sessions.filter { s ->
            val d = Instant.fromEpochMilliseconds(s.startedAtEpochMs).toLocalDateTime(timeZone).date
            d.year == today.year && d.monthNumber == today.monthNumber
        }
        val monthName = today.month.name.lowercase().replaceFirstChar { it.uppercase() } + " ${today.year}"
        val muscleCounts = mutableMapOf<MuscleGroup, Int>()
        val activeDays = mutableSetOf<LocalDate>()
        for (s in thisMonth) {
            activeDays.add(Instant.fromEpochMilliseconds(s.startedAtEpochMs).toLocalDateTime(timeZone).date)
            for (e in s.entries) {
                muscleCounts[e.primaryMuscle] = (muscleCounts[e.primaryMuscle] ?: 0) +
                    e.sets.count { it.completed && it.type != SetType.WARMUP }
            }
        }
        val sortedDays = activeDays.sorted()
        var bestStreak = 0
        var cur = 0
        var prev: LocalDate? = null
        for (d in sortedDays) {
            if (prev != null && prev.plusDays(1) == d) cur++ else cur = 1
            if (cur > bestStreak) bestStreak = cur
            prev = d
        }
        return MonthlyRecapStats(
            monthLabel = monthName,
            sessions = thisMonth.size,
            totalSets = thisMonth.sumOf { it.totalSets },
            totalVolumeKg = thisMonth.sumOf { it.totalVolumeKg },
            prCount = thisMonth.sumOf { it.prCount },
            topMuscle = muscleCounts.maxByOrNull { it.value }?.key,
            longestStreakDays = bestStreak,
            activeDays = activeDays.size
        )
    }

    private fun LocalDate.plusDays(days: Int): LocalDate =
        LocalDate.fromEpochDays(this.toEpochDays() + days)

    fun compareLatestTwoSessions(
        sessions: List<GymSessionRecord>,
        timeZone: TimeZone = TimeZone.currentSystemDefault()
    ): SessionComparison? {
        val sorted = sessions.sortedByDescending { it.startedAtEpochMs }
        if (sorted.size < 2) return null
        val cur = sorted[0]
        val prev = sorted[1]
        return SessionComparison(
            currentTitle = cur.title,
            previousTitle = prev.title,
            volumeDeltaKg = cur.totalVolumeKg - prev.totalVolumeKg,
            setsDelta = cur.totalSets - prev.totalSets,
            durationDeltaMin = cur.durationMinutes - prev.durationMinutes,
            currentDate = Instant.fromEpochMilliseconds(cur.startedAtEpochMs).toLocalDateTime(timeZone).date,
            previousDate = Instant.fromEpochMilliseconds(prev.startedAtEpochMs).toLocalDateTime(timeZone).date
        )
    }
}
