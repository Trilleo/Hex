package net.trilleo.worldcache

/**
 * A read-only view of the world as a grid of small integers — one *class* per block, chosen by whoever asked for
 * the grid.
 *
 * This is the whole interface between the world cache and the features that read it, and it deliberately knows
 * nothing about Minecraft: a feature's search code is written against this, so it can be unit tested against a
 * grid built by hand, and it can run on a worker thread without touching a live level.
 *
 * Class `0` is [UNKNOWN] for every grid: a block that was never seen. What the other values mean is up to the
 * [CacheLayer] that produced the grid.
 */
fun interface BlockGrid {

    /** The class recorded for the block at x, y, z, or [UNKNOWN] when it was never seen. */
    fun classAt(x: Int, y: Int, z: Int): Int

    companion object {
        /** A block the cache has no record of — not loaded yet, outside the layer's height, or another island. */
        const val UNKNOWN: Int = 0
    }
}
