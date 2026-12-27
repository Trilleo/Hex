package net.trilleo.blockhighlight.cluster

import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import net.trilleo.blockhighlight.model.BlockRule
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import kotlin.random.Random

/** Which blocks end up in one cluster, and that this stays right while blocks come and go. */
class ClusterIndexTest {

    private val mithril = BlockRule()
    private val titanium = BlockRule()

    /** The matches there are, and an index that is told about every change to them. */
    private inner class World(reach: Int = 1, span: Int = 16) {
        val hits = HashMap<Long, BlockRule>()
        val index = ClusterIndex().apply { reset(reach, span) }

        fun add(vararg at: Triple<Int, Int, Int>, rule: BlockRule = mithril) = at.forEach { (x, y, z) ->
            hits[BlockPos.asLong(x, y, z)] = rule
            index.touch(BlockPos.asLong(x, y, z))
        }

        fun remove(x: Int, y: Int, z: Int) {
            hits.remove(BlockPos.asLong(x, y, z))
            index.touch(BlockPos.asLong(x, y, z))
        }

        fun refresh() = index.refresh { hits[it] }

        fun sizes(): List<Int> {
            refresh()
            return index.clusters.map { it.blocks.size }.sorted()
        }
    }

    private fun row(from: Int, to: Int, y: Int = 0, z: Int = 0) =
        (from..to).map { Triple(it, y, z) }.toTypedArray()

    @Test
    fun `blocks that touch are one cluster, corners included`() {
        val world = World()
        world.add(Triple(0, 0, 0), Triple(1, 0, 0), Triple(2, 1, 1))
        world.add(Triple(10, 0, 0))
        assertEquals(listOf(1, 3), world.sizes())
    }

    @Test
    fun `a larger reach bridges gaps`() {
        val apart = arrayOf(Triple(0, 0, 0), Triple(2, 0, 0), Triple(5, 0, 0))
        assertEquals(listOf(1, 1, 1), World(reach = 1).apply { add(*apart) }.sizes())
        assertEquals(listOf(1, 2), World(reach = 2).apply { add(*apart) }.sizes())
        assertEquals(listOf(3), World(reach = 3).apply { add(*apart) }.sizes())
    }

    @Test
    fun `two rules never share a cluster`() {
        val world = World()
        world.add(Triple(0, 0, 0), Triple(1, 0, 0))
        world.add(Triple(2, 0, 0), rule = titanium)
        world.refresh()
        assertEquals(2, world.index.clusters.size)
        assertSame(titanium, world.index.at(BlockPos.asLong(2, 0, 0))?.rule)
    }

    @Test
    fun `mining the middle splits a vein and putting it back joins it`() {
        val world = World()
        world.add(*row(0, 6))
        assertEquals(listOf(7), world.sizes())
        world.remove(3, 0, 0)
        assertEquals(listOf(3, 3), world.sizes())
        world.add(Triple(3, 0, 0))
        assertEquals(listOf(7), world.sizes())
    }

    @Test
    fun `a block that changes rule changes cluster`() {
        val world = World()
        world.add(*row(0, 4))
        world.refresh()
        world.add(Triple(2, 0, 0), rule = titanium)
        assertEquals(listOf(1, 2, 2), world.sizes())
    }

    @Test
    fun `a vein that nothing happened to is left alone`() {
        val world = World()
        world.add(*row(0, 4))
        world.add(*row(20, 24))
        world.refresh()
        val untouched = world.index.at(BlockPos.asLong(22, 0, 0))
        world.remove(0, 0, 0)
        world.refresh()
        assertSame(untouched, world.index.at(BlockPos.asLong(22, 0, 0)))
    }

    @Test
    fun `mining a block that stands alone leaves nothing`() {
        val world = World()
        world.add(Triple(0, 0, 0))
        world.refresh()
        world.remove(0, 0, 0)
        assertEquals(emptyList<Int>(), world.sizes())
        assertNull(world.index.at(BlockPos.asLong(0, 0, 0)))
    }

    @Test
    fun `mining one end of a wide vein leaves the clusters at the other end as they are`() {
        val world = World(span = 16)
        world.add(*row(0, 47))
        world.refresh()
        val far = world.index.at(BlockPos.asLong(40, 0, 0))!!
        world.remove(0, 0, 0)
        world.refresh()
        assertSame(far, world.index.at(BlockPos.asLong(40, 0, 0)))
        assertEquals(47, far.total)
    }

