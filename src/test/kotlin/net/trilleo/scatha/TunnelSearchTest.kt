package net.trilleo.scatha

import net.trilleo.scatha.ScathaClass.BLOCKED
import net.trilleo.scatha.ScathaClass.HARD_STONE
import net.trilleo.scatha.ScathaClass.LIQUID
import net.trilleo.scatha.ScathaClass.OPEN
import net.trilleo.scatha.ScathaClass.RUBY
import net.trilleo.scatha.ScathaClass.TOPAZ
import net.trilleo.worldcache.BlockGrid
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * A solid block of Hard Stone, x and z in -40..40, y in 0..20, with bedrock below y 1 — and whatever each test
 * digs or places into it.
 */
private class TestGrid : BlockGrid {
    private val edits = HashMap<Long, Int>()

    override fun classAt(x: Int, y: Int, z: Int): Int {
        if (x !in -40..40 || z !in -40..40 || y !in 0..20) return BlockGrid.UNKNOWN
        edits[TunnelSearch.pack(x, y, z)]?.let { return it }
        return if (y == 0) BLOCKED else HARD_STONE
    }

    fun set(x: Int, y: Int, z: Int, c: Int) {
        edits[TunnelSearch.pack(x, y, z)] = c
    }

    /** A 1×2 run of open space at feet height [y], from x1 to x2 along z. */
    fun digX(x1: Int, x2: Int, y: Int, z: Int) {
        for (x in minOf(x1, x2)..maxOf(x1, x2)) {
            set(x, y, z, OPEN)
            set(x, y + 1, z, OPEN)
        }
    }
}

class TunnelSearchTest {

    private fun params(
        headings: List<Heading> = TunnelAxis.X.headings,
        length: Int = 10,
        maxGems: Int = 0,
    ) = TunnelSearch.Params(headings = headings, length = length, maxGems = maxGems, minY = 1, maxY = 19, radius = 40)

    @Test
    fun `packing round-trips negative coordinates`() {
        val p = TunnelSearch.pack(-123, -5, 456)
        assertEquals(-123, TunnelSearch.unpackX(p))
        assertEquals(-5, TunnelSearch.unpackY(p))
        assertEquals(456, TunnelSearch.unpackZ(p))
    }

    @Test
    fun `continues straight on from the end of the tunnel the player stands in`() {
        val grid = TestGrid().apply { digX(0, 5, 1, 0) }
        val found = TunnelSearch(grid, params()).find(5, 1, 0)
        assertTrue(found.isNotEmpty())
        val best = found.first()
        assertEquals(Heading.EAST, best.heading)
        assertEquals(6, best.startX)
        assertEquals(0, best.gems.size)
        assertEquals(20, best.hardStone)
    }

    @Test
    fun `steers round gemstones in the straight-on tunnel`() {
        val grid = TestGrid().apply {
            digX(0, 5, 1, 0)
            set(9, 1, 0, TOPAZ)
            set(-5, 2, 0, RUBY)
        }
        val found = TunnelSearch(grid, params()).find(5, 1, 0)
        assertTrue(found.isNotEmpty())
        for (t in found) {
            assertEquals(0, t.gems.size)
            assertFalse(t.cuts(9, 1, 0), "cuts through the topaz")
            assertFalse(t.cuts(-5, 2, 0), "cuts through the ruby")
        }
    }

    @Test
    fun `allows a gemstone only when the setting does, and counts it`() {
        // Every way out has a gem in it, so only a one-gem allowance finds anything.
        val grid = TestGrid().apply {
            digX(0, 0, 1, 0)
            for (z in -40..40) {
                set(3, 1, z, TOPAZ)
                set(-3, 1, z, TOPAZ)
            }
        }
        assertTrue(TunnelSearch(grid, params()).find(0, 1, 0).isEmpty())
        val found = TunnelSearch(grid, params(maxGems = 1)).find(0, 1, 0)
        assertTrue(found.isNotEmpty())
        assertEquals(1, found.first().gems.size)
    }

    @Test
    fun `turns aside with a connector to run parallel, leaving a wall between`() {
        // The tunnel ends against bedrock, so straight on is impossible.
        val grid = TestGrid().apply {
            digX(0, 10, 1, 0)
            for (y in 1..3) for (z in -40..40) set(11, y, z, BLOCKED)
        }
        val found = TunnelSearch(grid, params()).find(10, 1, 0)
        assertTrue(found.isNotEmpty())
        val best = found.first()
        assertNotNull(best.connectorHeading)
        assertTrue(best.connector >= 2, "a connector of 1 would leave no wall between the tunnels")
        assertEquals(Heading.WEST, best.heading)
    }

    @Test
    fun `only runs along the allowed axis`() {
        val grid = TestGrid().apply { digX(0, 5, 1, 0) }
        TunnelSearch(grid, params(headings = TunnelAxis.Z.headings)).find(5, 1, 0).forEach {
            assertFalse(it.heading.isXAxis)
        }
    }

    @Test
    fun `never cuts next to lava or into open space`() {
        val grid = TestGrid().apply {
            digX(0, 5, 1, 0)
            for (x in -40..40) {
                set(x, 1, 1, LIQUID)
                set(x, 1, -1, LIQUID)
            }
        }
        // Lava runs along both sides of every X tunnel at this z, so straight on is out; whatever it finds is not
        // beside lava.
        TunnelSearch(grid, params()).find(5, 1, 0).forEach { t ->
            for (j in 1..t.length) {
                val x = t.originX + t.heading.dx * j
                val z = t.originZ + t.heading.dz * j
                assertTrue(grid.classAt(x, 1, z + 1) != LIQUID && grid.classAt(x, 1, z - 1) != LIQUID)
            }
        }
    }

    @Test
    fun `recheck drops a tunnel someone dug into`() {
        val grid = TestGrid().apply { digX(0, 5, 1, 0) }
        val search = TunnelSearch(grid, params())
        val t = search.find(5, 1, 0).first()
        assertNotNull(search.recheck(t))
        grid.set(t.startX + 3, 1, t.startZ, OPEN)
        assertNull(search.recheck(t))
    }

    @Test
    fun `nothing is found from a player not standing in open space`() {
        assertTrue(TunnelSearch(TestGrid(), params()).find(0, 5, 0).isEmpty())
    }

    @Test
    fun `heading from yaw`() {
        assertEquals(Heading.SOUTH, Heading.ofYaw(0f))
        assertEquals(Heading.WEST, Heading.ofYaw(90f))
        assertEquals(Heading.NORTH, Heading.ofYaw(180f))
        assertEquals(Heading.EAST, Heading.ofYaw(-90f))
        assertEquals(Heading.EAST, Heading.ofYaw(270f))
    }
}
