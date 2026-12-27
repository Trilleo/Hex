package net.trilleo.blockhighlight.cluster

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import it.unimi.dsi.fastutil.longs.LongArrayList
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet
import net.minecraft.core.BlockPos
import net.trilleo.blockhighlight.model.BlockRule
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Sorts matching blocks into clusters, and keeps them sorted as blocks come and go.
 *
 * Two blocks of the same rule are in one vein when they are at most [reach] blocks apart on every axis, or when a chain of
 * such blocks joins them. A vein wider than [span] is cut into several clusters along a grid fixed to the world, so that a
 * wall of Mithril gets a dot every so often rather than one in the middle of nowhere.
 *
 * Where the player is plays no part in any of this, which is what keeps a dot still while they walk. And since walls on
 * Hypixel grow back all the time, a change costs as little as possible: a block that is added joins the veins around it, one
 * that is taken away only has its vein searched when it may have held two halves together, and a cluster that still has the
 * same blocks stays the same object, with everything already worked out about it.
 */
class ClusterIndex {

    /**
     * Blocks that belong together.
     *
     * @property torn whether they may no longer do so, because a block between them went away.
     */
    private class Vein(val rule: BlockRule) {
        val blocks = LongOpenHashSet()
        var clusters: List<Cluster> = emptyList()
        var torn = false
    }

    private val veinAt = Long2ObjectOpenHashMap<Vein>()
    private val clusterAt = Long2ObjectOpenHashMap<Cluster>()
    private val touched = LongOpenHashSet()

    /** Veins whose blocks are no longer those of their clusters. */
    private val unsettled = ReferenceLinkedOpenHashSet<Vein>()
    private val found = ReferenceLinkedOpenHashSet<Cluster>()

    /** Every cluster there is. A single block is a cluster of one. */
    val clusters: Collection<Cluster> get() = found

    var reach: Int = 1
        private set
    var span: Int = 16
        private set

    /** Forgets everything, and sorts by [reach] and [span] from here on. */
    fun reset(reach: Int = this.reach, span: Int = this.span) {
        this.reach = reach
        this.span = span
        veinAt.clear()
        clusterAt.clear()
        touched.clear()
        unsettled.clear()
        found.clear()
    }

    fun at(pos: Long): Cluster? = clusterAt.get(pos)

    /** Notes that the block at [pos] started or stopped matching. Nothing happens until [refresh]. */
    fun touch(pos: Long) {
        touched.add(pos)
    }

    /** Drops the hulls around the block at [pos], which changed without necessarily being part of a cluster. */
    fun reshape(pos: Long) {
        if (clusterAt.isEmpty()) return
        val x = BlockPos.getX(pos)
        val y = BlockPos.getY(pos)
        val z = BlockPos.getZ(pos)
        for (dx in -1..1) for (dy in -1..1) for (dz in -1..1) {
            clusterAt.get(BlockPos.asLong(x + dx, y + dy, z + dz))?.hull = null
        }
    }

    /**
     * Brings the clusters up to date with everything that was [touch]ed, where [ruleAt] says which rule has the block at a
     * position now.
     */
    fun refresh(ruleAt: (Long) -> BlockRule?) {
        if (touched.isEmpty()) return
        val changed = touched.toLongArray()
        touched.clear()
        for (pos in changed) {
            val vein = veinAt.get(pos)
            val rule = ruleAt(pos)
            if (vein?.rule === rule) continue
            if (vein != null) takeOut(pos, vein)
            if (rule != null) putIn(pos, rule)
        }
        for (vein in unsettled) settle(vein)
        unsettled.clear()
    }

    private fun takeOut(pos: Long, vein: Vein) {
        veinAt.remove(pos)
        clusterAt.remove(pos)
        vein.blocks.remove(pos)
        if (!vein.torn && !holdsWithout(pos, vein)) vein.torn = true
        unsettled.add(vein)
    }

