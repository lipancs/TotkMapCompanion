package com.totkcompanion.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.totkcompanion.data.local.AppDatabase
import com.totkcompanion.data.local.PoiEntity
import com.totkcompanion.data.local.PoiProgressEntity
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.Poi
import com.totkcompanion.domain.PoiCategory
import com.totkcompanion.domain.PoiWithProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class PoiFile(
    val version: Int = 1,
    val pois: List<PoiSeed> = emptyList(),
)

@Serializable
private data class PoiSeed(
    val id: String,
    val name: String,
    @SerialName("name_zh") val nameZh: String = "",
    val category: String,
    val layer: String,
    val x: Double,
    val z: Double,
    val y: Double? = null,
    val region: String? = null,
    val description: String? = null,
    @SerialName("description_zh") val descriptionZh: String? = null,
    val source: String? = null,
)

class PoiRepository(
    private val database: AppDatabase,
    context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val assets = context.assets
    private val seedMeta = context.getSharedPreferences("poi_meta", Context.MODE_PRIVATE)
    private val dao = database.poiDao()
    private val seedJson: Json = json

    val poisWithProgress: Flow<List<PoiWithProgress>> =
        combine(dao.observePois(), dao.observeProgress()) { pois, progress ->
            val progressById = progress.associateBy { it.poiId }
            pois.map { entity ->
                val item = progressById[entity.id]
                PoiWithProgress(
                    poi = entity.toDomain(),
                    completed = item?.completed ?: false,
                    favorite = item?.favorite ?: false,
                    note = item?.note,
                )
            }
        }

    suspend fun ensureSeeded() {
        val storedVersion = seedMeta.getInt(KEY_SEED_VERSION, 0)
        if (dao.count() > 0 && storedVersion >= SEED_VERSION) return
        val text = assets.open("poi/pois.json").bufferedReader().use { it.readText() }
        val file = seedJson.decodeFromString(PoiFile.serializer(), text)
        database.withTransaction {
            // Progress lives in a separate table keyed by the stable POI id.
            dao.deleteAllPois()
            dao.insertPois(file.pois.map { it.toEntity() })
        }
        seedMeta.edit().putInt(KEY_SEED_VERSION, SEED_VERSION).apply()
    }

    suspend fun toggleCompleted(poiId: String) = mutate(poiId) { current ->
        current.copy(completed = !current.completed)
    }

    suspend fun toggleFavorite(poiId: String) = mutate(poiId) { current ->
        current.copy(favorite = !current.favorite)
    }

    suspend fun setNote(poiId: String, note: String?) {
        val value = note?.trim()?.ifEmpty { null }
        mutate(poiId) { current -> current.copy(note = value) }
    }

    private suspend fun mutate(
        poiId: String,
        transform: (PoiProgressEntity) -> PoiProgressEntity,
    ) {
        val current = dao.progressFor(poiId) ?: PoiProgressEntity(poiId = poiId)
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        if (!updated.completed && !updated.favorite && updated.note == null) {
            dao.deleteProgress(poiId)
        } else {
            dao.upsertProgress(updated)
        }
    }

    private fun PoiEntity.toDomain(): Poi = Poi(
        id = id,
        name = name,
        nameZh = nameZh.ifBlank { name },
        category = PoiCategory.fromKey(category),
        layer = MapLayer.fromKey(layer),
        x = x,
        z = z,
        y = y,
        region = region,
        description = description,
        descriptionZh = descriptionZh,
        source = source,
    )

    private fun PoiSeed.toEntity(): PoiEntity = PoiEntity(
        id = id,
        name = name,
        nameZh = nameZh.ifBlank { name },
        category = PoiCategory.fromKey(category).key,
        layer = MapLayer.fromKey(layer).key,
        x = x,
        z = z,
        y = y,
        region = region,
        description = description,
        descriptionZh = descriptionZh,
        source = source,
    )

    private companion object {
        const val KEY_SEED_VERSION = "seed_version"
        const val SEED_VERSION = 4
    }
}
