package com.totkcompanion.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trail_points")
data class TrailPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val x: Double,
    val z: Double,
    val y: Double?,
    val layer: String,
    val timestamp: Long,
)
