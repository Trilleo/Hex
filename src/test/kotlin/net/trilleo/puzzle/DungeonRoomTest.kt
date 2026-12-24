package net.trilleo.puzzle

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DungeonRoomTest {
    @Test
    fun `rooms start every 32 blocks from minus 200`() {
        assertEquals(-200, DungeonRoom.cornerOf(-200))
        assertEquals(-200, DungeonRoom.cornerOf(-170))
        assertEquals(-168, DungeonRoom.cornerOf(-168))
        assertEquals(-8, DungeonRoom.cornerOf(0))
        assertEquals(24, DungeonRoom.cornerOf(24))
    }

    @Test
    fun `each quarter turn moves a corner to the next corner`() {
        val corners = (0..3).map { DungeonRoom(-200, -200, it) }.map { it.worldX(0, 0) to it.worldZ(0, 0) }
        assertEquals(listOf(-200 to -200, -170 to -200, -170 to -170, -200 to -170), corners)
    }

    @Test
    fun `a turned room keeps its size and its middle`() {
        for (turn in 0..3) {
            val room = DungeonRoom(-168, 24, turn)
            assertEquals(-153 to 39, room.worldX(15, 15) to room.worldZ(15, 15))
            val cells = (0..30).flatMap { x -> (0..30).map { z -> room.worldX(x, z) to room.worldZ(x, z) } }.toSet()
            assertEquals(31 * 31, cells.size)
            assertTrue(cells.all { (x, z) -> room.contains(x, z) })
        }
        assertFalse(DungeonRoom(-168, 24, 0).contains(-137, 30))
        assertTrue(DungeonRoom(-168, 24, 0).contains(-137, 30, margin = 1))
    }
}
