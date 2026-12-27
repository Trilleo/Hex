package net.trilleo.blockhighlight.cluster

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

/**
 * Finds the place for a cluster's dot: on a block near the middle that the player can see.
 *
 * The middle itself is no good. It is inside rock for nearly every vein, and a dot there would either be hidden by the vein
 * it stands for or, drawn through everything, tell the player about veins they cannot see. So a dot sits on an open face
 * with nothing in between, and a cluster without one has no dot.
 */
object DotAim {

    private var tick = 0L
    private var cursor = 0

    /** Looks again at those of [clusters] whose turn it is, as far as this tick's time goes. The rest wait for the next. */
    fun tick(level: ClientLevel, viewer: Entity, eye: Vec3, clusters: List<Cluster>) {
        tick++
        if (clusters.isEmpty()) return
        val deadline = System.nanoTime() + BUDGET_NANOS
        if (cursor >= clusters.size) cursor = 0
        repeat(clusters.size) {
            val cluster = clusters[cursor]
            cursor = (cursor + 1) % clusters.size
            // A due time far ahead is one from before the count started over.
            if (cluster.aim.due > tick && cluster.aim.due - tick <= RETRY_TICKS) return@repeat
            aim(level, viewer, eye, cluster)
            if (System.nanoTime() > deadline) return
        }
    }

    private fun aim(level: ClientLevel, viewer: Entity, eye: Vec3, cluster: Cluster) {
        val aim = cluster.aim
        val blocks = cluster.byCentre
        // The best place first, then the one it has, so that a dot moves to the middle when it can and stays put otherwise.
        if (take(level, viewer, eye, aim, blocks[0])) return
        if (aim.spot != null && take(level, viewer, eye, aim, aim.block)) return
        for (i in 0 until minOf(TRIES, blocks.size)) {
            if (take(level, viewer, eye, aim, blocks[(aim.next + i) % blocks.size])) return
        }
        aim.next = (aim.next + TRIES) % blocks.size
        aim.spot = null
        aim.due = tick + RETRY_TICKS
    }

    private fun take(level: ClientLevel, viewer: Entity, eye: Vec3, aim: Aim, block: Long): Boolean {
        val spot = visibleSpot(level, viewer, eye, block) ?: return false
        aim.spot = spot
        // Straight out from the middle of the block, one block long.
        aim.face = spot.subtract(Vec3.atCenterOf(BlockPos.of(block))).scale(1 / OFF_CENTRE)
        aim.block = block
        aim.next = 0
        aim.due = tick + KEEP_TICKS
        return true
    }

    /** A point just off a face of the block at [pos] that can be seen from [eye], or null when there is none. */
    fun visibleSpot(level: ClientLevel, viewer: Entity, eye: Vec3, pos: Long): Vec3? {
        val x = BlockPos.getX(pos)
        val y = BlockPos.getY(pos)
        val z = BlockPos.getZ(pos)
        val away = doubleArrayOf(eye.x - x - 0.5, eye.y - y - 0.5, eye.z - z - 0.5)
        // Only the faces turned toward the eye can be seen, the one turned to it the most first.
        val first = (0..2).maxBy { abs(away[it]) }
        for (i in 0..2) {
            val axis = (first + i) % 3
            if (abs(away[axis]) <= 0.5) continue
            val step = if (away[axis] > 0) 1 else -1
            val dx = if (axis == 0) step else 0
            val dy = if (axis == 1) step else 0
            val dz = if (axis == 2) step else 0
            if (level.getBlockState(BlockPos(x + dx, y + dy, z + dz)).isSolidRender) continue
            val spot = Vec3(x + 0.5 + dx * OFF_CENTRE, y + 0.5 + dy * OFF_CENTRE, z + 0.5 + dz * OFF_CENTRE)
            // VISUAL is what can be seen past: glass, which gemstones are made of, does not stop it.
            val hit = level.clip(ClipContext(eye, spot, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer))
            if (hit.type == HitResult.Type.MISS || hit.blockPos.asLong() == pos) return spot
        }
        return null
    }

    private const val OFF_CENTRE = 0.52

    /** How many blocks of a cluster are tried each time none is in sight. The next time goes on with others. */
    private const val TRIES = 6
    private const val KEEP_TICKS = 4L
    private const val RETRY_TICKS = 10L
    private const val BUDGET_NANOS = 1_000_000L
}
