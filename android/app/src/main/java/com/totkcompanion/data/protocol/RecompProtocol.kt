package com.totkcompanion.data.protocol

interface RecompProtocol {
    suspend fun connect(host: String, port: Int)
    suspend fun pos(): PosReply
    suspend fun state(): StateReply
    suspend fun close()
}

sealed interface PosReply {
    data class Success(val position: PosData, val raw: String) : PosReply
    data class NoSaveLoaded(val raw: String) : PosReply
    data class Failure(val message: String, val raw: String? = null) : PosReply
}

sealed interface StateReply {
    data class Success(val state: StateData, val raw: String) : StateReply
    data class Failure(val message: String, val raw: String? = null) : StateReply
}
