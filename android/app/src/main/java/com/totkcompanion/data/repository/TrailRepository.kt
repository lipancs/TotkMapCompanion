package com.totkcompanion.data.repository

import com.totkcompanion.data.local.AppDatabase
import com.totkcompanion.data.local.TrailPointEntity
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.TrailPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class TrailRepository(database: AppDatabase) {
    private val dao = database.trailDao()
    private var inserts = 0

    val trail: Flow<List<TrailPoint>> = dao.observeRecent().map { entities ->
        entities.asReversed().map { entity ->
            TrailPoint(
                x = entity.x,
                z = entity.z,
                y = entity.y,
                layer = MapLayer.fromKey(entity.layer),
                timestamp = entity.timestamp,
            )
        }
    }

    suspend fun add(point: TrailPoint) {
        dao.insert(
            TrailPointEntity(
                x = point.x,
                z = point.z,
                y = point.y,
                layer = point.layer.key,
                timestamp = point.timestamp,
            ),
        )
        inserts++
        if (inserts % 30 == 0) dao.prune()
    }

    suspend fun clear() {
        dao.clear()
    }
}
