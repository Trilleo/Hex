package net.trilleo.scatha

import net.trilleo.worldcache.BlockGrid

/**
 * The classes the scatha layer sorts Crystal Hollows blocks into. See [ScathaBlocks] for which blocks land where.
 */
object ScathaClass {
    const val UNKNOWN = BlockGrid.UNKNOWN

    /** Air and anything a player walks through. */
    const val OPEN = 1

    /** Hard Stone: instant to mine with a scatha setup, and the only block that can spawn a worm. */
    const val HARD_STONE = 2

    const val TOPAZ = 3
    const val RUBY = 4

    /** Any other gemstone. Rare this deep, and just as slow. */
    const val GEMSTONE = 5

    /** Something else that can be mined but spawns nothing — ores and the like. */
    const val OTHER_MINEABLE = 6

    /** Bedrock, structures, barriers: a tunnel goes around it, never through it. */
    const val BLOCKED = 7

    /** Lava or water. A tunnel that opens onto it floods or burns. */
    const val LIQUID = 8

    fun isGem(c: Int): Boolean = c == TOPAZ || c == RUBY || c == GEMSTONE

    fun isMineable(c: Int): Boolean = c == HARD_STONE || isGem(c) || c == OTHER_MINEABLE

    /** A block a player can stand on. */
    fun isFloor(c: Int): Boolean = c != UNKNOWN && c != OPEN && c != LIQUID
}

/** A horizontal step: one of the four ways a tunnel can run. */
enum class Heading(val dx: Int, val dz: Int) {
    EAST(1, 0),
    WEST(-1, 0),
    SOUTH(0, 1),
    NORTH(0, -1);

    val isXAxis: Boolean get() = dx != 0

    /** The two headings at right angles to this one. */
    fun perpendicular(): Array<Heading> = if (isXAxis) arrayOf(SOUTH, NORTH) else arrayOf(EAST, WEST)

    companion object {
        /** The heading nearest a yaw in degrees, Minecraft's convention: 0 faces south, 90 west. */
        fun ofYaw(yaw: Float): Heading {
            val turned = Math.floorMod(Math.round(yaw / 90f), 4)
            return when (turned) {
                0 -> SOUTH
                1 -> WEST
                2 -> NORTH
                else -> EAST
            }
        }
    }
}

/** Which ways a suggested tunnel may run. */
enum class TunnelAxis(val headings: List<Heading>) {
    X(listOf(Heading.EAST, Heading.WEST)),
    Z(listOf(Heading.SOUTH, Heading.NORTH)),
    BOTH(Heading.entries.toList()),
}

/**
 * A suggested tunnel: walk to [entryX], [y], [entryZ] through open space, dig [connector] blocks sideways
 * along [connectorHeading], then dig [length] blocks along [heading] — every one of them a 1×2 cut at feet
 * height [y] and the block above.
 *
 * @property walk how many steps the walk to the entry takes, through the open cave and tunnels already there.
 * @property gems every gemstone on the way (connector and tunnel, feet and head), as packed positions —
 *   see [TunnelSearch.pack].
 * @property hardStone how many Hard Stone blocks the dig breaks — the ones that can spawn a worm.
 * @property cost how long the whole thing takes, walk and dig, in units of one Hard Stone block.
 */
