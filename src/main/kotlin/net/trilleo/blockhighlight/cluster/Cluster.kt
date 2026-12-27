package net.trilleo.blockhighlight.cluster

import it.unimi.dsi.fastutil.longs.LongArrays
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import net.trilleo.blockhighlight.model.BlockRule

/**
 * Blocks of one rule that are drawn as one thing: a vein, or a piece of one too large for a single dot to say where it is.
 *
 * The blocks never change. When one of them does, [ClusterIndex] replaces the cluster, so whatever is worked out from them
 * can be kept here for as long as the cluster exists.
 *
 * @property blocks packed positions, in no particular order.
 */
class Cluster(val rule: BlockRule, val blocks: LongArray) {
    /** How many blocks the whole vein has, which is more than [blocks] for a piece of a large one. */
    var total: Int = blocks.size

    val minX: Int
    val minY: Int
    val minZ: Int
    val maxX: Int
    val maxY: Int
    val maxZ: Int

    /** The middle of all [blocks], which need not be inside any of them. */
    val centre: Vec3

    init {
        var x0 = Int.MAX_VALUE
        var y0 = Int.MAX_VALUE
        var z0 = Int.MAX_VALUE
        var x1 = Int.MIN_VALUE
        var y1 = Int.MIN_VALUE
        var z1 = Int.MIN_VALUE
        var sumX = 0L
        var sumY = 0L
        var sumZ = 0L
        for (pos in blocks) {
            val x = BlockPos.getX(pos)
            val y = BlockPos.getY(pos)
            val z = BlockPos.getZ(pos)
            if (x < x0) x0 = x
            if (y < y0) y0 = y
            if (z < z0) z0 = z
            if (x > x1) x1 = x
            if (y > y1) y1 = y
            if (z > z1) z1 = z
            sumX += x
            sumY += y
            sumZ += z
        }
        minX = x0
        minY = y0
        minZ = z0
        maxX = x1
        maxY = y1
        maxZ = z1
        val n = blocks.size.toDouble()
        centre = Vec3(sumX / n + 0.5, sumY / n + 0.5, sumZ / n + 0.5)
    }

    /** Whether the player is close enough that the blocks are shown one by one. */
    var expanded: Boolean = false

    /** The hull around the blocks, or null until it is needed. Dropped when a block next to the cluster changes. */
    var hull: Mesh? = null

    /** Where the dot is put. See [DotAim]. */
    val aim = Aim()

    /** [blocks], the one nearest to [centre] first. */
    val byCentre: LongArray by lazy(LazyThreadSafetyMode.NONE) {
        blocks.copyOf().also { sorted ->
            LongArrays.quickSort(sorted) { a, b ->
                val order = fromCentre(a).compareTo(fromCentre(b))
                // The same blocks always give the same order, so a dot does not move when a cluster is worked out again.
                if (order != 0) order else a.compareTo(b)
            }
        }
    }

    private fun fromCentre(pos: Long): Double = distanceSqr(pos, centre.x, centre.y, centre.z)

    /** The squared distance from a point to the box around the blocks. Zero inside it. */
    fun distanceToBoundsSqr(x: Double, y: Double, z: Double): Double {
        val dx = outside(x, minX, maxX + 1)
        val dy = outside(y, minY, maxY + 1)
        val dz = outside(z, minZ, maxZ + 1)
        return dx * dx + dy * dy + dz * dz
    }

    private fun outside(value: Double, from: Int, to: Int): Double =
        if (value < from) from - value else if (value > to) value - to else 0.0

    companion object {
        /** The squared distance from the middle of the block at [pos] to a point. */
        fun distanceSqr(pos: Long, x: Double, y: Double, z: Double): Double {
            val dx = BlockPos.getX(pos) + 0.5 - x
            val dy = BlockPos.getY(pos) + 0.5 - y
            val dz = BlockPos.getZ(pos) + 0.5 - z
            return dx * dx + dy * dy + dz * dz
        }
    }
}

/**
 * Where a cluster's dot goes, as last worked out by [DotAim].
 *
 * @property spot a point on the open face of one of the blocks that the player can see, or null while none is known.
 * @property face the way that face looks.
 * @property block the block [spot] is on.
 * @property due the tick it has to be looked at again.
 * @property next how many blocks have been tried in vain, so that the next attempt goes on from there.
 */
class Aim {
    var spot: Vec3? = null
    var face: Vec3 = Vec3.ZERO
    var block: Long = 0L
    var due: Long = 0L
    var next: Int = 0
}
