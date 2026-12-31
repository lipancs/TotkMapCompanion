package com.totkcompanion.data.protocol

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.BufferedWriter
import java.net.ServerSocket

class TcpRecompClientTest {
    private val posLine =
        """{"ok":true,"data":{"x":843.40,"y":119.10,"z":849.60,"yaw":-136.3,"heading":316.3,"place":"totk:1 x=843.40 y=119.10 z=849.60 yaw=-136.3"}}"""
    private val stateLine =
        """{"ok":true,"data":{"game":"1.4.3","recomp":"0.6.0-rc4","frame":12345,"fps":59.9,"uptime_s":42.5,"world_s":7.2,"in_world":true}}"""

    @Test
    fun sendsLineCommandsAndParsesReplies() = runBlocking {
        val server = ServerSocket(0)
        val serverJob = launch(Dispatchers.IO) {
            server.accept().use { socket ->
                val reader = socket.getInputStream().bufferedReader()
                val writer = socket.getOutputStream().bufferedWriter()
                serveCommands(reader, writer, mapOf("pos" to posLine, "state" to stateLine))
            }
        }

        val client = TcpRecompClient(connectTimeoutMs = 2_000, readTimeoutMs = 3_000)
        try {
            client.connect("127.0.0.1", server.localPort)
            val pos = client.pos()
            assertTrue(pos is PosReply.Success)
            val position = (pos as PosReply.Success).position
            assertEquals(843.4, position.x ?: 0.0, 0.001)
            assertEquals(119.1, position.y ?: 0.0, 0.001)
            assertEquals(849.6, position.z ?: 0.0, 0.001)
            assertEquals(316.3, position.heading ?: 0.0, 0.001)
            assertEquals("totk:1 x=843.40 y=119.10 z=849.60 yaw=-136.3", position.place)

            val state = client.state()
            assertTrue(state is StateReply.Success)
            val info = (state as StateReply.Success).state
            assertEquals("1.4.3", info.game)
            assertEquals("0.6.0-rc4", info.recomp)
            assertEquals(12345L, info.frame)
            assertEquals(59.9, info.fps ?: 0.0, 0.001)
            assertEquals(true, info.inWorld)
        } finally {
            client.close()
            server.close()
            serverJob.cancelAndJoin()
        }
    }

    @Test
    fun noSaveLoadedIsDistinctFromFailure() = runBlocking {
        val server = ServerSocket(0)
        val serverJob = launch(Dispatchers.IO) {
            server.accept().use { socket ->
                val reader = socket.getInputStream().bufferedReader()
                val writer = socket.getOutputStream().bufferedWriter()
                serveCommands(
                    reader,
                    writer,
                    mapOf("pos" to """{"ok":false,"error":"No save loaded"}"""),
                )
            }
        }

        val client = TcpRecompClient(connectTimeoutMs = 2_000, readTimeoutMs = 3_000)
        try {
            client.connect("127.0.0.1", server.localPort)
            val reply = client.pos()
            assertTrue(reply is PosReply.NoSaveLoaded)
            assertNotNull((reply as PosReply.NoSaveLoaded).raw)
        } finally {
            client.close()
            server.close()
            serverJob.cancelAndJoin()
        }
    }

    private fun serveCommands(
        reader: BufferedReader,
        writer: BufferedWriter,
        replies: Map<String, String>,
    ) {
        while (true) {
            val command = reader.readLine() ?: return
            val reply = replies[command] ?: """{"ok":false,"error":"Unknown command"}"""
            writer.write(reply)
            writer.newLine()
            writer.flush()
        }
    }
}