data class Tunnel(
    val entryX: Int,
    val y: Int,
    val entryZ: Int,
    val connectorHeading: Heading?,
    val connector: Int,
    val heading: Heading,
    val length: Int,
    val walk: Int,
    val gems: LongArray,
    val hardStone: Int,
    val cost: Double,
) {
    /** The open block the dig starts from: the entry, or the end of the connector. */
    val originX: Int get() = entryX + (connectorHeading?.dx ?: 0) * connector
    val originZ: Int get() = entryZ + (connectorHeading?.dz ?: 0) * connector

    /** First and last block of the tunnel proper. */
    val startX: Int get() = originX + heading.dx
    val startZ: Int get() = originZ + heading.dz
    val endX: Int get() = originX + heading.dx * length
    val endZ: Int get() = originZ + heading.dz * length

    /** Hard Stone broken per unit of time spent — what a scatha miner is actually trying to raise. */
    val efficiency: Double get() = if (cost <= 0.0) 0.0 else hardStone / cost

    /** Whether x, y-or-y+1, z is one of the blocks this tunnel (connector included) cuts. */
    fun cuts(x: Int, blockY: Int, z: Int): Boolean {
        if (blockY != y && blockY != y + 1) return false
        connectorHeading?.let { c ->
            for (i in 1..connector) if (x == entryX + c.dx * i && z == entryZ + c.dz * i) return true
        }
        return alongTunnel(x, z) in 1..length
    }

    /** How far along the tunnel proper x, z is (1 = first block), or -1 when it is not on the tunnel's line. */
    fun alongTunnel(x: Int, z: Int): Int {
        val ox = originX
        val oz = originZ
        return if (heading.isXAxis) {
            if (z != oz) -1 else (x - ox) * heading.dx
        } else {
            if (x != ox) -1 else (z - oz) * heading.dz
        }
    }

    /** Whether this tunnel's cut comes within [margin] blocks of [other]'s. Used to keep suggestions apart. */
    fun near(other: Tunnel, margin: Int): Boolean {
        if (kotlin.math.abs(y - other.y) > margin + 1) return false
        val a = bounds()
        val b = other.bounds()
        return a[0] - margin <= b[2] && b[0] - margin <= a[2] && a[1] - margin <= b[3] && b[1] - margin <= a[3]
    }

    /** minX, minZ, maxX, maxZ of the cut, connector included. */
    fun bounds(): IntArray {
        val xs = intArrayOf(originX, endX, entryX + (connectorHeading?.dx ?: 0))
        val zs = intArrayOf(originZ, endZ, entryZ + (connectorHeading?.dz ?: 0))
        return intArrayOf(xs.min(), zs.min(), xs.max(), zs.max())
    }

    override fun equals(other: Any?): Boolean = other is Tunnel && other.entryX == entryX && other.y == y &&
        other.entryZ == entryZ && other.connectorHeading == connectorHeading && other.connector == connector &&
        other.heading == heading && other.length == length

    override fun hashCode(): Int {
        var h = entryX
        h = 31 * h + y
        h = 31 * h + entryZ
        h = 31 * h + (connectorHeading?.ordinal ?: -1)
        h = 31 * h + connector
        h = 31 * h + heading.ordinal
        return 31 * h + length
    }
}

/**
 * Finds fresh Hard Stone to tunnel through, as close as possible and with as few gemstones in the way as possible.
 *
 * ### What a good scatha tunnel is
 *
 * Worms spawn from breaking Hard Stone inside a tunnel at least two blocks tall. Gemstones in the way are the
 * problem this solves: a topaz or ruby block takes many times longer to break than Hard Stone, spawns nothing, and
 * stalls the whole run. So a tunnel here is a straight 1×2 cut of [Params.length] blocks that
 *
 *  - is fresh: every block of it is mineable and none is open — no crossing someone else's tunnel;
 *  - is closed in: no open space on its sides or above it, so it stays a tunnel, and no lava or water next to it;
 *  - has a floor to walk on, and stays inside the height band the player chose;
 *  - has no more than [Params.maxGems] gemstones in it.
 *
 * ### How it is found
 *
 * First a walk outward from the player through open space — the cave and every tunnel already dug — which gives
 * how far away each open block is ([Params.radius] at most, [Params.maxNodes] blocks at most). Then every open
 * block is tried as an entry: a tunnel starting right from it, or after a sideways connector of up to
 * [Params.maxConnector] blocks, which is how a miner turns at the end of one tunnel to dig the next one alongside.
 * Each candidate is costed as walk + dig ([Params.walkCost] a step, [Params.gemCost] a gemstone), and ranked by
 * how much Hard Stone it breaks per unit of that cost.
 *
 * Most entries fail on their first block — the inside of a tunnel opens onto more tunnel — so the search is far
 * cheaper than the number of candidates suggests. It still runs off the client thread; see [ScathaPlanner].
 *
 * Pure Kotlin against a [BlockGrid], so it is unit tested on grids built by hand.
 */
class TunnelSearch(private val grid: BlockGrid, private val params: Params) {

    data class Params(
        val headings: List<Heading>,
        val length: Int,
        val maxGems: Int,
        val minY: Int,
        val maxY: Int,
        val radius: Int,
        val maxConnector: Int = 3,
        val maxNodes: Int = 40_000,
        val walkCost: Double = 0.25,
        val gemCost: Double = 8.0,
        val otherCost: Double = 3.0,
        /** How many suggestions to return, kept at least [spacing] blocks apart. */
        val results: Int = 3,
        val spacing: Int = 2,
    )

