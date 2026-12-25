package com.qorehealth.android.workout

import android.content.Context
import com.qorehealth.core.domain.model.ExerciseDef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

object ExerciseAssetLoader {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun loadBundledExercises(context: Context): List<ExerciseDef> = withContext(Dispatchers.IO) {
        runCatching {
            context.assets.open("exercises.json").bufferedReader().use { reader ->
                json.decodeFromString<List<ExerciseDef>>(reader.readText())
            }
        }.getOrDefault(emptyList())
    }
}
