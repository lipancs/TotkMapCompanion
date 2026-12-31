package com.totkcompanion

import android.app.Application
import android.util.Log
import androidx.room.Room
import com.totkcompanion.data.connection.ConnectionManager
import com.totkcompanion.data.local.AppDatabase
import com.totkcompanion.data.protocol.TcpRecompClient
import com.totkcompanion.data.repository.PoiRepository
import com.totkcompanion.data.repository.TrailRepository
import com.totkcompanion.data.settings.SettingsStore
import com.totkcompanion.domain.MapLayer
import com.totkcompanion.domain.TrailPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

class AppContainer(private val application: Application) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settingsStore = SettingsStore(application)

    private val database = Room.databaseBuilder(
        application,
        AppDatabase::class.java,
        "totk_companion.db",
    )
        .addMigrations(AppDatabase.MIGRATION_1_2)
        .addMigrations(AppDatabase.MIGRATION_2_3)
        .addMigrations(AppDatabase.MIGRATION_3_4)
        .fallbackToDestructiveMigration()
        .build()

    val poiRepository = PoiRepository(database, application)
    val trailRepository = TrailRepository(database)

    val connectionManager = ConnectionManager(
        clientFactory = { TcpRecompClient() },
        scope = applicationScope,
    )

    private var started = false

    fun start() {
        if (started) return
        started = true

        applicationScope.launch {
            runCatching { poiRepository.ensureSeeded() }
                .onFailure { Log.e(TAG, "Failed to seed POI data", it) }
        }

        applicationScope.launch {
            val initial = settingsStore.settings.first()
            connectionManager.setAutoReconnect(initial.autoReconnect)
            if (initial.autoReconnect && initial.host.isNotBlank()) {
                connectionManager.connect(initial.host, initial.port)
            }
            settingsStore.settings.collect { settings ->
                connectionManager.setAutoReconnect(settings.autoReconnect)
            }
        }

        applicationScope.launch {
            var lastTimestamp = 0L
            var lastX = Double.NaN
            var lastZ = Double.NaN
            var lastLayer: MapLayer? = null
            connectionManager.gameState.filterNotNull().collect { state ->
                val x = state.x ?: return@collect
                val z = state.z ?: return@collect
                if (state.layer == MapLayer.UNKNOWN) return@collect
                val now = System.currentTimeMillis()
                val moved = lastLayer != state.layer ||
                    abs(x - lastX) > 5.0 ||
                    abs(z - lastZ) > 5.0
                if (moved && now - lastTimestamp >= 1_000L) {
                    trailRepository.add(
                        TrailPoint(
                            x = x,
                            z = z,
                            y = state.y,
                            layer = state.layer,
                            timestamp = now,
                        ),
                    )
                    lastTimestamp = now
                    lastX = x
                    lastZ = z
                    lastLayer = state.layer
                }
            }
        }
    }

    private companion object {
        const val TAG = "TotkCompanion"
    }
}