    /** Packed open blocks reached so far → steps to reach them. */
    private val reached = HashMap<Long, Int>()

    /**
     * The best tunnels reachable from a player standing at [x], [y], [z], best first, none of them [near] anything
     * in [avoid]. Empty when nothing qualifies — the cache may simply not know the area yet.
     */
    fun find(x: Int, y: Int, z: Int, avoid: List<Tunnel> = emptyList()): List<Tunnel> {
        val start = standingCell(x, y, z) ?: return emptyList()
        walk(start, x, z)

        val best = ArrayList<Tunnel>()
        for ((cell, steps) in reached) {
            val ex = unpackX(cell)
            val ey = unpackY(cell)
            val ez = unpackZ(cell)
            if (ey < params.minY || ey + 1 > params.maxY) continue
            for (heading in params.headings) {
                tryEntry(ex, ey, ez, steps, heading, null, 0)?.let { offer(best, it, avoid) }
                for (side in heading.perpendicular()) {
                    for (k in 1..params.maxConnector) {
                        // A connector stops at the first block it cannot cut, so a longer one cannot work either.
                        if (!connectorCell(ex + side.dx * k, ey, ez + side.dz * k)) break
                        tryEntry(ex, ey, ez, steps, heading, side, k)?.let { offer(best, it, avoid) }
                    }
                }
            }
        }
        best.sortByDescending { it.efficiency }
        return pickApart(best, avoid)
    }

    /** Re-costs one tunnel against the grid as it is now, or null when it no longer qualifies. */
    fun recheck(tunnel: Tunnel): Tunnel? =
        tryEntry(tunnel.entryX, tunnel.y, tunnel.entryZ, tunnel.walk, tunnel.heading, tunnel.connectorHeading, tunnel.connector)

    // ---- walking --------------------------------------------------------------------------------------------------

    /** The open 1×2 space the player occupies, looking a block up or down for a player mid-jump or on a slab. */
    private fun standingCell(x: Int, y: Int, z: Int): Long? {
        for (dy in intArrayOf(0, 1, -1)) if (standable(x, y + dy, z)) return pack(x, y + dy, z)
        return null
    }

    /** Room for a player: two open blocks. Gravity is ignored — a cave's drops and climbs are walkable enough. */
    private fun standable(x: Int, y: Int, z: Int): Boolean =
        grid.classAt(x, y, z) == ScathaClass.OPEN && grid.classAt(x, y + 1, z) == ScathaClass.OPEN

    private fun walk(start: Long, px: Int, pz: Int) {
        reached.clear()
        val queue = ArrayDeque<Long>()
        reached[start] = 0
        queue.add(start)
        while (queue.isNotEmpty() && reached.size < params.maxNodes) {
            val cell = queue.removeFirst()
            val steps = reached.getValue(cell)
            val x = unpackX(cell)
            val y = unpackY(cell)
            val z = unpackZ(cell)
            for (h in Heading.entries) {
                val nx = x + h.dx
                val nz = z + h.dz
                if (kotlin.math.abs(nx - px) > params.radius || kotlin.math.abs(nz - pz) > params.radius) continue
                for (dy in intArrayOf(0, 1, -1)) {
                    if (!standable(nx, y + dy, nz)) continue
                    val next = pack(nx, y + dy, nz)
                    if (reached.putIfAbsent(next, steps + 1) == null) queue.add(next)
                    break
                }
            }
        }
    }

    // ---- candidates -----------------------------------------------------------------------------------------------

    /** Whether a connector may cut through x, y, z: both blocks mineable, and no liquid on top. */
    private fun connectorCell(x: Int, y: Int, z: Int): Boolean =
        ScathaClass.isMineable(grid.classAt(x, y, z)) && ScathaClass.isMineable(grid.classAt(x, y + 1, z)) &&
            grid.classAt(x, y + 2, z) != ScathaClass.LIQUID

