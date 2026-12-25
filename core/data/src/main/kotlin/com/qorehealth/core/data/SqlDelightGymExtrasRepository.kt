package com.qorehealth.core.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.qorehealth.core.data.db.Body_measure
import com.qorehealth.core.data.db.Circuit_def
import com.qorehealth.core.data.db.Exercise_note_media
import com.qorehealth.core.data.db.Gym_pass
import com.qorehealth.core.data.db.Gym_place
import com.qorehealth.core.data.db.Journal_entry
import com.qorehealth.core.data.db.Nutrition_food_log
import com.qorehealth.core.data.db.Progress_photo
import com.qorehealth.core.data.db.QoreDatabase
import com.qorehealth.core.data.db.Recovery_session
import com.qorehealth.core.data.db.Supplement_def
import com.qorehealth.core.domain.model.BodyMeasureEntry
import com.qorehealth.core.domain.model.BodyMeasureKey
import com.qorehealth.core.domain.model.CircuitDef
import com.qorehealth.core.domain.model.CircuitStep
import com.qorehealth.core.domain.model.CustomPlace
import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseNoteMedia
import com.qorehealth.core.domain.model.GymPassEntry
import com.qorehealth.core.domain.model.JournalEntry
import com.qorehealth.core.domain.model.MealSlot
import com.qorehealth.core.domain.model.NutritionFoodLog
import com.qorehealth.core.domain.model.PassFormat
import com.qorehealth.core.domain.model.ProgressPhotoEntry
import com.qorehealth.core.domain.model.RecoveryKind
import com.qorehealth.core.domain.model.RecoverySessionRecord
import com.qorehealth.core.domain.model.SupplementDef
import com.qorehealth.core.domain.usecase.GymProgramsCatalog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class SqlDelightGymExtrasRepository(
    private val database: QoreDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    private val q = database.qoreDatabaseQueries

    suspend fun ensureStarterCircuitsSeeded() = withContext(ioDispatcher) {
        val seeded = q.selectGymMeta(META_CIRCUITS_SEEDED).executeAsOneOrNull()
        if (seeded == "1") return@withContext
        q.transaction {
            GymProgramsCatalog.starterCircuits.forEach { c ->
                q.upsertCircuit(c.id, c.name, c.rounds.toLong(), json.encodeToString(c.steps), if (c.isStarter) 1L else 0L)
            }
            q.upsertGymMeta(META_CIRCUITS_SEEDED, "1")
        }
    }

    fun observePlaces(): Flow<List<CustomPlace>> =
        q.selectGymPlaces().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertPlace(place: CustomPlace) = withContext(ioDispatcher) {
        q.upsertGymPlace(
            id = place.id,
            name = place.name.trim(),
            allowed_equipment_json = json.encodeToString(place.allowedEquipment.toList()),
            bar_weight_kg = place.barWeightKg,
            plate_counts_json = json.encodeToString(place.plateCountsKg),
            dumbbells_json = json.encodeToString(place.dumbbellsKg)
        )
    }

    suspend fun deletePlace(id: String) = withContext(ioDispatcher) { q.deleteGymPlaceById(id) }

    fun observeNoteMediaMap(): Flow<Map<String, ExerciseNoteMedia>> =
        q.selectAllExerciseNoteMedia().asFlow().mapToList(ioDispatcher).map { rows ->
            rows.associate { it.exercise_id to it.toDomain() }
        }

    suspend fun upsertNoteMedia(entry: ExerciseNoteMedia) = withContext(ioDispatcher) {
        q.upsertExerciseNoteMedia(entry.exerciseId, entry.note.trim(), entry.mediaPath, entry.mediaMimeType)
    }

    fun observeCircuits(): Flow<List<CircuitDef>> =
        q.selectCircuits().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertCircuit(circuit: CircuitDef) = withContext(ioDispatcher) {
        q.upsertCircuit(circuit.id, circuit.name.trim(), circuit.rounds.toLong(), json.encodeToString(circuit.steps), if (circuit.isStarter) 1L else 0L)
    }

    suspend fun deleteCircuit(id: String) = withContext(ioDispatcher) { q.deleteCircuitById(id) }

    fun observeRecoverySessions(): Flow<List<RecoverySessionRecord>> =
        q.selectRecoverySessions().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun saveRecoverySession(rec: RecoverySessionRecord) = withContext(ioDispatcher) {
        q.upsertRecoverySession(rec.id, rec.kind.name, rec.title.trim(), rec.startedAtEpochMs, rec.durationSeconds.toLong(), rec.notes.trim())
    }

    suspend fun deleteRecoverySession(id: String) = withContext(ioDispatcher) { q.deleteRecoverySessionById(id) }

    fun observeBodyMeasures(): Flow<List<BodyMeasureEntry>> =
        q.selectBodyMeasures().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertBodyMeasure(entry: BodyMeasureEntry) = withContext(ioDispatcher) {
        q.upsertBodyMeasure(
            entry.id,
            entry.dateEpochMs,
            entry.key.name,
            entry.value,
            entry.leftValue,
            entry.rightValue,
            entry.diastolicMmHg,
            entry.pulseBpm?.toLong(),
            entry.note.trim()
        )
    }

    suspend fun deleteBodyMeasure(id: String) = withContext(ioDispatcher) { q.deleteBodyMeasureById(id) }

    fun observeProgressPhotos(): Flow<List<ProgressPhotoEntry>> =
        q.selectProgressPhotos().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertProgressPhoto(entry: ProgressPhotoEntry) = withContext(ioDispatcher) {
        q.upsertProgressPhoto(entry.id, entry.epochMs, entry.filePath, entry.poseLabel, entry.weightKg, entry.note.trim())
    }

    suspend fun deleteProgressPhoto(id: String) = withContext(ioDispatcher) { q.deleteProgressPhotoById(id) }

    fun observeJournalEntries(): Flow<List<JournalEntry>> =
        q.selectJournalEntries().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertJournalEntry(entry: JournalEntry) = withContext(ioDispatcher) {
        q.upsertJournalEntry(
            entry.id,
            entry.epochMs,
            entry.title.trim(),
            entry.body.trim(),
            json.encodeToString(entry.tags),
            entry.photoPath,
            entry.linkedSessionId
        )
    }

    suspend fun deleteJournalEntry(id: String) = withContext(ioDispatcher) { q.deleteJournalEntryById(id) }

    fun observeGymPasses(): Flow<List<GymPassEntry>> =
        q.selectGymPasses().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertGymPass(pass: GymPassEntry) = withContext(ioDispatcher) {
        q.upsertGymPass(pass.id, pass.name.trim(), pass.code.trim(), pass.format.name, pass.memberNumber.trim(), pass.photoPath, pass.colorIndex.toLong())
    }

    suspend fun deleteGymPass(id: String) = withContext(ioDispatcher) { q.deleteGymPassById(id) }

    fun observeFoodLogs(dateIso: String): Flow<List<NutritionFoodLog>> =
        q.selectFoodLogsForDate(dateIso).asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertFoodLog(entry: NutritionFoodLog) = withContext(ioDispatcher) {
        q.upsertFoodLog(
            entry.id, entry.dateIso, entry.slot.name, entry.name.trim(),
            entry.caloriesKcal.toLong(), entry.proteinGrams, entry.carbsGrams, entry.fatGrams, entry.servings
        )
    }

    suspend fun deleteFoodLog(id: String) = withContext(ioDispatcher) { q.deleteFoodLogById(id) }

    fun observeWaterMl(dateIso: String): Flow<Int> =
        q.selectWaterForDate(dateIso).asFlow().mapToList(ioDispatcher).map { it.firstOrNull()?.toInt() ?: 0 }

    suspend fun addWaterMl(dateIso: String, deltaMl: Int) = withContext(ioDispatcher) {
        val current = q.selectWaterForDate(dateIso).executeAsOneOrNull()?.toInt() ?: 0
        q.upsertWaterForDate(dateIso, (current + deltaMl).coerceAtLeast(0).toLong())
    }

    fun observeSupplements(): Flow<List<SupplementDef>> =
        q.selectSupplements().asFlow().mapToList(ioDispatcher).map { rows -> rows.map { it.toDomain() } }

    suspend fun upsertSupplement(supp: SupplementDef) = withContext(ioDispatcher) {
        q.upsertSupplement(supp.id, supp.name.trim(), supp.doseLabel.trim(), supp.stockCount.coerceAtLeast(0).toLong(), if (supp.takenToday) 1L else 0L)
    }

    suspend fun deleteSupplement(id: String) = withContext(ioDispatcher) { q.deleteSupplementById(id) }

    suspend fun deleteAllExtras() = withContext(ioDispatcher) {
        q.transaction {
            q.deleteAllGymExtras()
            q.deleteAllExerciseNoteMedia()
            q.deleteAllCircuits()
            q.deleteAllRecoverySessions()
            q.deleteAllBodyMeasures()
            q.deleteAllProgressPhotos()
            q.deleteAllJournalEntries()
            q.deleteAllGymPasses()
            q.deleteAllFoodLogs()
            q.deleteAllWaterLogs()
            q.deleteAllSupplements()
        }
    }

    private fun Gym_place.toDomain() = CustomPlace(
        id = id,
        name = name,
        allowedEquipment = runCatching { json.decodeFromString<List<EquipmentType>>(allowed_equipment_json).toSet() }
            .getOrDefault(EquipmentType.entries.toSet()),
        barWeightKg = bar_weight_kg,
        plateCountsKg = runCatching { json.decodeFromString<Map<Double, Int>>(plate_counts_json) }
            .getOrDefault(CustomPlace.defaultMetricPlates()),
        dumbbellsKg = runCatching { json.decodeFromString<List<Double>>(dumbbells_json) }.getOrDefault(emptyList())
    )

    private fun Exercise_note_media.toDomain() = ExerciseNoteMedia(
        exerciseId = exercise_id,
        note = note,
        mediaPath = media_path,
        mediaMimeType = media_mime_type
    )

    private fun Circuit_def.toDomain() = CircuitDef(
        id = id,
        name = name,
        rounds = rounds.toInt(),
        steps = runCatching { json.decodeFromString<List<CircuitStep>>(steps_json) }.getOrDefault(emptyList()),
        isStarter = is_starter != 0L
    )

    private fun Recovery_session.toDomain() = RecoverySessionRecord(
        id = id,
        kind = runCatching { RecoveryKind.valueOf(kind) }.getOrDefault(RecoveryKind.BREATHWORK),
        title = title,
        startedAtEpochMs = started_at_epoch_ms,
        durationSeconds = duration_seconds.toInt(),
        notes = notes
    )

    private fun Body_measure.toDomain() = BodyMeasureEntry(
        id = id,
        dateEpochMs = date_epoch_ms,
        key = runCatching { BodyMeasureKey.valueOf(measure_key) }.getOrDefault(BodyMeasureKey.WEIGHT),
        value = val_,
        leftValue = left_val,
        rightValue = right_val,
        diastolicMmHg = diastolic_mmhg,
        pulseBpm = pulse_bpm?.toInt(),
        note = note
    )

    private fun Progress_photo.toDomain() = ProgressPhotoEntry(
        id = id,
        epochMs = epoch_ms,
        filePath = file_path,
        poseLabel = pose_label,
        weightKg = weight_kg,
        note = note
    )

    private fun Journal_entry.toDomain() = JournalEntry(
        id = id,
        epochMs = epoch_ms,
        title = title,
        body = body,
        tags = runCatching { json.decodeFromString<List<String>>(tags_json) }.getOrDefault(emptyList()),
        photoPath = photo_path,
        linkedSessionId = linked_session_id
    )

    private fun Gym_pass.toDomain() = GymPassEntry(
        id = id,
        name = name,
        code = code,
        format = runCatching { PassFormat.valueOf(format) }.getOrDefault(PassFormat.QR),
        memberNumber = member_number,
        photoPath = photo_path,
        colorIndex = color_index.toInt()
    )

    private fun Nutrition_food_log.toDomain() = NutritionFoodLog(
        id = id,
        dateIso = date_iso,
        slot = runCatching { MealSlot.valueOf(slot) }.getOrDefault(MealSlot.SNACK),
        name = name,
        caloriesKcal = calories_kcal.toInt(),
        proteinGrams = protein_grams,
        carbsGrams = carbs_grams,
        fatGrams = fat_grams,
        servings = servings
    )

    private fun Supplement_def.toDomain() = SupplementDef(
        id = id,
        name = name,
        doseLabel = dose_label,
        stockCount = stock_count.toInt(),
        takenToday = taken_today != 0L
    )

    companion object {
        private const val META_CIRCUITS_SEEDED = "starter_circuits_seeded"
    }
}
