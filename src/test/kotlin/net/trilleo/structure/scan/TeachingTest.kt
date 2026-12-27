package net.trilleo.structure.scan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TeachingTest {

    private val names = listOf("bookshelf", "oak_planks", "glowstone", "iron_bars", "birch_stairs")

    /** Something lopsided, so that it only fits one way round. [turn] quarter turns from how it is first built. */
    private fun build(world: TestWorld, x: Int, y: Int, z: Int, turn: Int = 0, leaveOut: Int = 0) {
        var placed = 0
        for (i in 0 until 40) {
            var dx = i % 7 - 1
            var dz = i / 7
            repeat(turn) { val old = dx; dx = -dz; dz = old }
            if (placed++ < leaveOut) continue
            world.put(x + dx, y + i % 3, z + dz, names[(i * i + i / 3) % names.size])
        }
    }

    private fun learn(ground: Set<Int> = emptySet()): List<Cell> {
        val world = TestWorld().ground(260, 260, 340, 340)
        build(world, 300, 100, 300)
        return (Teaching.sample(world, Spot(300, 101, 300), ground) as Teaching.Sample.Good).cells
    }

    private fun find(world: TestWorld, cells: List<Cell>): List<Sighting> =
        Scanner(world, Teaching.templates(Subject.Taught("a"), cells)).update(world.all, emptyList()).sightings
            .filter { it.subject == Subject.Taught("a") }

    @Test
    fun `what was taught is found again elsewhere, whichever way round it stands`() {
        val cells = learn()
        for (turn in 0..3) {
            val world = TestWorld().ground(660, 660, 740, 740)
            build(world, 700, 80, 700, turn)
            val found = find(world, cells).single()
            assertEquals(Spot(700, 81, 700), found.spot, "turned $turn times")
        }
    }

    @Test
    fun `a few missing blocks do not matter, many do`() {
        val cells = learn()
        val few = TestWorld().ground(660, 660, 740, 740).also { build(it, 700, 80, 700, leaveOut = 3) }
        assertEquals(1, find(few, cells).size)
        val many = TestWorld().ground(660, 660, 740, 740).also { build(it, 700, 80, 700, leaveOut = 15) }
        assertEquals(0, find(many, cells).size)
    }

    @Test
    fun `bare ground cannot be taught`() {
        val world = TestWorld().ground(260, 260, 340, 340)
        val nothing = Teaching.sample(world, Spot(300, 101, 300), emptySet()) as Teaching.Sample.TooPlain
        assertEquals(0, nothing.blocks)

        // Forty blocks, but of two sorts: that could be anywhere.
        for (i in 0 until 40) world.put(300 + i % 8, 100, 300 + i / 8, if (i % 2 == 0) "oak_planks" else "bookshelf")
        assertEquals(2, (Teaching.sample(world, Spot(300, 101, 300), emptySet()) as Teaching.Sample.TooPlain).types)
    }

    @Test
    fun `blocks of the ground are not part of a sample`() {
        val planks = Palette.named("oak_planks")!!
        assertTrue(learn().any { it.type == planks })
        assertTrue(learn(ground = setOf(planks)).none { it.type == planks })
    }

    @Test
    fun `a sample survives being saved, and nonsense in the file is skipped`() {
        val cells = learn()
        assertEquals(cells, Teaching.decode(Teaching.encode(cells)))
        assertEquals(emptyList<Cell>(), Teaching.decode(listOf("", "1 2 3", "a 0 0 bookshelf", "0 0 0 unobtainium", "0 0 0 plain", "99 0 0 bookshelf")))
        assertEquals(emptyList<Template>(), Teaching.templates(Subject.Taught("a"), emptyList()))
    }
}