    private fun tryEntry(ex: Int, y: Int, ez: Int, walk: Int, heading: Heading, side: Heading?, connector: Int): Tunnel? {
        val gems = ArrayList<Long>()
        var cost = walk * params.walkCost
        var hardStone = 0

        // The connector: already checked mineable, so only costed here.
        if (side != null) {
            for (i in 1..connector) {
                val cx = ex + side.dx * i
                val cz = ez + side.dz * i
                for (dy in 0..1) {
                    val c = grid.classAt(cx, y + dy, cz)
                    cost += costOf(c)
                    if (c == ScathaClass.HARD_STONE) hardStone++
                    if (ScathaClass.isGem(c)) gems += pack(cx, y + dy, cz)
                }
            }
        }

        val ox = ex + (side?.dx ?: 0) * connector
        val oz = ez + (side?.dz ?: 0) * connector
        val sides = heading.perpendicular()
        for (j in 1..params.length) {
            val x = ox + heading.dx * j
            val z = oz + heading.dz * j
            for (dy in 0..1) {
                val c = grid.classAt(x, y + dy, z)
                if (!ScathaClass.isMineable(c)) return null
                cost += costOf(c)
                if (c == ScathaClass.HARD_STONE) hardStone++
                if (ScathaClass.isGem(c)) {
                    gems += pack(x, y + dy, z)
                    if (gems.size > params.maxGems) return null
                }
                // Closed in: the walls either side stay walls. This is also what keeps a new tunnel from running
                // right beside the one the player just finished — a connector of two or more puts a wall between.
                for (s in sides) {
                    val w = grid.classAt(x + s.dx, y + dy, z + s.dz)
                    if (w == ScathaClass.OPEN || w == ScathaClass.LIQUID || w == ScathaClass.UNKNOWN) return null
                }
            }
            if (!ScathaClass.isFloor(grid.classAt(x, y - 1, z))) return null
            val ceiling = grid.classAt(x, y + 2, z)
            if (ceiling == ScathaClass.OPEN || ceiling == ScathaClass.LIQUID) return null
        }
        // Nothing nasty waiting at the far end.
        val fx = ox + heading.dx * (params.length + 1)
        val fz = oz + heading.dz * (params.length + 1)
        if (grid.classAt(fx, y, fz) == ScathaClass.LIQUID || grid.classAt(fx, y + 1, fz) == ScathaClass.LIQUID) return null

        return Tunnel(ex, y, ez, side, connector, heading, params.length, walk, gems.toLongArray(), hardStone, cost)
    }

    private fun costOf(c: Int): Double = when {
        c == ScathaClass.HARD_STONE -> 1.0
        ScathaClass.isGem(c) -> params.gemCost
        else -> params.otherCost
    }

    // ---- ranking --------------------------------------------------------------------------------------------------

    /**
     * Keeps [best] to a short list while candidates stream in, so a cave with thousands of entries does not hold
     * thousands of tunnels. Generous — [pickApart] needs spares, since the top few are often neighbours.
     */
    private fun offer(best: ArrayList<Tunnel>, tunnel: Tunnel, avoid: List<Tunnel>) {
        if (avoid.any { tunnel.near(it, params.spacing) }) return
        val keep = params.results * KEEP_FACTOR
        if (best.size < keep) {
            best += tunnel
            return
        }
        var worst = 0
        for (i in 1 until best.size) if (best[i].efficiency < best[worst].efficiency) worst = i
        if (tunnel.efficiency > best[worst].efficiency) best[worst] = tunnel
    }

    /** The best few, skipping any that run alongside one already picked — two neighbours are one suggestion. */
    private fun pickApart(sorted: List<Tunnel>, avoid: List<Tunnel>): List<Tunnel> {
        val picked = ArrayList<Tunnel>()
        for (t in sorted) {
            if (picked.size == params.results) break
            if (picked.any { t.near(it, params.spacing) } || avoid.any { t.near(it, params.spacing) }) continue
            picked += t
        }
        return picked
    }

    companion object {
        private const val KEEP_FACTOR = 40

        /** x and z in 26 bits each, y in 12: the same layout as Minecraft's `BlockPos.asLong`. */
        fun pack(x: Int, y: Int, z: Int): Long =
            ((x.toLong() and 0x3FFFFFF) shl 38) or ((z.toLong() and 0x3FFFFFF) shl 12) or (y.toLong() and 0xFFF)

        fun unpackX(p: Long): Int = (p shr 38).toInt()
        fun unpackY(p: Long): Int = ((p shl 52) shr 52).toInt()
        fun unpackZ(p: Long): Int = ((p shl 26) shr 38).toInt()
    }
}
