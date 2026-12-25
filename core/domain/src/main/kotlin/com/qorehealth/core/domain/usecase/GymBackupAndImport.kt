package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.ExerciseLogEntry
import com.qorehealth.core.domain.model.GymSessionRecord
import com.qorehealth.core.domain.model.ImportedWorkoutPreview
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.ParsedMealItem
import com.qorehealth.core.domain.model.RoutePoint
import com.qorehealth.core.domain.model.SetType
import com.qorehealth.core.domain.model.WorkoutSetLog
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure Kotlin importers/exporters:
 * - CSV workout importer (Hevy, Strong, Lyfta, Liftosaur, JEFIT, StrongLifts, FitNotes, openGym)
 * - GPX 1.1 route export & import
 * - Offline AI-paste meal parser (zero network calls)
 */
object GymBackupAndImport {

    fun parseWorkoutCsv(rawCsv: String): ImportedWorkoutPreview {
        val lines = rawCsv.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.size < 2) {
            return ImportedWorkoutPreview("Unknown", 0, 0, 0, emptyList(), listOf("CSV file has no workout rows."))
        }
        val headers = splitCsvLine(lines.first()).map { it.trim().lowercase(Locale.ROOT) }
        val fmt = detectFormat(headers)

        val dateCol = findCol(headers, "start_time", "date", "workout date", "session date")
        val titleCol = findCol(headers, "title", "workout_name", "workout name", "workout", "routine")
        val exCol = findCol(headers, "exercise_title", "exercise name", "exercise", "movement")
        val weightCol = findCol(headers, "weight_kg", "weight", "weight (kg)", "weight (lb)", "weight_lbs", "weight (lbs)")
        val isLbs = weightCol >= 0 && headers[weightCol].contains("lb")
        val repsCol = findCol(headers, "reps", "rep count")
        val typeCol = findCol(headers, "set_type", "set order", "type", "category")

        if (exCol < 0) {
            return ImportedWorkoutPreview(fmt, 0, 0, 0, emptyList(), listOf("No exercise name column detected."))
        }

        data class RawSet(val dateKey: String, val epochMs: Long, val title: String, val exName: String, val wKg: Double, val reps: Int, val type: SetType)

        val parsed = mutableListOf<RawSet>()
        val warnings = mutableListOf<String>()
        for (idx in 1 until lines.size) {
            val cols = splitCsvLine(lines[idx])
            val exName = cols.getOrNull(exCol)?.trim().orEmpty()
            if (exName.isBlank()) continue
            val rawDate = if (dateCol >= 0) cols.getOrNull(dateCol)?.trim().orEmpty() else "imported-$idx"
            val epochMs = parseFlexibleEpochMs(rawDate)
            val title = if (titleCol >= 0) cols.getOrNull(titleCol)?.trim().orEmpty().ifBlank { "Imported Session" } else "Imported Session"
            val rawWeight = if (weightCol >= 0) cols.getOrNull(weightCol)?.trim()?.toDoubleOrNull() ?: 0.0 else 0.0
            val wKg = if (isLbs) rawWeight / 2.2046226218 else rawWeight
            val reps = if (repsCol >= 0) cols.getOrNull(repsCol)?.trim()?.toIntOrNull() ?: 0 else 0
            val rawType = if (typeCol >= 0) cols.getOrNull(typeCol)?.trim()?.lowercase(Locale.ROOT).orEmpty() else ""
            val setType = when {
                rawType.contains("warm") || rawType == "w" -> SetType.WARMUP
                rawType.contains("drop") -> SetType.DROP
                rawType.contains("fail") -> SetType.FAILURE
                rawType.contains("rest") -> SetType.REST_PAUSE
                rawType.contains("cluster") -> SetType.CLUSTER
                else -> SetType.WORKING
            }
            parsed.add(RawSet("${rawDate.take(10)}|$title", epochMs, title, exName, wKg.coerceAtLeast(0.0), reps.coerceAtLeast(0), setType))
        }

        val sessions = parsed.groupBy { it.dateKey }.entries.mapIndexed { sIdx, (_, rows) ->
            val first = rows.first()
            val byEx = rows.groupBy { it.exName }.entries.map { (name, exRows) ->
                val sets = exRows.mapIndexed { i, r ->
                    WorkoutSetLog(
                        setNumber = i + 1,
                        type = r.type,
                        reps = r.reps,
                        weightKg = r.wKg,
                        completed = true
                    )
                }
                ExerciseLogEntry(
                    exerciseId = "imp-" + name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-").trim('-'),
                    exerciseName = name,
                    primaryMuscle = guessMuscle(name),
                    sets = sets
                )
            }
            GymSessionRecord(
                workoutId = "imp-${first.epochMs}-$sIdx",
                title = first.title,
                startedAtEpochMs = first.epochMs,
                durationMinutes = (byEx.sumOf { it.sets.size } * 3).coerceAtLeast(15),
                entries = byEx,
                totalVolumeKg = GymMath.sessionVolumeKg(byEx),
                totalSets = GymMath.completedWorkingSets(byEx),
                prCount = 0,
                notes = "Imported from $fmt"
            )
        }

