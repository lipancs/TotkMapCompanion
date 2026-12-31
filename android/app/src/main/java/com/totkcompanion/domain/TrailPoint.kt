package com.totkcompanion.domain

data class TrailPoint(
    val x: Double,
    val z: Double,
    val y: Double?,
    val layer: MapLayer,
    val timestamp: Long,
)
