package com.totkcompanion.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.totkcompanion.domain.AppLanguage
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.PoiCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class LayerSelection(val key: String, val label: String, val labelEn: String) {
    AUTO("auto", "自动", "Auto"),
    SURFACE("surface", "地表", "Surface"),
    SKY("sky", "天空", "Sky"),
    DEPTHS("depths", "地底", "Depths");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.EN) labelEn else label

    companion object {
        fun fromKey(key: String?): LayerSelection =
            entries.firstOrNull { it.key == key } ?: AUTO
    }
}

enum class MapMode(val key: String, val label: String, val labelEn: String) {
    FULL("full", "完整", "Full"),
    RADAR("radar", "雷达", "Radar"),
    SPOILER_FREE("spoiler_free", "剧透保护", "Spoiler-free");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.EN) labelEn else label

    companion object {
        fun fromKey(key: String?): MapMode =
            entries.firstOrNull { it.key == key } ?: FULL
    }
}

data class ConnectionSettings(
    val host: String = "",
    val port: Int = 7777,
    val autoReconnect: Boolean = true,
    val layerSelection: LayerSelection = LayerSelection.AUTO,
    val followLink: Boolean = true,
    val visibleCategories: Set<String> = defaultVisibleCategories,
    val mapImageUris: Map<String, String> = emptyMap(),
    val mapMode: MapMode = MapMode.FULL,
    val radarRadius: Double = 200.0,
    val hideCompleted: Boolean = false,
    val showTrail: Boolean = true,
    val showFog: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.ZH,
) {
    companion object {
        val defaultVisibleCategories: Set<String> = PoiCategory.defaultVisible
    }
}

private val Context.settingsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "totk_companion")

class SettingsStore(private val context: Context) {

    private object Keys {
        val host = stringPreferencesKey("host")
        val port = intPreferencesKey("port")
        val autoReconnect = booleanPreferencesKey("auto_reconnect")
        val layerSelection = stringPreferencesKey("layer_selection")
        val followLink = booleanPreferencesKey("follow_link")
        val visibleCategories = stringSetPreferencesKey("visible_categories")
        val mapImageSurface = stringPreferencesKey("map_image_surface")
        val mapImageSky = stringPreferencesKey("map_image_sky")
        val mapImageDepths = stringPreferencesKey("map_image_depths")
        val mapMode = stringPreferencesKey("map_mode")
        val radarRadius = stringPreferencesKey("radar_radius")
        val hideCompleted = booleanPreferencesKey("hide_completed")
        val showTrail = booleanPreferencesKey("show_trail")
        val showFog = booleanPreferencesKey("show_fog")
        val appLanguage = stringPreferencesKey("app_language")
    }

    val settings: Flow<ConnectionSettings> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            ConnectionSettings(
                host = prefs[Keys.host] ?: "",
                port = prefs[Keys.port] ?: 7777,
                autoReconnect = prefs[Keys.autoReconnect] ?: true,
                layerSelection = LayerSelection.fromKey(prefs[Keys.layerSelection]),
                followLink = prefs[Keys.followLink] ?: true,
                visibleCategories = prefs[Keys.visibleCategories]
                    ?: ConnectionSettings.defaultVisibleCategories,
                mapImageUris = buildMap {
                    prefs[Keys.mapImageSurface]?.let { put(MapLayer.SURFACE.key, it) }
                    prefs[Keys.mapImageSky]?.let { put(MapLayer.SKY.key, it) }
                    prefs[Keys.mapImageDepths]?.let { put(MapLayer.DEPTHS.key, it) }
                },
                mapMode = MapMode.fromKey(prefs[Keys.mapMode]),
                radarRadius = prefs[Keys.radarRadius]?.toDoubleOrNull() ?: 200.0,
                hideCompleted = prefs[Keys.hideCompleted] ?: false,
                showTrail = prefs[Keys.showTrail] ?: true,
                showFog = prefs[Keys.showFog] ?: false,
                appLanguage = AppLanguage.fromKey(prefs[Keys.appLanguage]),
            )
        }

    suspend fun setHostPort(host: String, port: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.host] = host
            prefs[Keys.port] = port
        }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.autoReconnect] = enabled
        }
    }

    suspend fun setLayerSelection(selection: LayerSelection) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.layerSelection] = selection.key
        }
    }

    suspend fun setFollowLink(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.followLink] = enabled
        }
    }

    suspend fun setVisibleCategories(categories: Set<String>) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.visibleCategories] = categories
        }
    }

    suspend fun setMapImage(layer: MapLayer, uri: String?) {
        val key = when (layer) {
            MapLayer.SURFACE -> Keys.mapImageSurface
            MapLayer.SKY -> Keys.mapImageSky
            MapLayer.DEPTHS -> Keys.mapImageDepths
            MapLayer.UNKNOWN -> return
        }
        context.settingsDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = uri
            }
        }
    }

    suspend fun setMapMode(mode: MapMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.mapMode] = mode.key
        }
    }

    suspend fun setRadarRadius(radius: Double) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.radarRadius] = radius.coerceIn(50.0, 1000.0).toString()
        }
    }

    suspend fun setHideCompleted(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.hideCompleted] = enabled
        }
    }

    suspend fun setShowTrail(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.showTrail] = enabled
        }
    }

    suspend fun setShowFog(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.showFog] = enabled
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.appLanguage] = language.key
        }
    }
}
