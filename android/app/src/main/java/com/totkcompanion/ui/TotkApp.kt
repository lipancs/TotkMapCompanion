package com.totkcompanion.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.totkcompanion.AppContainer
import com.totkcompanion.data.settings.ConnectionSettings
import com.totkcompanion.domain.AppLanguage
import com.totkcompanion.ui.connection.ConnectionScreen
import com.totkcompanion.ui.connection.ConnectionViewModel
import com.totkcompanion.ui.map.MapScreen
import com.totkcompanion.ui.map.MapViewModel
import com.totkcompanion.ui.poi.PoiScreen
import com.totkcompanion.ui.poi.PoiViewModel
import com.totkcompanion.ui.theme.TotkCompanionTheme
import com.totkcompanion.ui.i18n.LocalAppLanguage
import com.totkcompanion.ui.i18n.appStrings

private enum class AppDestination(val icon: ImageVector) {
    MAP(Icons.Default.Place),
    CONNECTION(Icons.Default.Settings),
    POI(Icons.AutoMirrored.Filled.List),
}

@Composable
fun TotkApp(
    container: AppContainer,
    initialScreen: String? = null,
    initialMenuOpen: Boolean = false,
    initialNearbyOpen: Boolean = false,
    initialLanguage: String? = null,
) {
    val factory = remember(container) { TotkViewModelFactory(container) }
    val mapViewModel: MapViewModel = viewModel(factory = factory)
    val connectionViewModel: ConnectionViewModel = viewModel(factory = factory)
    val poiViewModel: PoiViewModel = viewModel(factory = factory)
    val settings by container.settingsStore.settings.collectAsStateWithLifecycle(
        initialValue = ConnectionSettings(),
    )
    val language = settings.appLanguage
    val strings = appStrings(language)
    LaunchedEffect(initialLanguage) {
        if (!initialLanguage.isNullOrBlank()) {
            container.settingsStore.setAppLanguage(AppLanguage.fromKey(initialLanguage))
        }
    }

    val initialDestination = when (initialScreen) {
        "connection" -> AppDestination.CONNECTION
        "poi" -> AppDestination.POI
        "map" -> AppDestination.MAP
        else -> AppDestination.MAP
    }
    var destination by rememberSaveable { mutableStateOf(initialDestination) }

    CompositionLocalProvider(LocalAppLanguage provides language) {
        TotkCompanionTheme {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar {
                        AppDestination.entries.forEach { item ->
                            val label = when (item) {
                                AppDestination.MAP -> strings.navMap
                                AppDestination.CONNECTION -> strings.navConnection
                                AppDestination.POI -> strings.navPoi
                            }
                            NavigationBarItem(
                                selected = destination == item,
                                onClick = { destination = item },
                                icon = { Icon(item.icon, contentDescription = label) },
                                label = { Text(label) },
                            )
                        }
                    }
                },
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    when (destination) {
                        AppDestination.MAP -> MapScreen(
                            viewModel = mapViewModel,
                            initialMenuOpen = initialMenuOpen,
                            initialNearbyOpen = initialNearbyOpen,
                        )
                        AppDestination.CONNECTION -> ConnectionScreen(connectionViewModel)
                        AppDestination.POI -> PoiScreen(poiViewModel)
                    }
                }
            }
        }
    }
}
