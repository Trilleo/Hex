package net.trilleo.blockhighlight.cluster

import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The hull around a cluster: one shape, with nothing inside it. */
class MeshTest {

    private fun hull(vararg blocks: Triple<Int, Int, Int>, hidden: Set<Triple<Int, Int, Int>> = emptySet()): Mesh {
        val filled = blocks.toSet() + hidden
        val packed = LongArray(blocks.size) { i -> blocks[i].let { BlockPos.asLong(it.first, it.second, it.third) } }
        return Mesh.hull(packed) { x, y, z -> Triple(x, y, z) in filled }
    }

    private val Mesh.lineCount get() = lines.size / 2
    private val Mesh.faceCount get() = faces.size / 4

    private fun Mesh.lengths(): List<Double> = lines.toList().chunked(2).map { (a, b) -> a.distanceTo(b) }.sorted()

    @Test
    fun `one block is a cube`() {
        val mesh = hull(Triple(5, -3, 7))
        assertEquals(12, mesh.lineCount)
        assertEquals(6, mesh.faceCount)
        assertTrue(mesh.lines.contains(Vec3(5.0, -3.0, 7.0)))
        assertTrue(mesh.lines.contains(Vec3(6.0, -2.0, 8.0)))
    }

    @Test
    fun `two blocks side by side are one box with long edges`() {
        val mesh = hull(Triple(0, 0, 0), Triple(1, 0, 0))
        assertEquals(12, mesh.lineCount)
        assertEquals(List(8) { 1.0 } + List(4) { 2.0 }, mesh.lengths())
        assertEquals(10, mesh.faceCount)
    }

    @Test
    fun `a solid cube of blocks has only its outer edges`() {
        val blocks = (0..2).flatMap { x -> (0..2).flatMap { y -> (0..2).map { z -> Triple(x, y, z) } } }
        val mesh = hull(*blocks.toTypedArray())
        assertEquals(List(12) { 3.0 }, mesh.lengths())
        assertEquals(6 * 9, mesh.faceCount)
    }

    @Test
    fun `an L has its inner corner`() {
        val mesh = hull(Triple(0, 0, 0), Triple(1, 0, 0), Triple(0, 0, 1))
        // Six corners seen from above: six lines at the top, six at the bottom and six down.
        assertEquals(18, mesh.lineCount)
        assertEquals(14, mesh.faceCount)
    }

    @Test
    fun `blocks that meet only at an edge keep that edge`() {
        val mesh = hull(Triple(0, 0, 0), Triple(1, 1, 0))
        assertEquals(12, mesh.faceCount)
        // Twelve edges each, one of them shared. Four of one block run straight on into four of the other.
        assertEquals(19, mesh.lineCount)
        assertTrue(mesh.lines.toList().chunked(2).any { it.toSet() == setOf(Vec3(1.0, 1.0, 0.0), Vec3(1.0, 1.0, 1.0)) })
    }

    @Test
    fun `there is no wall toward a block of the vein that is buried behind it`() {
        val mesh = hull(Triple(0, 0, 0), hidden = setOf(Triple(1, 0, 0)))
        assertEquals(5, mesh.faceCount)
        // The four edges around the shared side are gone with it.
        assertEquals(8, mesh.lineCount)
    }
}
