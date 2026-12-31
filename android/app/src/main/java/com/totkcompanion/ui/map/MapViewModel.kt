package com.totkcompanion.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totkcompanion.data.connection.ConnectionManager
import com.totkcompanion.data.repository.PoiRepository
import com.totkcompanion.data.repository.TrailRepository
import com.totkcompanion.data.settings.ConnectionSettings
import com.totkcompanion.data.settings.LayerSelection
import com.totkcompanion.data.settings.MapMode
import com.totkcompanion.data.settings.SettingsStore
import com.totkcompanion.domain.ConnectionState
import com.totkcompanion.domain.AppLanguage
import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.MapProjection
import com.totkcompanion.domain.PoiWithProgress
import com.totkcompanion.domain.TrailPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.floor

data class NearbyPoi(
    val item: PoiWithProgress,
    val distanceMeters: Double,
)

data class MapUiState(
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val gameState: GameState? = null,
    val lastError: String? = null,
    val layerSelection: LayerSelection = LayerSelection.AUTO,
    val activeLayer: MapLayer = MapLayer.SURFACE,
    val followLink: Boolean = true,
    val visibleCategories: Set<String> = ConnectionSettings.defaultVisibleCategories,
    val mapImageUri: String? = null,
    val mapMode: MapMode = MapMode.FULL,
    val radarRadius: Double = 200.0,
    val hideCompleted: Boolean = false,
    val showTrail: Boolean = true,
    val showFog: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.ZH,
    val nearbyPois: List<NearbyPoi> = emptyList(),
    val trail: List<TrailPoint> = emptyList(),
    val visitedCells: Set<Pair<Int, Int>> = emptySet(),
    val layerPois: List<PoiWithProgress> = emptyList(),
    val pois: List<PoiWithProgress> = emptyList(),
    val selectedPoi: PoiWithProgress? = null,
)

