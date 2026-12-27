package net.trilleo.skyblock

/**
 * Tells when the player gets into a place and out of it, for the rules that are about just that.
 *
 * **Not knowing where the player is is not a departure.** [SkyblockLocation] reports nothing for "I cannot tell" rather
 * than for "you left": its sources are empty for the first seconds after a join and can hiccup at any time. So the last
 * place that was known for certain stands until there is another one. That also carries it across the join in the middle of
 * every trip between two islands, which is what makes leaving the first one noticeable at all.
 */
class PlaceEdges {
    private var settled: Here = Here.UNKNOWN

    /** Set by [arrived], so that the first place after a join counts as entered even if it is the one before the join. */
    private var fresh = true

    /** A change of place. [entered] and [left] say what it means for a rule about one. */
    class Move internal constructor(private val before: Here, private val after: Here, private val fresh: Boolean) {
        fun entered(list: String): Boolean = LocationValue.isIn(list, after) && (fresh || !LocationValue.isIn(list, before))

        fun left(list: String): Boolean = LocationValue.isIn(list, before) && !LocationValue.isIn(list, after)
    }

    /** The player joined a server, or was moved to another one. */
    fun arrived() {
        fresh = true
    }

    /** The player is gone from the server for good. */
    fun reset() {
        settled = Here.UNKNOWN
        fresh = true
    }

    /** Null as long as nothing has changed that is known for certain. */
    fun update(here: Here): Move? {
        if (here.place == null || !fresh && here == settled) return null
        // The sidebar missing a beat does not take the player out of the area they were in.
        if (here.area == null && here.island != null && here.island == settled.island && settled.area != null) return null
        val move = Move(settled, here, fresh)
        settled = here
        fresh = false
        return move
    }
}
