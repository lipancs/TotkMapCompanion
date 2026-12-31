package com.totkcompanion.ui.connection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.totkcompanion.data.connection.ConnectionManager
import com.totkcompanion.data.settings.SettingsStore
import com.totkcompanion.domain.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ConnectionViewModel(
    private val settingsStore: SettingsStore,
    private val connectionManager: ConnectionManager,
) : ViewModel() {
    private val _host = MutableStateFlow("")
    val host: StateFlow<String> = _host.asStateFlow()

    private val _port = MutableStateFlow("7777")
    val port: StateFlow<String> = _port.asStateFlow()

    private val _autoReconnect = MutableStateFlow(true)
    val autoReconnect: StateFlow<Boolean> = _autoReconnect.asStateFlow()

    private val _inputError = MutableStateFlow<String?>(null)
    val inputError: StateFlow<String?> = _inputError.asStateFlow()

    private val _appLanguage = MutableStateFlow(AppLanguage.ZH)
    val appLanguage: StateFlow<AppLanguage> = _appLanguage.asStateFlow()

    val connectionState = connectionManager.connectionState
    val lastError = connectionManager.lastError
    val gameState = connectionManager.gameState
    val serverInfo = connectionManager.serverInfo

    private var loaded = false

    init {
        viewModelScope.launch {
            val settings = settingsStore.settings.first()
            if (!loaded) {
                loaded = true
                _host.value = settings.host
                _port.value = settings.port.toString()
                _autoReconnect.value = settings.autoReconnect
                _appLanguage.value = settings.appLanguage
            }
        }
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                _autoReconnect.value = settings.autoReconnect
                _appLanguage.value = settings.appLanguage
            }
        }
    }

    fun onHostChange(value: String) {
        _host.value = value
        _inputError.value = null
    }

    fun onPortChange(value: String) {
        _port.value = value.filter { it.isDigit() }.take(5)
        _inputError.value = null
    }

    fun onAutoReconnectChange(enabled: Boolean) {
        _autoReconnect.value = enabled
        connectionManager.setAutoReconnect(enabled)
        viewModelScope.launch {
            settingsStore.setAutoReconnect(enabled)
        }
    }

    fun connect() {
        val host = _host.value.trim()
        val port = _port.value.toIntOrNull()
        if (host.isEmpty() || port == null || port !in 1..65535) {
            _inputError.value = "请输入有效的 PC 地址和端口（1-65535）"
            return
        }
        _inputError.value = null
        viewModelScope.launch {
            settingsStore.setHostPort(host, port)
            connectionManager.setAutoReconnect(_autoReconnect.value)
            connectionManager.connect(host, port)
        }
    }

    fun disconnect() {
        connectionManager.disconnect()
    }

    fun setAppLanguage(language: AppLanguage) {
        _appLanguage.value = language
        viewModelScope.launch {
            settingsStore.setAppLanguage(language)
        }
    }
}
