package net.trilleo.skyblock

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ServerClockTest {
    @BeforeEach
    fun forget() = ServerClock.reset()

    private fun run(ticks: Int, pings: Int): Int {
        val from = ServerClock.now
        repeat(ticks) {
            repeat(pings) { ServerClock.onPing() }
            ServerClock.tick()
        }
        return ServerClock.now - from
    }

    @Test
    fun `counts the client's own ticks on a server that sends no pings`() {
        assertEquals(200, run(200, pings = 0))
        assertFalse(ServerClock.synced)
    }

    @Test
    fun `stands still with a server that stands still, and catches up with it`() {
        run(40, pings = 1)
        assertTrue(ServerClock.synced)
        assertEquals(0, run(40, pings = 0))
        assertEquals(40, run(1, pings = 40))
        assertTrue(ServerClock.synced)
        assertEquals(20, run(20, pings = 1))
    }

    @Test
    fun `falls back when the pings stop for good`() {
        run(40, pings = 1)
        run(120, pings = 0)
        assertFalse(ServerClock.synced)
        assertEquals(20, run(20, pings = 0))
    }

    @Test
    fun `does not take a flood of pings for a clock`() {
        run(200, pings = 5)
        assertFalse(ServerClock.synced)
    }
}
