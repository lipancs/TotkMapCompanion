package com.totkcompanion.domain

/**
 * Map coordinates use the same axes as the game: +X is east, +Z is south, so north (-Z) is up.
 * At 1/8 scale the 12 x 10 in-game map tiles cover x -6000..6000 and z -5000..5000.
 * The Sky, Surface and Depths share this horizontal coordinate system; only Y differs.
 */
object MapProjection {
    // Content area covered by the bundled/imported 1500x1200 map images.
    // The game's 12x10 tile grid (±6000 / ±5000) includes an empty outer margin.
    const val MIN_X: Double = -5000.0
    const val MAX_X: Double = 5000.0
    const val MIN_Z: Double = -4000.0
    const val MAX_Z: Double = 4000.0
    const val WORLD_WIDTH: Double = MAX_X - MIN_X
    const val WORLD_HEIGHT: Double = MAX_Z - MIN_Z
    const val GAME_UNITS_PER_MAP_UNIT: Double = 8.0

    /** Image top is north (game -Z), bottom is south (game +Z). */
    const val MAP_IMAGE_MIN_X: Double = MIN_X
    const val MAP_IMAGE_MAX_X: Double = MAX_X
    const val MAP_IMAGE_MIN_Z: Double = MIN_Z
    const val MAP_IMAGE_MAX_Z: Double = MAX_Z
    const val FOG_CELL_SIZE: Double = 500.0

    fun worldToMap(x: Double, z: Double): MapPoint =
        MapPoint(x / GAME_UNITS_PER_MAP_UNIT, z / GAME_UNITS_PER_MAP_UNIT)

    fun headingFromYaw(yaw: Double?): Double? =
        yaw?.let { normalizeDegrees(180.0 - it) }

    fun normalizeDegrees(degrees: Double): Double {
        val value = degrees % 360.0
        return if (value < 0.0) value + 360.0 else value
    }

    fun distanceMeters(ax: Double, az: Double, bx: Double, bz: Double): Double =
        kotlin.math.hypot(ax - bx, az - bz)

    fun isInsideWorld(x: Double, z: Double): Boolean =
        x in MIN_X..MAX_X && z in MIN_Z..MAX_Z
}

data class MapPoint(val x: Double, val y: Double)
