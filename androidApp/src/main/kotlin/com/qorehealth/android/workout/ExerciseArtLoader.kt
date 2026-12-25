package com.qorehealth.android.workout

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.PathParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * Loads and caches CC BY-SA 4.0 monochrome 512x512 multi-frame SVG path animations
 * bundled offline under `assets/exercise_art/`.
 *
 * Credits: Workout Guide (Bryl Lim), Everkinetic, Open Exercise Art (Alex Mollard).
 */
object ExerciseArtLoader {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var nameToSlug: Map<String, String>? = null
    private val pathCache = LruCache<String, List<Path>>(48)

    private fun normalize(name: String): String =
        name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun ensureMap(context: Context): Map<String, String> {
        nameToSlug?.let { return it }
        return synchronized(this) {
            nameToSlug ?: runCatching {
                val raw = context.assets.open("exercise_art_map.json").bufferedReader().use { it.readText() }
                json.decodeFromString<Map<String, String>>(raw)
            }.getOrDefault(emptyMap()).also { nameToSlug = it }
        }
    }

    fun slugForExercise(context: Context, exerciseName: String): String? {
        val map = ensureMap(context)
        val norm = normalize(exerciseName)
        return map[norm] ?: map[norm.replace("dumbbell ", "db ")]
    }

    suspend fun loadFrames(context: Context, exerciseName: String): List<Path> = withContext(Dispatchers.IO) {
        val slug = slugForExercise(context, exerciseName) ?: return@withContext emptyList()
        pathCache.get(slug)?.let { return@withContext it }
        val frames = runCatching {
            val text = context.assets.open("exercise_art/$slug.txt").bufferedReader().use { it.readText() }
            text.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { line ->
                    runCatching {
                        PathParser().parsePathString(line).toPath().apply {
                            fillType = PathFillType.EvenOdd
                        }
                    }.getOrNull()
                }
                .toList()
        }.getOrDefault(emptyList())
        if (frames.isNotEmpty()) {
            pathCache.put(slug, frames)
        }
        frames
    }
}
