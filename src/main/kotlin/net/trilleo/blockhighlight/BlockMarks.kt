package net.trilleo.blockhighlight

import it.unimi.dsi.fastutil.ints.IntArrays
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Block
import net.minecraft.world.phys.shapes.VoxelShape
import net.trilleo.blockhighlight.cluster.Cluster
import net.trilleo.blockhighlight.cluster.Mesh
import net.trilleo.blockhighlight.model.BlockLook
import net.trilleo.blockhighlight.model.BlockRule
import java.util.*
import kotlin.math.sqrt

/**
 * Decides what is drawn of everything [BlockScanner] found: the nearest matches within each rule's range, up to the tab's
 * maximum, each as a box of its own or together with the rest of its cluster.
 *
 * Mark `i` is the cluster `clusters[i]`, or the block at `positions[i]` when that is null.
 */
object BlockMarks {

    var count: Int = 0
        private set
    var positions: LongArray = LongArray(0)
        private set
    var rules: Array<BlockRule?> = emptyArray()
        private set
    var clusters: Array<Cluster?> = emptyArray()
        private set

    /** How far away each mark is, in blocks. Of a cluster, its nearest block. */
    var distances: FloatArray = FloatArray(0)
        private set

    /** What each box looks like when it is not a whole block, or null when it is. */
    var shapes: Array<Mesh?> = emptyArray()
        private set

    /** The clusters among the marks that are drawn as a dot which needs a place the player can see. */
    val dots = ArrayList<Cluster>()

    /** How many matches each rule has within its range, as of the last selection. */
    private val counts = IdentityHashMap<BlockRule, Int>()

    /** The game shares one shape between all blocks that look the same, so there are only ever a few of these. */
    private val meshes = IdentityHashMap<VoxelShape, Mesh>()

    // Kept between runs so a busy island does not allocate twenty times a second.
    private var foundPos = LongArray(256)
    private var foundDist = DoubleArray(256)
    private var foundRule = arrayOfNulls<BlockRule>(256)
    private var foundCluster = arrayOfNulls<Cluster>(256)
    private var order = IntArray(256)
    private var found = 0

    fun countFor(rule: BlockRule): Int = counts[rule] ?: 0

    fun clear() {
        counts.clear()
        dots.clear()
        found = 0
        keep(0)
    }

    fun select(
        level: ClientLevel,
        player: Player,
        hits: Collection<Long2ObjectOpenHashMap<BlockRule>>,
        clusters: Collection<Cluster>,
    ) {
        counts.clear()
        found = 0
        val x = player.x
        val y = player.eyeY
        val z = player.z

        for (map in hits) {
            for (entry in Long2ObjectMaps.fastIterable(map)) {
                val rule = entry.value
                // Counted below, with the rest of its cluster.
                if (BlockScanner.lookOf(rule) != BlockLook.BLOCKS) continue
                val distance = Cluster.distanceSqr(entry.longKey, x, y, z)
                if (distance > rule.maxDistance * rule.maxDistance) continue
                counts.merge(rule, 1, Int::plus)
                add(entry.longKey, distance, rule, null)
            }
        }
        for (cluster in clusters) consider(cluster, x, y, z)

        val taken = take(BlockHighlightConfig.settings.maxDrawn)
        keep(taken)
        fitShapes(level)
        dots.clear()
        for (i in 0 until count) {
            val cluster = this.clusters[i] ?: continue
            if (BlockScanner.lookOf(cluster.rule) == BlockLook.DOT && !cluster.rule.seeThrough) dots += cluster
        }
    }

