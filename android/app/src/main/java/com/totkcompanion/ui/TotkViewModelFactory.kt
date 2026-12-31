package com.totkcompanion.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.totkcompanion.AppContainer
import com.totkcompanion.ui.connection.ConnectionViewModel
import com.totkcompanion.ui.map.MapViewModel
import com.totkcompanion.ui.poi.PoiViewModel

class TotkViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(ConnectionViewModel::class.java) ->
            ConnectionViewModel(container.settingsStore, container.connectionManager) as T
        modelClass.isAssignableFrom(MapViewModel::class.java) ->
            MapViewModel(
                container.settingsStore,
                container.connectionManager,
                container.poiRepository,
                container.trailRepository,
            ) as T
        modelClass.isAssignableFrom(PoiViewModel::class.java) ->
            PoiViewModel(container.connectionManager, container.poiRepository) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
