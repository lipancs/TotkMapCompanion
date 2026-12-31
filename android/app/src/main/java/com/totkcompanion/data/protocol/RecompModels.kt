package com.totkcompanion.data.protocol

import com.totkcompanion.domain.GameState
import com.totkcompanion.domain.LayerDetector
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
internal data class ProtocolEnvelope(
    val ok: Boolean,
    val data: JsonObject? = null,
    val error: String? = null,
)

@Serializable
data class PosData(
    val x: Double? = null,
    val y: Double? = null,
    val z: Double? = null,
    val yaw: Double? = null,
    val heading: Double? = null,
    val place: String? = null,
)

@Serializable
data class StateData(
    val game: String? = null,
    val recomp: String? = null,
    val frame: Long? = null,
    val fps: Double? = null,
    @SerialName("uptime_s") val uptimeSeconds: Double? = null,
    @SerialName("world_s") val worldSeconds: Double? = null,
    @SerialName("in_world") val inWorld: Boolean? = null,
)

fun PosData.toGameState(raw: String, receivedAtMillis: Long): GameState = GameState(
    x = x,
    y = y,
    z = z,
    yaw = yaw,
    heading = heading,
    layer = LayerDetector.detect(y),
    place = place,
    raw = raw,
    receivedAtMillis = receivedAtMillis,
)