class MapViewModel(
    private val settingsStore: SettingsStore,
    connectionManager: ConnectionManager,
    private val poiRepository: PoiRepository,
    private val trailRepository: TrailRepository,
) : ViewModel() {
    private val selectedPoiId = MutableStateFlow<String?>(null)

    private val connection = combine(
        connectionManager.connectionState,
        connectionManager.gameState,
        connectionManager.lastError,
    ) { state, game, error -> Triple(state, game, error) }

    private val selection = combine(
        settingsStore.settings,
        selectedPoiId,
    ) { settings, id -> settings to id }

    private val mapData = combine(
        poiRepository.poisWithProgress,
        trailRepository.trail,
    ) { pois, trail -> pois to trail }

    val uiState: StateFlow<MapUiState> = combine(
        selection,
        connection,
        mapData,
    ) { (settings, selectedId), (connectionState, gameState, lastError), (allPois, trail) ->
        val activeLayer = resolveLayer(settings.layerSelection, gameState)
        val layerPois = allPois.filter { it.poi.layer == activeLayer }
        val gameX = gameState?.x
        val gameZ = gameState?.z
        val visitedCells = if (settings.showFog) {
            buildSet {
                trail.forEach { point ->
                    if (point.layer == activeLayer) add(cellKey(point.x, point.z))
                }
                if (gameX != null && gameZ != null && gameState?.layer == activeLayer) {
                    add(cellKey(gameX, gameZ))
                }
            }
        } else {
            emptySet()
        }
        val baseFiltered = layerPois.filter { item ->
            item.poi.category.key in settings.visibleCategories &&
                (!settings.hideCompleted || !item.completed) &&
                (!settings.showFog || cellKey(item.poi.x, item.poi.z) in visitedCells)
        }
        val modeFiltered = when (settings.mapMode) {
            MapMode.FULL -> baseFiltered
            MapMode.RADAR -> if (gameX != null && gameZ != null) {
                baseFiltered.filter { item ->
                    MapProjection.distanceMeters(gameX, gameZ, item.poi.x, item.poi.z) <= settings.radarRadius
                }
            } else {
                emptyList()
            }
            MapMode.SPOILER_FREE -> baseFiltered.filter { it.completed || it.favorite }
        }
        val nearbyPois = if (gameX != null && gameZ != null) {
            modeFiltered.mapNotNull { item ->
                val distance = MapProjection.distanceMeters(gameX, gameZ, item.poi.x, item.poi.z)
                if (distance <= settings.radarRadius) NearbyPoi(item, distance) else null
            }
                .sortedBy { it.distanceMeters }
                .take(20)
        } else {
            emptyList()
        }
        MapUiState(
            connectionState = connectionState,
            gameState = gameState,
            lastError = lastError,
            layerSelection = settings.layerSelection,
            activeLayer = activeLayer,
            followLink = settings.followLink,
            visibleCategories = settings.visibleCategories,
            mapImageUri = settings.mapImageUris[activeLayer.key],
            mapMode = settings.mapMode,
            radarRadius = settings.radarRadius,
            hideCompleted = settings.hideCompleted,
            showTrail = settings.showTrail,
            showFog = settings.showFog,
            appLanguage = settings.appLanguage,
            nearbyPois = nearbyPois,
            trail = trail,
            visitedCells = visitedCells,
            layerPois = layerPois,
            pois = modeFiltered,
            selectedPoi = modeFiltered.firstOrNull { it.poi.id == selectedId },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState(),
    )

    fun setLayerSelection(selection: LayerSelection) {
        viewModelScope.launch {
            settingsStore.setLayerSelection(selection)
        }
    }

    fun setFollowLink(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setFollowLink(enabled)
        }
    }

    fun pauseFollow() {
        if (uiState.value.followLink) {
            setFollowLink(false)
        }
    }

    fun toggleCategory(categoryKey: String) {
        viewModelScope.launch {
            val current = settingsStore.settings.first().visibleCategories
            val updated = if (categoryKey in current) current - categoryKey else current + categoryKey
            settingsStore.setVisibleCategories(updated)
        }
    }

    fun setCategories(keys: Set<String>, enabled: Boolean) {
        viewModelScope.launch {
            val current = settingsStore.settings.first().visibleCategories
            val updated = if (enabled) current + keys else current - keys
            settingsStore.setVisibleCategories(updated)
        }
    }

    fun selectPoi(poiId: String?) {
        selectedPoiId.value = poiId
    }

    fun setMapImage(layer: MapLayer, uri: String?) {
        viewModelScope.launch {
            settingsStore.setMapImage(layer, uri)
        }
    }

    fun setMapMode(mode: MapMode) {
        viewModelScope.launch { settingsStore.setMapMode(mode) }
    }

    fun setRadarRadius(radius: Double) {
        viewModelScope.launch { settingsStore.setRadarRadius(radius) }
    }

    fun setHideCompleted(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setHideCompleted(enabled) }
    }

    fun setShowTrail(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setShowTrail(enabled) }
    }

    fun setShowFog(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setShowFog(enabled) }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsStore.setAppLanguage(language) }
    }

    fun clearTrail() {
        viewModelScope.launch { trailRepository.clear() }
    }

    fun toggleCompleted(poiId: String) {
        viewModelScope.launch {
            poiRepository.toggleCompleted(poiId)
        }
    }

    fun toggleFavorite(poiId: String) {
        viewModelScope.launch {
            poiRepository.toggleFavorite(poiId)
        }
    }

    private fun resolveLayer(selection: LayerSelection, gameState: GameState?): MapLayer = when (selection) {
        LayerSelection.AUTO -> gameState?.layer?.takeIf { it != MapLayer.UNKNOWN } ?: MapLayer.SURFACE
        LayerSelection.SURFACE -> MapLayer.SURFACE
        LayerSelection.SKY -> MapLayer.SKY
        LayerSelection.DEPTHS -> MapLayer.DEPTHS
    }

    private fun cellKey(x: Double, z: Double): Pair<Int, Int> =
        floor(x / MapProjection.FOG_CELL_SIZE).toInt() to
            floor(z / MapProjection.FOG_CELL_SIZE).toInt()
}
