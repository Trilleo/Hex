package net.trilleo.puzzle

/**
 * Where a dungeon room stands in the world, and which way round.
 *
 * Every room is built from one of Hypixel's templates and turned by a multiple of 90°, so a solver writes down
 * positions *relative to the template* — `x` and `z` from 0 to 30, heights as they are — and this turns them into
 * world positions and back.
 *
 * Rooms stand on a fixed grid: 31 blocks and a one-block gap, with the corners at `-8 + 32n`.
 *
 * @property turn how many quarter turns the room is rotated by, 0 to 3.
 */
data class DungeonRoom(val cornerX: Int, val cornerZ: Int, val turn: Int) {

    /** The world X of the template position ([x], [z]). */
    fun worldX(x: Int, z: Int): Int = cornerX + when (turn) {
        0 -> x
        1 -> LAST - z
        2 -> LAST - x
        else -> z
    }

    /** The world Z of the template position ([x], [z]). */
    fun worldZ(x: Int, z: Int): Int = cornerZ + when (turn) {
        0 -> z
        1 -> x
        2 -> LAST - z
        else -> LAST - x
    }

    /** Whether the world column ([x], [z]) is inside the room, or within [margin] blocks of it. */
    fun contains(x: Int, z: Int, margin: Int = 0): Boolean =
        x in cornerX - margin..cornerX + LAST + margin && z in cornerZ - margin..cornerZ + LAST + margin

    companion object {
        private const val LAST = 30
        private const val GRID = 32
        private const val ORIGIN = 8

        /** The room corner for a world X or Z: the grid is the same both ways. */
        fun cornerOf(coordinate: Int): Int = Math.floorDiv(coordinate + ORIGIN, GRID) * GRID - ORIGIN
    }
}
