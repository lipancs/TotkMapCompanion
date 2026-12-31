package com.totkcompanion.domain

data class GameState(
    val x: Double?,
    val y: Double?,
    val z: Double?,
    val yaw: Double?,
    val heading: Double?,
    val layer: MapLayer,
    val place: String?,
    val raw: String,
    val receivedAtMillis: Long,
) {
    fun hasPosition(): Boolean = x != null && z != null
}

data class ServerInfo(
    val gameVersion: String?,
    val recompVersion: String?,
    val frame: Long?,
    val fps: Double?,
    val uptimeSeconds: Double?,
    val worldSeconds: Double?,
    val inWorld: Boolean?,
    val raw: String,
)

enum class ConnectionState(val label: String, val labelEn: String) {
    DISCONNECTED("未连接", "Disconnected"),
    CONNECTING("正在连接", "Connecting"),
    CONNECTED("已连接", "Connected"),
    RECONNECTING("正在重连", "Reconnecting"),
    GAME_UNAVAILABLE("游戏接口不可用", "Game interface unavailable"),
    ERROR("连接或协议错误", "Connection or protocol error");

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.EN) labelEn else label
}
