package com.totkcompanion.ui.poi

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.MapProjection
import com.totkcompanion.domain.PoiGroup
import com.totkcompanion.domain.PoiWithProgress
import com.totkcompanion.ui.i18n.LocalAppLanguage
import com.totkcompanion.ui.i18n.appStrings
import com.totkcompanion.ui.i18n.localizeRegion
import com.totkcompanion.ui.poiCategoryColor
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PoiScreen(viewModel: PoiViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    var editing by remember { mutableStateOf<PoiWithProgress?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = state.search,
                onValueChange = viewModel::setSearch,
                placeholder = { Text(strings.searchPoiPlaceholder) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = state.group == null,
                    onClick = { viewModel.setGroup(null) },
                    label = { Text(strings.groupAll) },
                )
                PoiGroup.entries.forEach { group ->
                    FilterChip(
                        selected = state.group == group,
                        onClick = { viewModel.setGroup(group) },
                        label = { Text(group.label(language)) },
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PoiFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.setFilter(filter) },
                        label = { Text(filter.label(language)) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    String.format(strings.itemsCountFormat, state.items.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    strings.tapToEditNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(state.items, key = { it.poi.id }) { item ->
                PoiRow(
                    item = item,
                    gameState = state.gameState,
                    onToggleCompleted = { viewModel.toggleCompleted(item.poi.id) },
                    onToggleFavorite = { viewModel.toggleFavorite(item.poi.id) },
                    onClick = { editing = item },
                )
            }
        }
    }

    editing?.let { item ->
        NoteDialog(
            item = item,
            onDismiss = { editing = null },
            onSave = { note ->
                viewModel.setNote(item.poi.id, note)
                editing = null
            },
        )
    }
}

@Composable
private fun PoiRow(
    item: PoiWithProgress,
    gameState: GameState?,
    onToggleCompleted: () -> Unit,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(poiCategoryColor(item.poi.category), CircleShape),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.poi.displayName(language),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    append(item.poi.category.label(language))
                    append(" · ")
                    append(item.poi.layer.label(language))
                    item.poi.region?.takeIf { it.isNotBlank() }?.let {
                        append(" · ")
                        append(localizeRegion(it, language))
                    }
                    append(" · x=")
                    append(item.poi.x.roundToInt())
                    append(" z=")
                    append(item.poi.z.roundToInt())
                    distanceText(item, gameState)?.let {
                        append(" · ")
                        append(it)
                    }
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.note.isNullOrBlank()) {
                    Text(
                        "${strings.notePrefix}${item.note}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = if (item.favorite) {
                        strings.unfavoriteDesc
                    } else {
                        strings.favoriteDesc
                    },
                    tint = if (item.favorite) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                )
            }
            IconButton(onClick = onToggleCompleted) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = if (item.completed) {
                        strings.markUndoneDesc
                    } else {
                        strings.markDoneDesc
                    },
                    tint = if (item.completed) {
                        androidx.compose.ui.graphics.Color(0xFF4CAF50)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    }
}

@Composable
private fun NoteDialog(
    item: PoiWithProgress,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    var text by remember(item.poi.id) { mutableStateOf(item.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(item.poi.displayName(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${item.poi.category.label(language)} · ${item.poi.layer.label(language)} · x=${item.poi.x.roundToInt()} z=${item.poi.z.roundToInt()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(strings.noteLabel) },
                    minLines = 3,
                    maxLines = 6,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
    )
}

private fun distanceText(item: PoiWithProgress, gameState: GameState?): String? {
    val x = gameState?.x ?: return null
    val z = gameState.z ?: return null
    val meters = MapProjection.distanceMeters(x, z, item.poi.x, item.poi.z)
    return if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1f km", meters / 1_000.0)
    } else {
        "${meters.roundToInt()} m"
    }
}
