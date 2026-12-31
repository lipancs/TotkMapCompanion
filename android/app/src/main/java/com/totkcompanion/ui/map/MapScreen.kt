package com.totkcompanion.ui.map

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.totkcompanion.data.settings.LayerSelection
import com.totkcompanion.data.settings.MapMode
import com.totkcompanion.domain.AppLanguage
import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.MapProjection
import com.totkcompanion.domain.PoiCategory
import com.totkcompanion.domain.PoiGroup
import com.totkcompanion.domain.PoiWithProgress
import com.totkcompanion.ui.i18n.LocalAppLanguage
import com.totkcompanion.ui.i18n.appStrings
import com.totkcompanion.ui.i18n.localizeRegion
import com.totkcompanion.ui.i18n.localizeMessage
import com.totkcompanion.ui.poiCategoryColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    viewModel: MapViewModel,
    initialMenuOpen: Boolean = false,
    initialNearbyOpen: Boolean = false,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = appStrings(LocalAppLanguage.current)
    val context = LocalContext.current
    var menuOpen by rememberSaveable { mutableStateOf(initialMenuOpen) }
    var nearbyOpen by rememberSaveable { mutableStateOf(initialNearbyOpen) }
    LaunchedEffect(initialMenuOpen) {
        if (initialMenuOpen) menuOpen = true
    }
    LaunchedEffect(initialNearbyOpen) {
        if (initialNearbyOpen) nearbyOpen = true
    }
    val background by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = state.activeLayer,
        key2 = state.mapImageUri,
    ) {
        value = withContext(Dispatchers.IO) {
            loadMapBackground(context, state.activeLayer, state.mapImageUri)
        }
    }
    val tilePack by produceState<MapTilePack?>(
        initialValue = null,
        key1 = state.activeLayer,
    ) {
        value = withContext(Dispatchers.IO) {
            MapTilePack.detect(context, state.activeLayer)
        }
    }
    val importMapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.setMapImage(state.activeLayer, uri.toString())
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        MapHeader(state = state)
        Box(modifier = Modifier
            .weight(1f)
            .fillMaxWidth()) {
            MapCanvas(
                pois = state.pois,
                link = state.gameState,
                layer = state.activeLayer,
                backgroundImage = background,
                tilePack = tilePack,
                trail = state.trail,
                showTrail = state.showTrail,
                showFog = state.showFog,
                visitedCells = state.visitedCells,
                followLink = state.followLink,
                selectedPoiId = state.selectedPoi?.poi?.id,
                menuOpen = menuOpen,
                onCloseMenu = { menuOpen = false },
                onSelectPoi = viewModel::selectPoi,
                onUserPan = viewModel::pauseFollow,
                modifier = Modifier.fillMaxSize(),
            )
            if (menuOpen) {
                MapElementMenu(
                    state = state,
                    viewModel = viewModel,
                    hasTiles = tilePack != null,
                    hasBackground = background != null || tilePack != null,
                    hasCustomImage = state.mapImageUri != null,
                    onClose = { menuOpen = false },
                    onImportMap = { importMapLauncher.launch(arrayOf("image/*")) },
                    onClearMap = { viewModel.setMapImage(state.activeLayer, null) },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxHeight()
                        .width(280.dp),
                )
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(onClick = { menuOpen = true }) {
                        Text(strings.mapElementsButton)
                    }
                    FilledTonalButton(onClick = { nearbyOpen = !nearbyOpen }) {
                        Text(strings.nearbyButton)
                    }
                }
            }
            if (nearbyOpen) {
                NearbyPanel(
                    state = state,
                    viewModel = viewModel,
                    onClose = { nearbyOpen = false },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                )
            } else state.selectedPoi?.let { item ->
                SelectedPoiCard(
                    item = item,
                    link = state.gameState,
                    onClose = { viewModel.selectPoi(null) },
                    onToggleCompleted = { viewModel.toggleCompleted(item.poi.id) },
                    onToggleFavorite = { viewModel.toggleFavorite(item.poi.id) },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun MapHeader(state: MapUiState) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(strings.liveMapTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${state.connectionState.label(language)} · ${state.activeLayer.label(language)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            val positionText = linkPositionText(state.gameState, language, strings)
            if (state.lastError != null) {
                Text(
                    localizeMessage(state.lastError, language).orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            } else if (positionText == null) {
                Text(
                    strings.waitingForGamePosition,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    positionText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CategoryCheck(
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(
                if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
            )
            .border(
                width = 1.5.dp,
                color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(3.dp),
            )
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun MapElementMenu(
    state: MapUiState,
    viewModel: MapViewModel,
    hasTiles: Boolean,
    hasBackground: Boolean,
    hasCustomImage: Boolean,
    onClose: () -> Unit,
    onImportMap: () -> Unit,
    onClearMap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    val groupExpanded = remember { mutableStateMapOf<String, Boolean>() }
    val categoryCounts = remember(state.layerPois) {
        state.layerPois.groupingBy { it.poi.category.key }.eachCount()
    }
    var localRadius by remember(state.radarRadius) {
        mutableStateOf(state.radarRadius.toFloat())
    }

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    strings.mapElementsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) { Text(strings.collapse) }
            }

            Text(strings.mapLayerLabel, style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LayerSelection.entries.forEach { option ->
                    FilterChip(
                        selected = state.layerSelection == option,
                        onClick = { viewModel.setLayerSelection(option) },
                        label = { Text(option.label(language)) },
                    )
                }
            }

            Text(strings.mapModeLabel, style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mapMode == mode,
                        onClick = { viewModel.setMapMode(mode) },
                        label = { Text(mode.label(language)) },
                    )
                }
            }
            if (state.mapMode == MapMode.SPOILER_FREE) {
                Text(
                    strings.spoilerFreeHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.mapMode == MapMode.RADAR) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${strings.radarRadiusPrefix} ${localRadius.roundToInt()} m",
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Slider(
                        value = localRadius,
                        onValueChange = { localRadius = it },
                        onValueChangeFinished = { viewModel.setRadarRadius(localRadius.toDouble()) },
                        valueRange = 50f..1000f,
                        steps = 18,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 8.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = state.followLink,
                    onClick = { viewModel.setFollowLink(!state.followLink) },
                    label = { Text(strings.follow) },
                )
                FilterChip(
                    selected = state.hideCompleted,
                    onClick = { viewModel.setHideCompleted(!state.hideCompleted) },
                    label = { Text(strings.hideCompleted) },
                )
                FilterChip(
                    selected = state.showTrail,
                    onClick = { viewModel.setShowTrail(!state.showTrail) },
                    label = { Text(strings.herosPath) },
                )
                FilterChip(
                    selected = state.showFog,
                    onClick = { viewModel.setShowFog(!state.showFog) },
                    label = { Text(strings.fogOfWar) },
                )
            }
            if (state.showTrail || state.showFog) {
                TextButton(onClick = viewModel::clearTrail) {
                    Text(strings.clearTrail)
                }
            }

            HorizontalDivider()
            Text(strings.poiCategoriesLabel, style = MaterialTheme.typography.labelMedium)
            var categoryQuery by rememberSaveable { mutableStateOf("") }
            OutlinedTextField(
                value = categoryQuery,
                onValueChange = { categoryQuery = it },
                placeholder = { Text(strings.searchCategories) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            val query = categoryQuery.trim()
            PoiGroup.entries.forEach { group ->
                val categories = PoiCategory.entries.filter { category ->
                    category.group == group &&
                        (
                            query.isEmpty() ||
                                category.label.contains(query, ignoreCase = true) ||
                                category.labelEn.contains(query, ignoreCase = true)
                            )
                }
                if (categories.isEmpty()) return@forEach
                val selectedCount = categories.count { it.key in state.visibleCategories }
                val allSelected = selectedCount == categories.size
                val expanded = query.isNotEmpty() ||
                    (groupExpanded[group.key] ?: (selectedCount > 0))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { groupExpanded[group.key] = !expanded }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (expanded) "▾" else "▸", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(group.label(language), style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "$selectedCount/${categories.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    CategoryCheck(
                        checked = allSelected,
                        onToggle = {
                            viewModel.setCategories(
                                categories.map { it.key }.toSet(),
                                !allSelected,
                            )
                        },
                    )
                }
                if (expanded) {
                    categories.forEach { category ->
                        val count = categoryCounts[category.key] ?: 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleCategory(category.key) }
                                .padding(start = 18.dp, top = 1.dp, bottom = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryCheck(
                                checked = category.key in state.visibleCategories,
                                onToggle = { viewModel.toggleCategory(category.key) },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                category.label(language),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                count.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            HorizontalDivider()
            Text(strings.languageLabel, style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = state.appLanguage == AppLanguage.ZH,
                    onClick = { viewModel.setAppLanguage(AppLanguage.ZH) },
                    label = { Text(AppLanguage.ZH.label) },
                )
                FilterChip(
                    selected = state.appLanguage == AppLanguage.EN,
                    onClick = { viewModel.setAppLanguage(AppLanguage.EN) },
                    label = { Text(AppLanguage.EN.label) },
                )
            }

            HorizontalDivider()
            Text(strings.mapBackgroundLabel, style = MaterialTheme.typography.labelLarge)
            Text(
                when {
                    hasTiles -> strings.backgroundHdTiles
                    hasBackground -> strings.backgroundSingleImage
                    else -> strings.backgroundNotImported
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!hasTiles) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onImportMap) {
                        Text(strings.importMapImage)
                    }
                    if (hasCustomImage) {
                        TextButton(onClick = onClearMap) {
                            Text(strings.clear)
                        }
                    }
                }
            } else {
                Text(
                    strings.usingLocalHdTiles,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun NearbyPanel(
    state: MapUiState,
    viewModel: MapViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 6.dp,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${strings.nearbyTitlePrefix} · ${state.radarRadius.roundToInt()} m",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose) { Text(strings.collapse) }
            }
            if (state.nearbyPois.isEmpty()) {
                Text(
                    if (state.gameState?.x == null) {
                        strings.waitingForLinkPosition
                    } else {
                        strings.noTargetsInRange
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    state.nearbyPois.forEach { nearby ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectPoi(nearby.item.poi.id)
                                    onClose()
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        poiCategoryColor(nearby.item.poi.category),
                                        CircleShape,
                                    ),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    nearby.item.poi.displayName(language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${nearby.item.poi.category.label(language)} · ${formatDistance(nearby.distanceMeters)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatDistance(meters: Double): String = if (meters >= 1000.0) {
    String.format(Locale.US, "%.1f km", meters / 1000.0)
} else {
    "${meters.roundToInt()} m"
}

private val MapImageExtensions = listOf("webp", "png", "jpg", "jpeg")

private fun loadMapBackground(
    context: Context,
    layer: MapLayer,
    uriString: String?,
): ImageBitmap? = runCatching {
    if (!uriString.isNullOrBlank()) {
        decodeUri(context, Uri.parse(uriString))
    } else {
        findMapBackgroundFile(context, layer)?.let(::decodeFile)
    }
}.getOrNull()

private fun findMapBackgroundFile(context: Context, layer: MapLayer): File? {
    val directories = listOfNotNull(
        context.getExternalFilesDir("maps"),
        File(context.filesDir, "maps"),
    )
    for (directory in directories) {
        for (extension in MapImageExtensions) {
            val file = File(directory, "${layer.key}.$extension")
            if (file.isFile && file.length() > 0L) return file
        }
    }
    return null
}

private fun decodeUri(context: Context, uri: Uri): ImageBitmap? {
    val resolver = context.contentResolver
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight)
    }
    return resolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
    }
}

private fun decodeFile(file: File): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    FileInputStream(file).use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val options = BitmapFactory.Options().apply {
        inSampleSize = calculateSampleSize(bounds.outWidth, bounds.outHeight)
    }
    return FileInputStream(file).use { stream ->
        BitmapFactory.decodeStream(stream, null, options)?.asImageBitmap()
    }
}

private fun calculateSampleSize(width: Int, height: Int, maxDimension: Int = 4096): Int {
    var sample = 1
    var w = width
    var h = height
    while (maxOf(w, h) / 2 >= maxDimension) {
        w /= 2
        h /= 2
        sample *= 2
    }
    return sample
}

@Composable
private fun SelectedPoiCard(
    item: PoiWithProgress,
    link: GameState?,
    onClose: () -> Unit,
    onToggleCompleted: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 6.dp,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.poi.displayName(language),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = strings.close)
                }
            }
            Text(
                buildString {
                    append(item.poi.category.label(language))
                    append(" · ")
                    append(item.poi.layer.label(language))
                    item.poi.region?.let { region ->
                        if (region.isNotBlank()) {
                            append(" · ")
                            append(localizeRegion(region, language))
                        }
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val distance = distanceText(item, link)
            Text(
                "x=${formatCoord(item.poi.x)}  z=${formatCoord(item.poi.z)}${distance?.let { "  ·  $it" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            item.poi.displayDescription(language)
                ?.takeIf { it.isNotBlank() && it != item.poi.name }
                ?.let { description ->
                    Text(
                        description.take(140),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            if (!item.note.isNullOrBlank()) {
                Text(
                    "${strings.notePrefix}${item.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onToggleCompleted) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Text(if (item.completed) strings.done else strings.markDone)
                }
                FilledTonalButton(onClick = onToggleFavorite) {
                    Icon(Icons.Default.Star, contentDescription = null)
                    Text(if (item.favorite) strings.favorited else strings.favorite)
                }
            }
        }
    }
}

private fun linkPositionText(
    link: GameState?,
    language: AppLanguage,
    strings: com.totkcompanion.ui.i18n.AppStrings,
): String? {
    if (link == null || link.x == null || link.z == null) return null
    val heading = link.heading ?: MapProjection.headingFromYaw(link.yaw)
    val headingText = heading?.let { String.format(Locale.US, "%.1f", it) } ?: "-"
    return "x=${formatCoord(link.x)}  y=${formatCoord(link.y)}  z=${formatCoord(link.z)}  " +
        "${strings.heading} ${headingText}° · ${link.layer.label(language)}"
}

private fun formatCoord(value: Double?): String =
    value?.let { String.format(Locale.US, "%.1f", it) } ?: "-"

private fun distanceText(item: PoiWithProgress, link: GameState?): String? {
    val x = link?.x ?: return null
    val z = link.z ?: return null
    val meters = MapProjection.distanceMeters(x, z, item.poi.x, item.poi.z)
    return if (meters >= 1_000.0) {
        String.format(Locale.US, "%.1f km", meters / 1_000.0)
    } else {
        "${meters.roundToInt()} m"
    }
}