        return ImportedWorkoutPreview(
            sourceFormat = fmt,
            sessionCount = sessions.size,
            exerciseCount = parsed.map { it.exName.lowercase(Locale.ROOT) }.distinct().size,
            totalSets = parsed.size,
            sessions = sessions,
            warnings = warnings
        )
    }

    private fun detectFormat(headers: List<String>): String = when {
        "exercise_title" in headers && "start_time" in headers -> "Hevy"
        "workout name" in headers && "set order" in headers -> "Strong"
        "exercise name" in headers && "category" in headers -> "FitNotes"
        "exercise_title" in headers -> "Lyfta"
        "liftosaur" in headers.joinToString(" ") -> "Liftosaur"
        "jefit" in headers.joinToString(" ") -> "JEFIT"
        "stronglifts" in headers.joinToString(" ") -> "StrongLifts"
        else -> "Generic CSV"
    }

    private fun findCol(headers: List<String>, vararg candidates: String): Int {
        for (c in candidates) {
            val idx = headers.indexOfFirst { it == c }
            if (idx >= 0) return idx
        }
        for (c in candidates) {
            val idx = headers.indexOfFirst { it.contains(c) }
            if (idx >= 0) return idx
        }
        return -1
    }

    private fun parseFlexibleEpochMs(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        runCatching { return Instant.parse(raw).toEpochMilli() }
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss",
            "d MMM yyyy, HH:mm",
            "yyyy-MM-dd HH:mm"
        )
        for (p in patterns) {
            runCatching {
                val ldt = LocalDateTime.parse(raw, DateTimeFormatter.ofPattern(p, Locale.ENGLISH))
                return ldt.toInstant(ZoneOffset.UTC).toEpochMilli()
            }
        }
        runCatching {
            val ld = LocalDate.parse(raw.take(10))
            return ld.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        }
        return System.currentTimeMillis()
    }

    private fun guessMuscle(name: String): MuscleGroup {
        val n = name.lowercase(Locale.ROOT)
        return when {
            "bench" in n || "chest" in n || "push" in n || "fly" in n || "pec" in n -> MuscleGroup.CHEST
            "squat" in n || "leg press" in n || "quad" in n || "lunge" in n || "extension" in n && "leg" in n -> MuscleGroup.QUADS
            "rdl" in n || "hamstring" in n || "leg curl" in n -> MuscleGroup.HAMSTRINGS
            "hip thrust" in n || "glute" in n -> MuscleGroup.GLUTES
            "calf" in n -> MuscleGroup.CALVES
            "pull" in n || "row" in n || "lat" in n || "deadlift" in n -> MuscleGroup.BACK
            "curl" in n && "wrist" in n -> MuscleGroup.FOREARMS
            "curl" in n || "bicep" in n -> MuscleGroup.BICEPS
            "tricep" in n || "pushdown" in n || "skull" in n || "dip" in n -> MuscleGroup.TRICEPS
            "shoulder" in n || "ohp" in n || "press" in n || "lateral" in n || "delt" in n -> MuscleGroup.SHOULDERS
            else -> MuscleGroup.CORE
        }
    }

    fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        result.add(sb.toString())
        return result
    }

    // GPX 1.1 export & import
    fun exportGpx(name: String, points: List<RoutePoint>): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<gpx version="1.1" creator="Qore Health" xmlns="http://www.topografix.com/GPX/1/1">""")
        appendLine("  <trk><name>${xmlEscape(name)}</name><trkseg>")
        for (pt in points) {
            val iso = Instant.ofEpochMilli(pt.epochMs).toString()
            appendLine("""    <trkpt lat="${pt.latitude}" lon="${pt.longitude}"><time>$iso</time></trkpt>""")
        }
        appendLine("  </trkseg></trk></gpx>")
    }

    fun parseGpx(xml: String): List<RoutePoint> {
        val regex = Regex("""<trkpt[^>]*lat="([^"]+)"[^>]*lon="([^"]+)"[^>]*>(.*?)</trkpt>""", RegexOption.DOT_MATCHES_ALL)
        val timeRegex = Regex("""<time>([^<]+)</time>""")
        val now = System.currentTimeMillis()
        return regex.findAll(xml).mapIndexedNotNull { idx, m ->
            val lat = m.groupValues[1].toDoubleOrNull() ?: return@mapIndexedNotNull null
            val lon = m.groupValues[2].toDoubleOrNull() ?: return@mapIndexedNotNull null
            val timeStr = timeRegex.find(m.groupValues[3])?.groupValues?.get(1)
            val epoch = timeStr?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: (now + idx * 1000L)
            RoutePoint(latitude = lat, longitude = lon, epochMs = epoch, accuracyMeters = 5f)
        }.toList()
    }

    private fun xmlEscape(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    /**
     * Offline meal-text parser: paste any AI or notes breakdown (e.g. "Chicken bowl: 540 kcal, 45g protein, 50g carbs, 16g fat")
     * and turn it straight into structured Nutrition entries without calling any network service.
     */
    fun parseMealTextOffline(rawText: String): List<ParsedMealItem> {
        val lines = rawText.lineSequence().map { it.trim().trimStart('-', '*', '•', ' ') }.filter { it.isNotBlank() }
        val kcalRe = Regex("""(\d{2,4})\s*(?:kcal|calories|cal\b)""", RegexOption.IGNORE_CASE)
        val protRe = Regex("""(\d+(?:\.\d+)?)\s*g?\s*(?:protein|prot|\bp\b)""", RegexOption.IGNORE_CASE)
        val carbRe = Regex("""(\d+(?:\.\d+)?)\s*g?\s*(?:carbs?|carbohydrates?|\bc\b)""", RegexOption.IGNORE_CASE)
        val fatRe = Regex("""(\d+(?:\.\d+)?)\s*g?\s*(?:fat|\bf\b)""", RegexOption.IGNORE_CASE)
        return lines.mapNotNull { line ->
            val kcal = kcalRe.find(line)?.groupValues?.get(1)?.toIntOrNull() ?: return@mapNotNull null
            val p = protRe.find(line)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
            val c = carbRe.find(line)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
            val f = fatRe.find(line)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
            val name = line.substringBefore(':').substringBefore('-').trim().ifBlank { "Meal item" }.take(60)
            ParsedMealItem(name, kcal, p, c, f)
        }.toList()
    }
}
