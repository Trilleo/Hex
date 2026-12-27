package net.trilleo.blockhighlight.cluster

import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.VoxelShape

/** Whether a place in the world is part of something. */
fun interface Filled {
    fun at(x: Int, y: Int, z: Int): Boolean
}

/**
 * Lines and faces ready to be drawn.
 *
 * @property lines two points for each line.
 * @property faces four corners for each face.
 */
class Mesh(val lines: Array<Vec3>, val faces: Array<Vec3>) {

    companion object {
        /** Faces are put a hair in front of the block's own, so that the two do not flicker through each other. */
        const val LIFT = 0.002

        /**
         * The hull around [blocks]: the faces that look out of the cluster, and the edges where it bends. Where two blocks
         * touch, or a wall runs on straight, there is nothing.
         *
         * [filled] says whether a position holds a block of the cluster. It is asked about positions that are not in [blocks]
         * too, which is the point: those are blocks nobody can see, buried behind the ones that count, and without them a vein
         * of glass would show walls inside itself.
         */
        fun hull(blocks: LongArray, filled: Filled): Mesh {
            val faces = ArrayList<Vec3>()
            val edges = Array(3) { LongOpenHashSet() }
            for (pos in blocks) {
                val at = intArrayOf(BlockPos.getX(pos), BlockPos.getY(pos), BlockPos.getZ(pos))
                for (axis in 0..2) {
                    if (!filled.beside(at, axis, -1)) face(faces, at, axis, 0)
                    if (!filled.beside(at, axis, 1)) face(faces, at, axis, 1)
                    val u = (axis + 1) % 3
                    val v = (axis + 2) % 3
                    for (side in 0..1) for (end in 0..1) {
                        if (bends(at, u, side * 2 - 1, v, end * 2 - 1, filled)) {
                            val corner = at.copyOf()
                            corner[u] += side
                            corner[v] += end
                            edges[axis].add(BlockPos.asLong(corner[0], corner[1], corner[2]))
                        }
                    }
                }
            }
            val lines = ArrayList<Vec3>()
            for (axis in 0..2) join(edges[axis], axis, lines)
            return Mesh(lines.toTypedArray(), faces.toTypedArray())
        }

        private fun Filled.beside(from: IntArray, axis: Int, step: Int): Boolean = at(
            from[0] + if (axis == 0) step else 0,
            from[1] + if (axis == 1) step else 0,
            from[2] + if (axis == 2) step else 0,
        )

        /**
         * Whether the surface has a corner along the edge that the block at [at] shares with the three blocks on that side of
         * it. It has none when the block has exactly one direct neighbour there, since the wall then runs on, nor when all
         * four places are taken.
         */
        private fun bends(at: IntArray, u: Int, du: Int, v: Int, dv: Int, filled: Filled): Boolean {
            val beside = filled.beside(at, u, du)
            val above = filled.beside(at, v, dv)
            val across = at.copyOf().let {
                it[u] += du
                it[v] += dv
                filled.at(it[0], it[1], it[2])
            }
            return if (across) !(beside && above) else beside == above
        }

        /** The face of the block at [at] on the low or high side of [axis]. */
        private fun face(into: MutableList<Vec3>, at: IntArray, axis: Int, side: Int) {
            val u = (axis + 1) % 3
            val v = (axis + 2) % 3
            for ((cu, cv) in CORNERS) {
                val point = doubleArrayOf(at[0].toDouble(), at[1].toDouble(), at[2].toDouble())
                point[axis] += if (side == 1) 1 + LIFT else -LIFT
                point[u] += cu.toDouble()
                point[v] += cv.toDouble()
                into += Vec3(point[0], point[1], point[2])
            }
        }

        /** Turns edges one block long into as few lines as they make. */
        private fun join(edges: LongOpenHashSet, axis: Int, into: MutableList<Vec3>) {
            val iterator = edges.iterator()
            while (iterator.hasNext()) {
                val edge = iterator.nextLong()
                if (edges.contains(along(edge, axis, -1))) continue
                var length = 1
                while (edges.contains(along(edge, axis, length))) length++
                into += corner(edge)
                into += corner(along(edge, axis, length))
            }
        }

        private fun along(pos: Long, axis: Int, by: Int): Long = BlockPos.asLong(
            BlockPos.getX(pos) + if (axis == 0) by else 0,
            BlockPos.getY(pos) + if (axis == 1) by else 0,
            BlockPos.getZ(pos) + if (axis == 2) by else 0,
        )

        private fun corner(pos: Long) =
            Vec3(BlockPos.getX(pos).toDouble(), BlockPos.getY(pos).toDouble(), BlockPos.getZ(pos).toDouble())

        private val CORNERS = listOf(0 to 0, 1 to 0, 1 to 1, 0 to 1)

        /** A block's own [shape], measured from the block's corner. */
        fun shape(shape: VoxelShape): Mesh {
            val lines = ArrayList<Vec3>()
            val faces = ArrayList<Vec3>()
            shape.forAllEdges { x1, y1, z1, x2, y2, z2 ->
                lines += Vec3(x1, y1, z1)
                lines += Vec3(x2, y2, z2)
            }
            shape.forAllBoxes { x1, y1, z1, x2, y2, z2 ->
                val low = doubleArrayOf(x1 - LIFT, y1 - LIFT, z1 - LIFT)
                val high = doubleArrayOf(x2 + LIFT, y2 + LIFT, z2 + LIFT)
                for (axis in 0..2) for (side in listOf(low, high)) {
                    val u = (axis + 1) % 3
                    val v = (axis + 2) % 3
                    for ((cu, cv) in CORNERS) {
                        val point = DoubleArray(3)
                        point[axis] = side[axis]
                        point[u] = if (cu == 0) low[u] else high[u]
                        point[v] = if (cv == 0) low[v] else high[v]
                        faces += Vec3(point[0], point[1], point[2])
                    }
                }
            }
            return Mesh(lines.toTypedArray(), faces.toTypedArray())
        }
    }
}