    /**
     * Whether [vein] is certain to hold together without the block at [pos]: every block that one reached can still reach
     * the others, by way of each other. If not, there may be a way around further out, which only a search can tell.
     */
    private fun holdsWithout(pos: Long, vein: Vein): Boolean {
        val near = LongArrayList()
        forEachNear(pos) { if (veinAt.get(it) === vein) near.add(it) }
        if (near.size <= 1) return true
        // Those reached so far are kept at the front.
        var reached = 1
        var i = 0
        while (i < reached) {
            val from = near.getLong(i++)
            for (j in reached until near.size) {
                val to = near.getLong(j)
                if (!within(from, to)) continue
                near.set(j, near.getLong(reached))
                near.set(reached++, to)
            }
        }
        return reached == near.size
    }

    private fun putIn(pos: Long, rule: BlockRule) {
        var home: Vein? = null
        forEachNear(pos) { near ->
            val vein = veinAt.get(near)
            val other = home
            if (vein != null && vein !== other && vein.rule === rule) home = if (other == null) vein else join(other, vein)
        }
        val vein = home ?: Vein(rule)
        vein.blocks.add(pos)
        veinAt.put(pos, vein)
        unsettled.add(vein)
    }

    /** Makes one vein of two, by moving the blocks of the smaller one. */
    private fun join(a: Vein, b: Vein): Vein {
        val (small, large) = if (a.blocks.size < b.blocks.size) a to b else b to a
        val blocks = small.blocks.iterator()
        while (blocks.hasNext()) veinAt.put(blocks.nextLong(), large)
        large.blocks.addAll(small.blocks)
        large.clusters += small.clusters
        large.torn = large.torn || small.torn
        unsettled.remove(small)
        return large
    }

    /** Sorts the blocks of [vein] into clusters again, keeping those that come out as they were. */
    private fun settle(vein: Vein) {
        // None at all when its last block went away.
        val veins = (if (vein.torn) tear(vein) else listOf(vein)).filterNot { it.blocks.isEmpty() }
        val cuts = veins.map { part -> cut(part.blocks.toLongArray()).map { it to same(it) } }

        val kept = ReferenceOpenHashSet<Cluster>()
        for (cut in cuts) for ((_, cluster) in cut) if (cluster != null) kept.add(cluster)
        // A dot starts out where the one it replaces was, so that it does not blink with every block that is mined.
        val aims = Long2ObjectOpenHashMap<Aim>()
        for (old in vein.clusters) {
            if (old in kept) continue
            found.remove(old)
            if (old.aim.spot != null) aims.put(old.aim.block, old.aim)
        }

        for ((part, cut) in veins.zip(cuts)) {
            part.clusters = cut.map { (blocks, cluster) -> cluster ?: Cluster(part.rule, blocks).also { add(it, aims) } }
            for (cluster in part.clusters) cluster.total = part.blocks.size
        }
    }

    private fun add(cluster: Cluster, aims: Long2ObjectOpenHashMap<Aim>) {
        found.add(cluster)
        for (pos in cluster.blocks) {
            clusterAt.put(pos, cluster)
            val old = (if (aims.isEmpty()) null else aims.remove(pos)) ?: continue
            cluster.aim.spot = old.spot
            cluster.aim.face = old.face
            cluster.aim.block = old.block
        }
    }

    /** The cluster that has exactly these [blocks] already, or null. */
    private fun same(blocks: LongArray): Cluster? {
        val cluster = clusterAt.get(blocks[0]) ?: return null
        return cluster.takeIf { it.blocks.size == blocks.size && blocks.all { pos -> clusterAt.get(pos) === it } }
    }

    /** Splits [vein] into those it fell apart into. */
    private fun tear(vein: Vein): List<Vein> {
        val loose = LongOpenHashSet(vein.blocks)
        val parts = ArrayList<Vein>()
        while (!loose.isEmpty()) {
            val part = Vein(vein.rule)
            for (pos in flood(loose)) {
                part.blocks.add(pos)
                veinAt.put(pos, part)
            }
            parts += part
        }
        return parts
    }

