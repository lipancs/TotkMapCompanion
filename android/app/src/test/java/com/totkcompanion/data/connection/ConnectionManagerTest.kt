package com.totkcompanion.data.connection

import com.totkcompanion.data.protocol.PosData
import com.totkcompanion.data.protocol.PosReply
import com.totkcompanion.data.protocol.RecompProtocol
import com.totkcompanion.data.protocol.StateData
import com.totkcompanion.data.protocol.StateReply
import com.totkcompanion.domain.ConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ConnectionManagerTest {
    private class FakeControl {
        var failConnectTimes = 0
        var posReply: PosReply = PosReply.Success(
            PosData(x = 843.4, y = 119.1, z = 849.6, yaw = -136.3, heading = 316.3, place = "sample"),
            raw = "{}",
        )
    }

    private class FakeProtocol(private val control: FakeControl) : RecompProtocol {
        override suspend fun connect(host: String, port: Int) {
            if (control.failConnectTimes > 0) {
                control.failConnectTimes--
                throw ConnectException("refused")
            }
        }

        override suspend fun pos(): PosReply = control.posReply

        override suspend fun state(): StateReply = StateReply.Success(
            StateData(
                game = "1.4.3",
                recomp = "0.6.0-rc4",
                frame = 1,
                fps = 60.0,
                uptimeSeconds = 1.0,
                worldSeconds = 2.0,
                inWorld = true,
            ),
            raw = "{}",
        )

        override suspend fun close() = Unit
    }

    @Test
    fun connectsAndPublishesPosition() = runTest {
        val control = FakeControl()
        val manager = manager(control)
        manager.connect("127.0.0.1", 7777)
        runCurrent()

        assertEquals(ConnectionState.CONNECTED, manager.connectionState.value)
        val game = manager.gameState.value
        assertNotNull(game)
        assertEquals(843.4, game!!.x ?: 0.0, 0.001)
        assertEquals(316.3, game.heading ?: 0.0, 0.001)
        assertEquals(com.totkcompanion.domain.MapLayer.SURFACE, game.layer)
        assertNotNull(manager.serverInfo.value)

        manager.disconnect()
        runCurrent()
        assertEquals(ConnectionState.DISCONNECTED, manager.connectionState.value)
    }

    @Test
    fun noSaveLoadedKeepsConnectionAlive() = runTest {
        val control = FakeControl()
        control.posReply = PosReply.NoSaveLoaded("""{"ok":false,"error":"No save loaded"}""")
        val manager = manager(control)
        manager.connect("127.0.0.1", 7777)
        runCurrent()

        assertEquals(ConnectionState.CONNECTED, manager.connectionState.value)
        assertNull(manager.gameState.value)
        assertTrue(manager.lastError.value?.contains("尚未加载存档") == true)

        manager.disconnect()
        runCurrent()
    }

    @Test
    fun reconnectsAfterFailureWhenEnabled() = runTest {
        val control = FakeControl()
        control.failConnectTimes = 1
        val manager = manager(control)
        manager.setAutoReconnect(true)
        manager.connect("127.0.0.1", 7777)
        runCurrent()

        assertEquals(ConnectionState.RECONNECTING, manager.connectionState.value)
        advanceTimeBy(10)
        runCurrent()
        assertEquals(ConnectionState.CONNECTED, manager.connectionState.value)
        assertNotNull(manager.gameState.value)

        manager.disconnect()
        runCurrent()
    }

    @Test
    fun staysInErrorWhenAutoReconnectIsOff() = runTest {
        val control = FakeControl()
        control.failConnectTimes = 1
        val manager = manager(control)
        manager.setAutoReconnect(false)
        manager.connect("127.0.0.1", 7777)
        runCurrent()

        assertEquals(ConnectionState.ERROR, manager.connectionState.value)
        advanceTimeBy(100)
        runCurrent()
        assertEquals(ConnectionState.ERROR, manager.connectionState.value)
    }

    private fun kotlinx.coroutines.test.TestScope.manager(control: FakeControl): ConnectionManager {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher(testScheduler))
        return ConnectionManager(
            clientFactory = { FakeProtocol(control) },
            scope = scope,
            pollIntervalMs = 10L,
            stateIntervalMs = 10_000L,
            backoffMs = listOf(10L),
        )
    }
}
