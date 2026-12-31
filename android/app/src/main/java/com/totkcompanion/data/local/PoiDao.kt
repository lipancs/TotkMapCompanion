package com.totkcompanion.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PoiDao {
    @Query("SELECT * FROM pois ORDER BY category, name, id")
    fun observePois(): Flow<List<PoiEntity>>

    @Query("SELECT * FROM poi_progress")
    fun observeProgress(): Flow<List<PoiProgressEntity>>

    @Query("SELECT COUNT(*) FROM pois")
    suspend fun count(): Int

    @Query("DELETE FROM pois")
    suspend fun deleteAllPois()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPois(pois: List<PoiEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: PoiProgressEntity)

    @Query("SELECT * FROM poi_progress WHERE poiId = :poiId")
    suspend fun progressFor(poiId: String): PoiProgressEntity?

    @Query("DELETE FROM poi_progress WHERE poiId = :poiId")
    suspend fun deleteProgress(poiId: String)
}

@Dao
interface TrailDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(point: TrailPointEntity)

    @Query("SELECT * FROM trail_points ORDER BY timestamp DESC LIMIT 2000")
    fun observeRecent(): Flow<List<TrailPointEntity>>

    @Query("DELETE FROM trail_points WHERE id NOT IN (SELECT id FROM trail_points ORDER BY timestamp DESC LIMIT 2000)")
    suspend fun prune()

    @Query("DELETE FROM trail_points")
    suspend fun clear()
}
