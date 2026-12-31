package com.totkcompanion.ui

import androidx.compose.ui.graphics.Color
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.PoiCategory
import com.totkcompanion.domain.PoiGroup

fun poiCategoryColor(category: PoiCategory): Color = when (category) {
    PoiCategory.SHRINE -> Color(0xFFE8C15A)
    PoiCategory.KOROK -> Color(0xFF74C69D)
    PoiCategory.LIGHTROOT -> Color(0xFFC084FC)
    PoiCategory.TOWER -> Color(0xFF60A5FA)
    PoiCategory.DISPENSER -> Color(0xFFFB923C)
    else -> when (category.group) {
        PoiGroup.COLLECTIBLE -> Color(0xFFE8C15A)
        PoiGroup.LOCATION -> Color(0xFF60A5FA)
        PoiGroup.SERVICE -> Color(0xFFFB923C)
        PoiGroup.MONSTER -> Color(0xFFEF4444)
        PoiGroup.OTHER -> Color(0xFF94A3B8)
    }
}

fun layerBackground(layer: MapLayer): Color = when (layer) {
    MapLayer.SURFACE -> Color(0xFF15251C)
    MapLayer.SKY -> Color(0xFF1D2B3F)
    MapLayer.DEPTHS -> Color(0xFF221A2B)
    MapLayer.UNKNOWN -> Color(0xFF1A1D21)
}

val CompletedPoiColor: Color = Color(0xFF5B6570)
