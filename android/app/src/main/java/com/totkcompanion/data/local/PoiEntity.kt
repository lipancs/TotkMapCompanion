package com.totkcompanion.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pois")
data class PoiEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nameZh: String,
    val category: String,
    val layer: String,
    val x: Double,
    val z: Double,
    val y: Double?,
    val region: String?,
    val description: String?,
    val descriptionZh: String?,
    val source: String?,
)

@Entity(tableName = "poi_progress")
data class PoiProgressEntity(
    @PrimaryKey val poiId: String,
    val completed: Boolean = false,
    val favorite: Boolean = false,
    val note: String? = null,
    val updatedAt: Long = 0L,
)
