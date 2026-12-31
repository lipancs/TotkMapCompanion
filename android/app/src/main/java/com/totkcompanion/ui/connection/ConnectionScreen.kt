package com.totkcompanion.ui.connection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.totkcompanion.domain.AppLanguage
import com.totkcompanion.domain.ConnectionState
import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.ServerInfo
import com.totkcompanion.ui.i18n.LocalAppLanguage
import com.totkcompanion.ui.i18n.appStrings
import com.totkcompanion.ui.i18n.localizeMessage
import com.totkcompanion.ui.theme.TotkGold
import java.util.Locale

@Composable
fun ConnectionScreen(viewModel: ConnectionViewModel) {
    val host by viewModel.host.collectAsStateWithLifecycle()
    val port by viewModel.port.collectAsStateWithLifecycle()
    val autoReconnect by viewModel.autoReconnect.collectAsStateWithLifecycle()
    val inputError by viewModel.inputError.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val lastError by viewModel.lastError.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val serverInfo by viewModel.serverInfo.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val language = LocalAppLanguage.current
    val strings = appStrings(language)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(strings.connectionTitle, style = MaterialTheme.typography.titleLarge)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                strings.languageLabel,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
            )
            FilterChip(
                selected = appLanguage == AppLanguage.ZH,
                onClick = { viewModel.setAppLanguage(AppLanguage.ZH) },
                label = { Text(AppLanguage.ZH.label) },
            )
            FilterChip(
                selected = appLanguage == AppLanguage.EN,
                onClick = { viewModel.setAppLanguage(AppLanguage.EN) },
                label = { Text(AppLanguage.EN.label) },
            )
        }

        ElevatedCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = viewModel::onHostChange,
                    label = { Text(strings.hostLabel) },
                    placeholder = { Text(strings.hostPlaceholder) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = port,
                    onValueChange = viewModel::onPortChange,
                    label = { Text(strings.portLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.autoReconnect)
                        Text(
                            strings.autoReconnectHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoReconnect,
                        onCheckedChange = viewModel::onAutoReconnectChange,
                    )
                }
                if (inputError != null) {
                    Text(
                        localizeMessage(inputError, language).orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = viewModel::connect,
                        enabled = connectionState != ConnectionState.CONNECTING,
                    ) {
                        Text(
                            if (connectionState == ConnectionState.DISCONNECTED) {
                                strings.connect
                            } else {
                                strings.reconnect
                            },
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::disconnect,
                        enabled = connectionState != ConnectionState.DISCONNECTED,
                    ) {
                        Text(strings.disconnect)
                    }
                }
            }
        }

        StatusCard(connectionState, lastError)
        PositionCard(gameState)
        ServerInfoCard(serverInfo)

        Text(
            strings.connectionFooter,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusCard(state: ConnectionState, lastError: String?) {
    val language = LocalAppLanguage.current
    val color = when (state) {
        ConnectionState.CONNECTED -> Color(0xFF4CAF50)
        ConnectionState.CONNECTING, ConnectionState.RECONNECTING -> TotkGold
        ConnectionState.ERROR, ConnectionState.GAME_UNAVAILABLE -> MaterialTheme.colorScheme.error
        ConnectionState.DISCONNECTED -> MaterialTheme.colorScheme.outline
    }
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                Text(
                    state.label(language),
                    modifier = Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (!lastError.isNullOrBlank()) {
                Text(
                    localizeMessage(lastError, language).orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun PositionCard(gameState: GameState?) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(strings.linkPositionTitle, style = MaterialTheme.typography.titleMedium)
            if (gameState == null) {
                Text(
                    strings.noPositionData,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(
                    "x=${format(gameState.x)}  y=${format(gameState.y)}  z=${format(gameState.z)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                val heading = gameState.heading ?: gameState.yaw?.let { 180.0 - it }
                Text(
                    "${strings.heading} ${heading?.let { String.format(Locale.US, "%.1f", it) } ?: "-"}° · ${strings.layer} ${gameState.layer.label(language)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ServerInfoCard(serverInfo: ServerInfo?) {
    val language = LocalAppLanguage.current
    val strings = appStrings(language)
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(strings.recompStatusTitle, style = MaterialTheme.typography.titleMedium)
            if (serverInfo == null) {
                Text(
                    strings.noServerInfo,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(
                    "${strings.gameLabel} ${serverInfo.gameVersion ?: "-"} · ${strings.recompLabel} ${serverInfo.recompVersion ?: "-"}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "${strings.frameLabel} ${serverInfo.frame ?: "-"} · FPS ${serverInfo.fps?.let { String.format(Locale.US, "%.1f", it) } ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${strings.uptimeLabel} ${formatDuration(serverInfo.uptimeSeconds)} · ${strings.gameTimeLabel} ${formatDuration(serverInfo.worldSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "in_world=${serverInfo.inWorld?.let { if (it) "true" else "false" } ?: "-"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun format(value: Double?): String = value?.let { String.format(Locale.US, "%.2f", it) } ?: "-"

private fun formatDuration(seconds: Double?): String {
    if (seconds == null) return "-"
    val total = seconds.toLong().coerceAtLeast(0)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val secs = total % 60
    return if (hours > 0) {
        String.format(Locale.US, "%dh %02dm %02ds", hours, minutes, secs)
    } else {
        String.format(Locale.US, "%02dm %02ds", minutes, secs)
    }
}
