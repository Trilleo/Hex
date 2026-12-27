package net.trilleo.structure.scan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ScannerTest {

    private fun scan(world: TestWorld, claimed: List<Claimed> = emptyList(), templates: List<Template> = Signatures.all) =
        Scanner(world, templates).update(world.all, claimed).sightings

    @Test
    fun `every signature finds itself, and only itself`() {
        for (template in Signatures.all) {
            val kind = (template.subject as Subject.Known).kind
            val (x, z) = when (kind.zone) {
                Zone.JUNGLE, Zone.MAGMA_FIELDS, null -> 300 to 300
                Zone.MITHRIL_DEPOSITS -> 700 to 300
                Zone.GOBLIN_HOLDOUT -> 300 to 700
                Zone.PRECURSOR_REMNANTS -> 700 to 700
                Zone.CRYSTAL_NUCLEUS -> error("nothing is looked for in the nucleus")
            }
            val y = if (kind == StructureKind.KHAZAD_DUM) 40 else 90
            val world = TestWorld().ground(x - 64, z - 64, x + 64, z + 64)
            for (cell in template.cells) {
                if (cell.type == Palette.PLAIN) continue
                world.put(x + cell.dx, y + cell.dy, z + cell.dz, Palette.entry(cell.type)!!.name)
            }
            val found = scan(world)
            assertEquals(listOf(template.subject), found.map { it.subject }, "looking for $kind")
            val mark = template.mark
            assertEquals(Spot(x + mark.x, y + mark.y, z + mark.z), found.single().spot, "marking $kind")
            assertTrue(found.single().lasting)
        }
    }

    @Test
    fun `a signature in the wrong part of the Hollows, or one block off, is nothing`() {
        val far = TestWorld().ground(680, 680, 720, 720)
        far.column(700, 90, 700, "jungle_stairs", "jungle_planks", "glowstone")
        assertEquals(emptyList<Sighting>(), scan(far))

        val off = TestWorld().ground(280, 280, 320, 320)
        off.column(300, 90, 300, "jungle_stairs", "jungle_slab", "glowstone")
        assertEquals(emptyList<Sighting>(), scan(off))
    }

    @Test
    fun `matches next to each other are one structure, far apart they are two`() {
        val world = TestWorld().ground(240, 240, 400, 400)
        world.column(300, 90, 300, "jungle_stairs", "jungle_planks", "glowstone")
        world.column(304, 98, 303, "jungle_stairs", "jungle_planks", "glowstone")
        world.column(300, 80, 300, null, "polished_granite", "jungle_slab")
        world.column(380, 90, 380, "jungle_stairs", "jungle_planks", "glowstone")
        val towers = scan(world).of(StructureKind.KEY_GUARDIAN)
        assertEquals(2, towers.size)
        assertEquals(setOf(3, 1), towers.map { it.weight }.toSet())
    }

    @Test
    fun `a signature is found once the last chunk section it reaches into is seen`() {
        // 28 blocks high: the fire at the top is what is looked for, and its foot is two sections below.
        val names = List(4) { "stone_bricks" } + List(20) { null } + listOf("stone_bricks", "stone_bricks", "fire", "stone_bricks")
        val seen = TestWorld().ground(690, 290, 710, 310)
        val scanner = Scanner(seen, Signatures.all)
        val low = seen.column(700, 77, 300, *names.take(4).toTypedArray())
        val high = seen.column(700, 101, 300, *names.drop(24).toTypedArray())

        // The scanner is told of the top first, while the foot was still plain in its eyes, then of the foot alone.
        val foot = TestWorld().ground(690, 290, 710, 310)
        foot.column(700, 101, 300, *names.drop(24).toTypedArray())
        assertTrue(Scanner(foot, Signatures.all).update(foot.all, emptyList()).sightings.isEmpty())

        scanner.update(high, emptyList())
        assertEquals(1, scanner.update(low, emptyList()).sightings.of(StructureKind.CORLEONE).size)
    }

    @Test
    fun `a structure whose blocks go stops being seen`() {
        val world = TestWorld().ground(280, 280, 320, 320)
        val at = world.column(300, 90, 300, "jungle_stairs", "jungle_planks", "glowstone")
        val scanner = Scanner(world, Signatures.all)
        assertEquals(1, scanner.update(world.all, emptyList()).sightings.size)
        world.put(300, 91, 300, "oak_planks")
        assertEquals(0, scanner.update(at, emptyList()).sightings.size)
    }

    @Test
    fun `a vein of jasper is a grotto, a pane is not, and the nucleus never is`() {
        val world = TestWorld().ground(280, 280, 330, 330).ground(500, 500, 520, 520)
        world.put(285, 100, 285, "magenta_stained_glass")
        assertEquals(emptyList<Sighting>(), scan(world))

        // Across a section border, so it only adds up when the two are taken together.
        for (x in 300..307) world.put(x, 100, 300, "magenta_stained_glass")
        for (x in 500..515) world.put(x, 100, 510, "magenta_stained_glass")
        val grotto = scan(world).single()
        assertEquals(Subject.Known(StructureKind.FAIRY_GROTTO), grotto.subject)
        assertFalse(grotto.lasting)
        assertTrue(grotto.spot.within(Spot(303, 100, 300), 3), "${grotto.spot}")
    }

    @Test
    fun `worms are fished in open lava in the Precursor Remnants above the magma`() {
        val world = TestWorld().ground(680, 680, 720, 720).ground(280, 280, 320, 320)
        for ((x0, z0) in listOf(700 to 700, 300 to 300)) for (x in 0 until 6) for (z in 0 until 6) {
            world.put(x0 + x, 90, z0 + z, "lava")
            // The same pool in the Magma Fields, where there is lava everywhere.
            world.put(x0 + x, 40, z0 + z, "lava")
        }
        val spots = scan(world).of(StructureKind.WORM_FISHING)
        assertEquals(1, spots.size)
        assertTrue(spots.single().spot.within(Spot(703, 90, 703), 4))
    }

    /** A hut of [side]² with four sorts of block. */
    private fun hut(world: TestWorld, x: Int, y: Int, z: Int, side: Int = 6) {
        for (dx in 0 until side) for (dz in 0 until side) {
            world.put(x + dx, y, z + dz, "oak_planks")
            world.put(x + dx, y + 4, z + dz, "dark_oak_stairs")
            if (dx == 0 || dz == 0 || dx == side - 1 || dz == side - 1) world.put(x + dx, y + 1, z + dz, "bookshelf")
        }
        world.put(x + 2, y + 1, z + 2, "crafting_table")
    }

    @Test
    fun `something built that has no name is an unknown structure`() {
        val world = TestWorld().ground(620, 240, 780, 400)
        hut(world, 700, 100, 300)
        val found = scan(world).single()
        assertEquals(Subject.Unknown, found.subject)
        assertTrue(found.spot.within(Spot(702, 102, 302), 4), "${found.spot}")
    }

    @Test
    fun `what a known structure is made of is not an unknown one as well`() {
        val world = TestWorld().ground(620, 240, 780, 400)
        hut(world, 700, 100, 300)
        assertEquals(emptyList<Sighting>(), scan(world, claimed = listOf(Claimed(Spot(690, 100, 300), 40))))
    }

    @Test
    fun `blocks that are all over the place are the ground, whatever they are`() {
        val world = TestWorld().ground(620, 240, 780, 400)
        val names = listOf("oak_planks", "dark_oak_stairs", "bookshelf", "crafting_table")
        for (x in 620..780 step 16) for (z in 240..400 step 16) for (i in 0 until 32) {
            world.put((x and -16) + i % 8, 100, (z and -16) + i / 8, names[i % 4])
        }
        val result = Scanner(world, Signatures.all).update(world.all, emptyList())
        assertEquals(emptyList<Sighting>(), result.sightings)
        assertEquals(names.map { Palette.named(it) }.toSet(), result.terrain[Zone.MITHRIL_DEPOSITS])
    }

    @Test
    fun `nothing is called unknown before enough has been seen to know the ground`() {
        val world = TestWorld().ground(690, 290, 715, 315)
        hut(world, 700, 100, 300)
        val result = Scanner(world, Signatures.all).update(world.all, emptyList())
        assertEquals(emptyList<Sighting>(), result.sightings)
        assertTrue(result.terrain.isEmpty())
    }

    @Test
    fun `explored columns follow the records`() {
        val world = TestWorld().ground(300, 300, 300, 300)
        val scanner = Scanner(world, emptyList())
        val index = Hollows.columnIndex(300 shr 4, 300 shr 4)
        val keys = world.all
        val explored = scanner.update(keys, emptyList()).explored
        assertEquals(listOf(index), explored.indices.filter { explored[it] })
        keys.forEach { world.remove(it) }
        assertTrue(scanner.update(keys, emptyList()).explored.none { it })
    }
}