    @Test
    fun `a ring that is cut once stays one vein`() {
        val ring = (0..6).flatMap { x -> (0..6).map { z -> Triple(x, 0, z) } }.filter { (x, _, z) -> x == 0 || x == 6 || z == 0 || z == 6 }
        val world = World()
        world.add(*ring.toTypedArray())
        world.remove(3, 0, 0)
        assertEquals(listOf(23), world.sizes())
        world.remove(3, 0, 6)
        assertEquals(listOf(11, 11), world.sizes())
    }

    @Test
    fun `a wide vein is cut into pieces that know how large the whole is`() {
        val world = World(span = 16)
        world.add(*row(0, 47))
        assertEquals(listOf(16, 16, 16), world.sizes())
        assertTrue(world.index.clusters.all { it.total == 48 })
    }

    @Test
    fun `a scrap past the grid line stays with its neighbour`() {
        // 0 to 15 is one cell of the grid, and 16 to 18 would be a dot of three blocks beside it.
        val world = World(span = 16)
        world.add(*row(0, 18))
        assertEquals(listOf(19), world.sizes())
    }

    @Test
    fun `scraps are not gathered into something as wide as the vein`() {
        // One block in every cell of the grid, joined by a reach of 3: nothing but scraps.
        val world = World(reach = 3, span = 8)
        world.add(*(0 until 40).map { Triple(it * 3, 0, 0) }.toTypedArray())
        world.refresh()
        assertTrue(world.index.clusters.all { it.maxX - it.minX + 1 <= 12 })
        assertEquals(40, world.index.clusters.sumOf { it.blocks.size })
    }

    @Test
    fun `the dot of a vein stays where it was when a block of it is mined`() {
        val world = World()
        world.add(*row(0, 6))
        world.refresh()
        val before = world.index.at(BlockPos.asLong(3, 0, 0))!!
        before.aim.spot = Vec3(4.5, 1.0, 0.5)
        before.aim.block = BlockPos.asLong(4, 0, 0)
        world.remove(0, 0, 0)
        world.refresh()
        val after = world.index.at(BlockPos.asLong(4, 0, 0))!!
        assertNotSame(before, after)
        assertEquals(before.aim.spot, after.aim.spot)
    }

    @Test
    fun `the block nearest the middle comes first`() {
        val world = World()
        world.add(*row(0, 4))
        world.refresh()
        val cluster = world.index.clusters.single()
        assertEquals(BlockPos.asLong(2, 0, 0), cluster.byCentre[0])
        assertEquals(Vec3(2.5, 0.5, 0.5), cluster.centre)
    }

    @Test
    fun `distance to the bounds is zero inside and measured from the face outside`() {
        val cluster = Cluster(mithril, longArrayOf(BlockPos.asLong(0, 0, 0), BlockPos.asLong(-3, 0, 0)))
        assertEquals(0.0, cluster.distanceToBoundsSqr(-1.0, 0.5, 0.5))
        assertEquals(4.0, cluster.distanceToBoundsSqr(3.0, 0.5, 0.5))
        assertEquals(1.0, cluster.distanceToBoundsSqr(-4.0, 0.5, 0.5))
    }

    /** The one that matters: whatever order changes come in, the result is the same as starting from nothing. */
    @Test
    fun `keeping up with changes gives what sorting from scratch does`() {
        for (reach in 1..3) for (seed in 0 until 12) {
            val random = Random(seed * 10 + reach)
            val world = World(reach, span = 8)
            repeat(60) { step ->
                repeat(random.nextInt(1, 25)) {
                    val at = Triple(random.nextInt(-12, 12), random.nextInt(-4, 4), random.nextInt(-12, 12))
                    if (random.nextInt(3) == 0) world.remove(at.first, at.second, at.third)
                    else world.add(at, rule = if (random.nextBoolean()) mithril else titanium)
                }
                world.refresh()
                val fresh = ClusterIndex().apply {
                    reset(reach, 8)
                    world.hits.keys.shuffled(random).forEach { touch(it) }
                    refresh { world.hits[it] }
                }
                assertEquals(describe(fresh), describe(world.index), "reach $reach, seed $seed, step $step")
            }
        }
    }

    private fun describe(index: ClusterIndex): Set<Triple<Boolean, Int, List<Long>>> =
        index.clusters.mapTo(HashSet()) { Triple(it.rule === mithril, it.total, it.blocks.sorted()) }
}
