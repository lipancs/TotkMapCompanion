package com.totkcompanion.data.protocol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.EOFException
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Control Socket is request/response, not push: the client sends one command per line and reads one
 * JSON reply line in order. Only `pos` and `state` are used; both are read-only.
 */
class TcpRecompClient(
    private val connectTimeoutMs: Int = 4_000,
    private val readTimeoutMs: Int = 15_000,
    private val json: Json = RecompJson.json,
) : RecompProtocol {

    private val mutex = Mutex()

    @Volatile
    private var socket: Socket? = null

    @Volatile
    private var reader: BufferedReader? = null

    @Volatile
    private var writer: BufferedWriter? = null

    override suspend fun connect(host: String, port: Int) {
        withContext(Dispatchers.IO) {
            closeInternal()
            val newSocket = Socket()
            try {
                newSocket.connect(InetSocketAddress(host, port), connectTimeoutMs)
                newSocket.soTimeout = readTimeoutMs
                newSocket.tcpNoDelay = true
                newSocket.keepAlive = true
                socket = newSocket
                reader = BufferedReader(InputStreamReader(newSocket.getInputStream(), Charsets.UTF_8))
                writer = BufferedWriter(OutputStreamWriter(newSocket.getOutputStream(), Charsets.UTF_8))
            } catch (e: Exception) {
                runCatching { newSocket.close() }
                socket = null
                reader = null
                writer = null
                throw e
            }
        }
    }

    override suspend fun pos(): PosReply = request("pos") { envelope, raw ->
        if (!envelope.ok) {
            val message = envelope.error ?: "协议错误"
            if (message.contains("No save loaded")) {
                PosReply.NoSaveLoaded(raw)
            } else {
                PosReply.Failure(message, raw)
            }
        } else {
            val data = envelope.data
            if (data == null) {
                PosReply.Failure("响应缺少 data 字段", raw)
            } else {
                val position = json.decodeFromJsonElement<PosData>(data)
                PosReply.Success(position, raw)
            }
        }
    }

    override suspend fun state(): StateReply = request("state") { envelope, raw ->
        if (!envelope.ok) {
            StateReply.Failure(envelope.error ?: "协议错误", raw)
        } else {
            val data = envelope.data
            if (data == null) {
                StateReply.Failure("响应缺少 data 字段", raw)
            } else {
                StateReply.Success(json.decodeFromJsonElement<StateData>(data), raw)
            }
        }
    }

    override suspend fun close() {
        withContext(Dispatchers.IO) {
            closeInternal()
        }
    }

    private suspend fun <T> request(
        command: String,
        parse: (ProtocolEnvelope, String) -> T,
    ): T = withContext(Dispatchers.IO) {
        mutex.withLock {
            val output = writer ?: throw IOException("尚未连接")
            val input = reader ?: throw IOException("尚未连接")
            output.write(command)
            output.newLine()
            output.flush()
            val line = input.readLine() ?: throw EOFException("连接已被服务端关闭")
            val envelope = try {
                json.decodeFromString<ProtocolEnvelope>(line)
            } catch (e: Exception) {
                throw IOException("无法解析服务端响应：${line.take(120)}", e)
            }
            parse(envelope, line)
        }
    }

    private fun closeInternal() {
        runCatching { reader?.close() }
        runCatching { writer?.close() }
        runCatching { socket?.close() }
        reader = null
        writer = null
        socket = null
    }
}
