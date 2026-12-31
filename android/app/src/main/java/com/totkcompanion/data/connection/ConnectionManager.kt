package com.totkcompanion.data.connection

import com.totkcompanion.data.protocol.PosReply
import com.totkcompanion.data.protocol.RecompProtocol
import com.totkcompanion.data.protocol.StateReply
import com.totkcompanion.data.protocol.toGameState
import com.totkcompanion.domain.ConnectionState
import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.ServerInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.EOFException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ConnectionManager(
    private val clientFactory: () -> RecompProtocol,
    private val scope: CoroutineScope,
    private val pollIntervalMs: Long = 500L,
    private val stateIntervalMs: Long = 5_000L,
    private val backoffMs: List<Long> = listOf(1_000L, 2_000L, 4_000L, 8_000L, 16_000L, 30_000L),
) {
    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _gameState = MutableStateFlow<GameState?>(null)
    val gameState: StateFlow<GameState?> = _gameState.asStateFlow()

    private val _serverInfo = MutableStateFlow<ServerInfo?>(null)
    val serverInfo: StateFlow<ServerInfo?> = _serverInfo.asStateFlow()

    private val lock = Any()

    @Volatile
    private var autoReconnect = true

    @Volatile
    private var userDisconnected = true

    @Volatile
    private var connectionId = 0

    @Volatile
    private var activeClient: RecompProtocol? = null

    private var runJob: kotlinx.coroutines.Job? = null

    fun setAutoReconnect(enabled: Boolean) {
        autoReconnect = enabled
        if (!enabled && _connectionState.value == ConnectionState.RECONNECTING) {
            synchronized(lock) {
                userDisconnected = true
                connectionId++
                runJob?.cancel()
                runJob = null
                val client = activeClient
                activeClient = null
                if (client != null) {
                    scope.launch { runCatching { client.close() } }
                }
            }
            _connectionState.value = ConnectionState.DISCONNECTED
            _gameState.value = null
        }
    }

    fun connect(host: String, port: Int) {
        val trimmedHost = host.trim()
        if (trimmedHost.isEmpty() || port !in 1..65535) {
            _lastError.value = "请填写有效的 PC IP 地址和端口"
            _connectionState.value = ConnectionState.ERROR
            return
        }
        synchronized(lock) {
            val previousClient = activeClient
            activeClient = null
            userDisconnected = false
            runJob?.cancel()
            connectionId++
            val id = connectionId
            _lastError.value = null
            _gameState.value = null
            _serverInfo.value = null
            _connectionState.value = ConnectionState.CONNECTING
            runJob = scope.launch { runConnection(trimmedHost, port, id) }
            if (previousClient != null) {
                scope.launch { runCatching { previousClient.close() } }
            }
        }
    }

    fun disconnect() {
        synchronized(lock) {
            userDisconnected = true
            connectionId++
            runJob?.cancel()
            runJob = null
            val client = activeClient
            activeClient = null
            if (client != null) {
                scope.launch { runCatching { client.close() } }
            }
        }
        _connectionState.value = ConnectionState.DISCONNECTED
        _gameState.value = null
    }

    private suspend fun runConnection(host: String, port: Int, id: Int) {
        var attempt = 0
        while (currentCoroutineContext().isActive) {
            if (id != connectionId) return
            val client = clientFactory()
            if (id != connectionId) {
                withContext(NonCancellable) { runCatching { client.close() } }
                return
            }
            activeClient = client
            try {
                client.connect(host, port)
                if (id != connectionId) return
                _connectionState.value = ConnectionState.CONNECTED
                _lastError.value = null
                attempt = 0
                poll(client, id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (id != connectionId) return
                _gameState.value = null
                _serverInfo.value = null
                _lastError.value = friendlyError(error)
                if (userDisconnected || !autoReconnect) {
                    _connectionState.value =
                        if (userDisconnected) ConnectionState.DISCONNECTED
                        else ConnectionState.ERROR
                    return
                }
                _connectionState.value = ConnectionState.RECONNECTING
                delay(backoffMs[attempt.coerceAtMost(backoffMs.lastIndex)])
                attempt++
            } finally {
                if (activeClient === client) {
                    activeClient = null
                }
                withContext(NonCancellable) {
                    runCatching { client.close() }
                }
            }
        }
    }

    private suspend fun poll(client: RecompProtocol, id: Int) {
        var lastStateAt = Long.MIN_VALUE
        while (currentCoroutineContext().isActive && id == connectionId) {
            val now = System.currentTimeMillis()
            if (lastStateAt == Long.MIN_VALUE || now - lastStateAt >= stateIntervalMs) {
                when (val reply = client.state()) {
                    is StateReply.Success -> {
                        if (id != connectionId) return
                        _serverInfo.value = ServerInfo(
                            gameVersion = reply.state.game,
                            recompVersion = reply.state.recomp,
                            frame = reply.state.frame,
                            fps = reply.state.fps,
                            uptimeSeconds = reply.state.uptimeSeconds,
                            worldSeconds = reply.state.worldSeconds,
                            inWorld = reply.state.inWorld,
                            raw = reply.raw,
                        )
                    }
                    is StateReply.Failure -> {
                        if (id != connectionId) return
                        _lastError.value = "state 查询失败：${reply.message}"
                    }
                }
                lastStateAt = now
            }

            when (val reply = client.pos()) {
                is PosReply.Success -> {
                    if (id != connectionId) return
                    val position = reply.position
                    if (position.x == null || position.y == null || position.z == null) {
                        _gameState.value = null
                        _lastError.value = "pos 响应缺少坐标"
                    } else {
                        _gameState.value = position.toGameState(
                            raw = reply.raw,
                            receivedAtMillis = System.currentTimeMillis(),
                        )
                        if (_lastError.value?.startsWith("pos ") == true ||
                            _lastError.value == "游戏尚未加载存档"
                        ) {
                            _lastError.value = null
                        }
                    }
                }
                is PosReply.NoSaveLoaded -> {
                    if (id != connectionId) return
                    _gameState.value = null
                    _lastError.value = "游戏尚未加载存档"
                }
                is PosReply.Failure -> {
                    if (id != connectionId) return
                    throw IOException("协议错误：${reply.message}")
                }
            }
            delay(pollIntervalMs)
        }
    }

    private fun friendlyError(error: Throwable): String = when (error) {
        is SocketTimeoutException -> "连接或读取超时"
        is ConnectException -> "无法连接：请确认 PC 上的 Recomp 接口已启动且地址可达"
        is UnknownHostException -> "无法解析主机地址"
        is EOFException -> "连接被服务端关闭"
        is SocketException -> "网络连接中断"
        is IOException -> error.message ?: "网络错误"
        else -> error.message ?: error.javaClass.simpleName
    }
}