    /** Takes one block out of [loose], and with it every other that can be reached from there. */
    private fun flood(loose: LongOpenHashSet): LongArray {
        val blocks = LongArrayList()
        blocks.add(loose.iterator().nextLong())
        loose.remove(blocks.getLong(0))
        val places = (2 * reach + 1) * (2 * reach + 1) * (2 * reach + 1)
        var i = 0
        while (i < blocks.size && !loose.isEmpty()) {
            val pos = blocks.getLong(i++)
            // With few blocks left it is quicker to go through those than through every place one could be.
            if (loose.size < places) {
                val left = loose.iterator()
                while (left.hasNext()) {
                    val other = left.nextLong()
                    if (!within(pos, other)) continue
                    blocks.add(other)
                    left.remove()
                }
            } else {
                forEachNear(pos) { if (loose.remove(it)) blocks.add(it) }
            }
        }
        return blocks.toLongArray()
    }

    private fun within(a: Long, b: Long): Boolean = abs(BlockPos.getX(a) - BlockPos.getX(b)) <= reach &&
        abs(BlockPos.getY(a) - BlockPos.getY(b)) <= reach && abs(BlockPos.getZ(a) - BlockPos.getZ(b)) <= reach

    /** Cuts [blocks] into pieces no wider than [span], give or take what [tidy] adds. */
    private fun cut(blocks: LongArray): List<LongArray> {
        if (Piece(blocks).width <= span) return listOf(blocks)
        val cells = Long2ObjectOpenHashMap<LongArrayList>()
        for (pos in blocks) {
            val cell = BlockPos.asLong(
                Math.floorDiv(BlockPos.getX(pos), span),
                Math.floorDiv(BlockPos.getY(pos), span),
                Math.floorDiv(BlockPos.getZ(pos), span),
            )
            (cells.get(cell) ?: LongArrayList().also { cells.put(cell, it) }).add(pos)
        }
        return tidy(cells.keys.toLongArray().sorted().map { Piece(cells.get(it).toLongArray()) }).map { it.blocks }
    }

    /**
     * Gives the scraps the grid cut off back to the piece next to them, so that a few blocks on the far side of a line do not
     * get a dot of their own right beside the real one.
     */
    private fun tidy(pieces: List<Piece>): List<Piece> {
        val kept = pieces.sortedBy { it.blocks.size }.toMutableList()
        var i = 0
        while (i < kept.size) {
            val scrap = kept[i]
            val host = if (scrap.blocks.size >= SCRAP) null else {
                kept.filter { it !== scrap && it.widthWith(scrap) <= span + span / 2 }.minByOrNull { it.distanceTo(scrap) }
            }
            if (host == null) {
                i++
                continue
            }
            kept.removeAt(i)
            kept[kept.indexOf(host)] = Piece(host.blocks + scrap.blocks)
        }
        return kept
    }

    private class Piece(val blocks: LongArray) {
        private val low = intArrayOf(Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE)
        private val high = intArrayOf(Int.MIN_VALUE, Int.MIN_VALUE, Int.MIN_VALUE)

        init {
            for (pos in blocks) {
                note(0, BlockPos.getX(pos))
                note(1, BlockPos.getY(pos))
                note(2, BlockPos.getZ(pos))
            }
        }

        private fun note(axis: Int, value: Int) {
            low[axis] = min(low[axis], value)
            high[axis] = max(high[axis], value)
        }

        val width: Int get() = (0..2).maxOf { high[it] - low[it] + 1 }

        fun widthWith(other: Piece): Int =
            (0..2).maxOf { max(high[it], other.high[it]) - min(low[it], other.low[it]) + 1 }

        /** How far the middles are apart, squared and doubled, which is all that comparing them takes. */
        fun distanceTo(other: Piece): Int = (0..2).sumOf {
            val d = low[it] + high[it] - other.low[it] - other.high[it]
            d * d
        }
    }

    private inline fun forEachNear(pos: Long, action: (Long) -> Unit) {
        val x = BlockPos.getX(pos)
        val y = BlockPos.getY(pos)
        val z = BlockPos.getZ(pos)
        for (dx in -reach..reach) for (dy in -reach..reach) for (dz in -reach..reach) {
            if (dx != 0 || dy != 0 || dz != 0) action(BlockPos.asLong(x + dx, y + dy, z + dz))
        }
    }

    private companion object {
        /** A piece with fewer blocks than this is a scrap. */
        const val SCRAP = 8
    }
}
