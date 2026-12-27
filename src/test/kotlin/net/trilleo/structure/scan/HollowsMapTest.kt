package net.trilleo.structure.scan

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*

class HollowsMapTest {

    private val size = Hollows.CHUNKS

    private fun explored(seen: (column: Int, row: Int) -> Boolean) = BooleanArray(size * size) { seen(it % size, it / size) }

    /** Paints the areas back into a grid, failing where two of them overlap. */
    private fun paint(areas: List<HollowsMap.Area>): BooleanArray {
        val grid = BooleanArray(size * size)
        for (area in areas) for (row in area.top until area.bottom) for (column in area.left until area.right) {
            assertTrue(!grid[row * size + column], "painted twice at $column $row")
            grid[row * size + column] = true
            assertEquals(area.quarter, Hollows.quarterAt((column + Hollows.MIN_CHUNK) * 16 + 8, (row + Hollows.MIN_CHUNK) * 16 + 8))
        }
        return grid
    }

    @Test
    fun `the areas cover exactly what has been explored`() {
        val random = Random(1)
        for (share in listOf(0.0, 0.1, 0.5, 0.9, 1.0)) {
            val seen = BooleanArray(size * size) { random.nextDouble() < share }
            assertArrayEquals(seen, paint(HollowsMap.areas(seen)))
        }
    }

    @Test
    fun `a whole map is four areas`() {
        val areas = HollowsMap.areas(explored { _, _ -> true })
        assertEquals(4, areas.size)
        assertEquals(4, areas.map { it.quarter }.toSet().size)
    }

    @Test
    fun `shares are of the quarter asked for, or of everything`() {
        val west = explored { column, _ -> column < HollowsMap.MIDDLE }
        assertEquals(1.0, HollowsMap.share(west, Zone.JUNGLE))
        assertEquals(1.0, HollowsMap.share(west, Zone.GOBLIN_HOLDOUT))
        assertEquals(0.0, HollowsMap.share(west, Zone.MITHRIL_DEPOSITS))
        assertEquals(HollowsMap.MIDDLE.toDouble() / size, HollowsMap.share(west, null), 1e-9)
        assertEquals(HollowsMap.share(west, null), HollowsMap.share(west, Zone.MAGMA_FIELDS))
        assertEquals(0.0, HollowsMap.share(BooleanArray(0), null), "before anything has been seen")
        assertTrue(HollowsMap.areas(BooleanArray(0)).isEmpty())
    }

    @Test
    fun `the corners of the Hollows are the corners of the map`() {
        assertTrue(HollowsMap.fraction(Hollows.MIN.toDouble()) in 0.0..0.03)
        assertTrue(HollowsMap.fraction(Hollows.MAX.toDouble()) in 0.97..1.0)
    }
}
