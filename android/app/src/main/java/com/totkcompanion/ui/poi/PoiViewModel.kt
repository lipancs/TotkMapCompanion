package com.totkcompanion.ui.poi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totkcompanion.data.connection.ConnectionManager
import com.totkcompanion.data.repository.PoiRepository
import com.totkcompanion.domain.AppLanguage
import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.PoiGroup
import com.totkcompanion.domain.PoiWithProgress
import com.totkcompanion.ui.i18n.localizeRegion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PoiFilter(val label: String, val labelEn: String) {
    ALL("全部", "All"),
    INCOMPLETE("未完成", "Incomplete"),
    COMPLETED("已完成", "Completed"),
    FAVORITES("收藏", "Favorites");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.EN) labelEn else label
}

data class PoiUiState(
    val search: String = "",
    val filter: PoiFilter = PoiFilter.ALL,
    val group: PoiGroup? = null,
    val gameState: GameState? = null,
    val items: List<PoiWithProgress> = emptyList(),
)

class PoiViewModel(
    connectionManager: ConnectionManager,
    private val poiRepository: PoiRepository,
) : ViewModel() {
    private val search = MutableStateFlow("")
    private val filter = MutableStateFlow(PoiFilter.ALL)
    private val group = MutableStateFlow<PoiGroup?>(null)

    val uiState: StateFlow<PoiUiState> = combine(
        search,
        filter,
        group,
        connectionManager.gameState,
        poiRepository.poisWithProgress,
    ) { query, statusFilter, groupFilter, gameState, allPois ->
        val needle = query.trim()
        val items = allPois.asSequence()
            .filter { groupFilter == null || it.poi.category.group == groupFilter }
            .filter { item ->
                when (statusFilter) {
                    PoiFilter.ALL -> true
                    PoiFilter.INCOMPLETE -> !item.completed
                    PoiFilter.COMPLETED -> item.completed
                    PoiFilter.FAVORITES -> item.favorite
                }
            }
            .filter { item ->
                needle.isEmpty() ||
                    item.poi.name.contains(needle, ignoreCase = true) ||
                    item.poi.nameZh.contains(needle, ignoreCase = true) ||
                    item.poi.region?.contains(needle, ignoreCase = true) == true ||
                    localizeRegion(item.poi.region, AppLanguage.ZH)?.contains(needle, ignoreCase = true) == true ||
                    item.poi.description?.contains(needle, ignoreCase = true) == true ||
                    item.poi.descriptionZh?.contains(needle, ignoreCase = true) == true
            }
            .sortedWith(compareBy({ it.poi.category.ordinal }, { it.poi.name }))
            .toList()
        PoiUiState(
            search = query,
            filter = statusFilter,
            group = groupFilter,
            gameState = gameState,
            items = items,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PoiUiState(),
    )

    fun setSearch(value: String) {
        search.value = value
    }

    fun setFilter(value: PoiFilter) {
        filter.value = value
    }

    fun setGroup(value: PoiGroup?) {
        group.value = value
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

    fun setNote(poiId: String, note: String?) {
        viewModelScope.launch {
            poiRepository.setNote(poiId, note)
        }
    }
}
