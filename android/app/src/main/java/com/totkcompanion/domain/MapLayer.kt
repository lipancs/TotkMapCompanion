package com.totkcompanion.domain

enum class MapLayer(val key: String, val label: String, val labelEn: String) {
    SURFACE("surface", "地表", "Surface"),
    SKY("sky", "天空", "Sky"),
    DEPTHS("depths", "地底", "Depths"),
    UNKNOWN("unknown", "未知", "Unknown");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.EN) labelEn else label

    companion object {
        fun fromKey(key: String?): MapLayer = entries.firstOrNull { it.key == key } ?: UNKNOWN
    }
}

/**
 * Recomp's `pos` response has no layer field. The reference project derives the layer from the
 * world Y coordinate: y >= 750 is Sky, y < -50 is Depths, everything in between is Surface.
 */
object LayerDetector {
    const val SKY_MIN_Y: Double = 750.0
    const val DEPTHS_MAX_Y: Double = -50.0

    fun detect(y: Double?): MapLayer = when {
        y == null -> MapLayer.UNKNOWN
        y >= SKY_MIN_Y -> MapLayer.SKY
        y < DEPTHS_MAX_Y -> MapLayer.DEPTHS
        else -> MapLayer.SURFACE
    }
}
