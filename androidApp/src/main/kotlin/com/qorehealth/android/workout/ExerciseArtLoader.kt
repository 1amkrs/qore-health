package com.qorehealth.android.workout

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.PathParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.Locale

data class LoadedExerciseArt(
    val frames: List<Path>,
    val bounds: Rect
)

/**
 * Loads and caches CC BY-SA 4.0 monochrome multi-frame SVG path animations
 * bundled offline under `assets/exercise_art/`.
 *
 * Some assets use 512x512 canvases and others use 1024x1024 or shifted origins,
 * so exact union bounds are computed once per slug for crisp centered scaling.
 *
 * Credits: Workout Guide (Bryl Lim), Everkinetic, Open Exercise Art (Alex Mollard).
 */
object ExerciseArtLoader {
    private val DEFAULT_BOUNDS = Rect(0f, 0f, 512f, 512f)
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var nameToSlug: Map<String, String>? = null
    private val artCache = LruCache<String, LoadedExerciseArt>(96)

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
        return map[norm]
            ?: map[norm.replace("dumbbell ", "db ")]
            ?: map[norm.replace("db ", "dumbbell ")]
    }

    fun hasArt(context: Context, exerciseName: String): Boolean =
        slugForExercise(context, exerciseName) != null

    fun getCached(context: Context, exerciseName: String): LoadedExerciseArt? {
        val slug = slugForExercise(context, exerciseName) ?: return null
        return artCache.get(slug)
    }

    suspend fun loadArt(context: Context, exerciseName: String): LoadedExerciseArt? = withContext(Dispatchers.IO) {
        val slug = slugForExercise(context, exerciseName) ?: return@withContext null
        artCache.get(slug)?.let { return@withContext it }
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
        if (frames.isEmpty()) return@withContext null
        val art = LoadedExerciseArt(frames = frames, bounds = computeUnionBounds(frames))
        artCache.put(slug, art)
        art
    }

    suspend fun loadFrames(context: Context, exerciseName: String): List<Path> =
        loadArt(context, exerciseName)?.frames.orEmpty()

    private fun computeUnionBounds(frames: List<Path>): Rect {
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (frame in frames) {
            val b = frame.getBounds()
            if (b.left.isFinite() && b.top.isFinite() && b.right.isFinite() && b.bottom.isFinite() &&
                b.width > 0f && b.height > 0f
            ) {
                if (b.left < minX) minX = b.left
                if (b.top < minY) minY = b.top
                if (b.right > maxX) maxX = b.right
                if (b.bottom > maxY) maxY = b.bottom
            }
        }
        val valid = minX.isFinite() && minY.isFinite() && maxX.isFinite() && maxY.isFinite() &&
            (maxX - minX) > 1f && (maxY - minY) > 1f
        return if (valid) Rect(minX, minY, maxX, maxY) else DEFAULT_BOUNDS
    }
}