    /** Adds [cluster] as one mark, or its blocks one by one when it is small or the player is right beside it. */
    private fun consider(cluster: Cluster, x: Double, y: Double, z: Double) {
        val settings = BlockHighlightConfig.settings
        val rule = cluster.rule
        val range = rule.maxDistance * rule.maxDistance
        if (cluster.distanceToBoundsSqr(x, y, z) > range) return

        var near = 0
        var nearest = Double.MAX_VALUE
        for (pos in cluster.blocks) {
            val distance = Cluster.distanceSqr(pos, x, y, z)
            if (distance > range) continue
            near++
            if (distance < nearest) nearest = distance
        }
        if (near == 0) return
        counts.merge(rule, near, Int::plus)

        // A little further to go back than to get here, or it would flicker for someone standing right on the line.
        val expandAt = settings.expandDistance + if (cluster.expanded) EXPAND_SLACK else 0.0
        cluster.expanded = settings.expandDistance > 0 && nearest <= expandAt * expandAt
        if (!cluster.expanded && cluster.total >= settings.clusterMin) {
            add(cluster.blocks[0], nearest, rule, cluster)
            return
        }
        for (pos in cluster.blocks) {
            val distance = Cluster.distanceSqr(pos, x, y, z)
            if (distance <= range) add(pos, distance, rule, null)
        }
    }

    private fun add(pos: Long, distance: Double, rule: BlockRule, cluster: Cluster?) {
        if (found == foundPos.size) {
            val size = found * 2
            foundPos = foundPos.copyOf(size)
            foundDist = foundDist.copyOf(size)
            foundRule = foundRule.copyOf(size)
            foundCluster = foundCluster.copyOf(size)
            order = IntArray(size)
        }
        foundPos[found] = pos
        foundDist[found] = distance
        foundRule[found] = rule
        foundCluster[found] = cluster
        found++
    }

    /** What mark [i] uses up of the maximum. A dot is one thing to draw, while an outline is as much as its blocks are. */
    private fun cost(i: Int): Int {
        val cluster = foundCluster[i] ?: return 1
        return if (BlockScanner.lookOf(cluster.rule) == BlockLook.OUTLINE) cluster.blocks.size else 1
    }

    /** Puts what is drawn at the front of [order] and returns how much that is: everything, or the nearest within [limit]. */
    private fun take(limit: Int): Int {
        var total = 0
        for (i in 0 until found) {
            order[i] = i
            total += cost(i)
        }
        if (total <= limit) return found
        val dist = foundDist
        IntArrays.quickSort(order, 0, found) { a, b -> dist[a].compareTo(dist[b]) }
        var used = 0
        for (i in 0 until found) {
            used += cost(order[i])
            // The nearest is drawn whatever it takes, or one large vein could leave nothing at all.
            if (used > limit && i > 0) return i
        }
        return found
    }

    private fun keep(taken: Int) {
        if (positions.size < taken) {
            positions = LongArray(taken)
            distances = FloatArray(taken)
            rules = arrayOfNulls(taken)
            clusters = arrayOfNulls(taken)
            shapes = arrayOfNulls(taken)
        }
        for (i in 0 until taken) {
            val from = order[i]
            positions[i] = foundPos[from]
            distances[i] = sqrt(foundDist[from]).toFloat()
            rules[i] = foundRule[from]
            clusters[i] = foundCluster[from]
        }
        // References past the end would keep a deleted rule alive.
        for (i in taken until count) {
            rules[i] = null
            clusters[i] = null
            shapes[i] = null
        }
        count = taken
        foundRule.fill(null)
        foundCluster.fill(null)
    }

    private fun fitShapes(level: ClientLevel) {
        val fit = BlockHighlightConfig.settings.fitShape
        if (meshes.size > MOST_MESHES) meshes.clear()
        for (i in 0 until count) {
            shapes[i] = if (fit && clusters[i] == null) shapeAt(level, positions[i]) else null
        }
    }

    private fun shapeAt(level: ClientLevel, packed: Long): Mesh? {
        val pos = BlockPos.of(packed)
        val shape = level.getBlockState(pos).getShape(level, pos)
        if (shape.isEmpty || Block.isShapeFullBlock(shape)) return null
        return meshes.getOrPut(shape) { Mesh.shape(shape) }
    }

    private const val EXPAND_SLACK = 2.0
    private const val MOST_MESHES = 512
}
