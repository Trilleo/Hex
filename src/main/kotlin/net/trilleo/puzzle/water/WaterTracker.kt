package net.trilleo.puzzle.water

import net.trilleo.puzzle.water.WaterLayout.Companion.OUTLETS
import net.trilleo.puzzle.water.WaterLayout.Companion.SIZE
import net.trilleo.puzzle.water.WaterLayout.Companion.SOURCE
import net.trilleo.puzzle.water.WaterSim.Companion.AIR
import net.trilleo.puzzle.water.WaterSim.Companion.NEVER
import net.trilleo.puzzle.water.WaterSim.Companion.SOLID

/**
 * What the room looked like at one moment.
 *
 * @property time the server tick it was seen at.
 * @property cells every cell of the board, as [WaterSim.view] numbers them.
 * @property closed the doors that are shut, as [WaterDoor] bits.
 */
class WaterReading(val time: Int, val cells: IntArray, val closed: Int) {
    /** The tap is a plug at the top of the shaft: it is open when the plug is not there. */
    val tapOpen: Boolean get() = cells[SOURCE] != SOLID
}

/**
 * Follows the board from one [WaterReading] to the next, and turns what is seen into a [WaterSim] that can be run
 * forward.
 *
 * A picture of the water does not say everything: not which cells are about to act, nor in which order, and both can
 * decide whether a door gets wet. So a simulation is kept running beside the real board. While the two look alike it
 * knows what the picture does not. When they part, for a stray random tick or a packet out of step, the smallest
 * explanation that makes them agree again is looked for, and failing that the simulation is rebuilt from *when* each
 * cell was last seen to change.
 *
 * Nothing here is assumed. Which levers are flipped, whether the tap is open and which doors are shut are all read
 * from the blocks, so a click that never reached the server, or one a teammate made, is seen for what it is.
 */
class WaterTracker(private val layout: WaterLayout, private val turn: Int) {
    var now: Int = 0
        private set

    /** When the first reading came in. */
    private var since: Int = NEVER

    /** When any cell of the board last changed. */
    var lastChange: Int = NEVER
        private set

    var tapOpen: Boolean = false
        private set

    private var cells = IntArray(SIZE) { SOLID }
    private val disturbedAt = IntArray(SIZE) { NEVER }
    private val slotAt = IntArray(SIZE) { -1 }.also { at -> layout.slotCell.forEachIndexed { k, c -> at[c] = k } }
    private val landing = IntArray(layout.slotCell.size) { NEVER }
    private var tapAt = NEVER

    /** The simulation kept beside the board. Behind [now] while [mask] is null. */
    private var beside: WaterSim? = null

    private var seenClosed = 0
    private val wetAt = IntArray(OUTLETS.size) { NEVER }
    private val movedAt = IntArray(OUTLETS.size) { NEVER }

    /** Ticks the board has been watched for. Water already moving cannot be told from still water at first. */
    val watched: Int get() = if (since == NEVER) 0 else now - since

    fun accept(reading: WaterReading) {
        val first = since == NEVER
        now = reading.time
        if (first) {
            since = now
            seenClosed = reading.closed
        } else {
            for (c in 0 until SIZE) if (cells[c] != reading.cells[c]) changed(c, cells[c], reading.cells[c])
            for (i in OUTLETS.indices) {
                if (cells[OUTLETS[i]] < 0 && reading.cells[OUTLETS[i]] >= 0) wetAt[i] = now
                if ((seenClosed xor reading.closed) and (1 shl i) != 0) movedAt[i] = now
            }
            seenClosed = reading.closed
        }
        cells = reading.cells
        tapOpen = reading.tapOpen
        for (k in landing.indices) if (landing[k] != NEVER && landing[k] <= now) landing[k] = NEVER
        if (tapAt != NEVER && (!tapOpen || cells[SOURCE] >= 0)) tapAt = NEVER
        keepUp()
    }

    /** Brings the simulation beside the board up to [now], and in line with what is there. */
    private fun keepUp() {
        val mask = mask ?: return
        val old = beside
        if (old == null || now - old.time !in 0..LONGEST_GAP) {
            beside = rebuilt(mask, null)
            return
        }
        var flips = mask xor old.mask
        if (tapOpen != old.tapOpen) flips = flips or WaterLever.WATER.bit

        val ticks = now - old.time
        val next = after(old, ticks, flips)
        beside = next.takeIf { it.looksLike(cells) }
            ?: explained(old, ticks, flips)?.copy(now)
            ?: rebuilt(mask, next)
    }

    /** [old] some [ticks] later, with [flips] made in the tick [flipAt] of them. */
    private fun after(old: WaterSim, ticks: Int, flips: Int, flipAt: Int = ticks, stray: Int = -1): WaterSim {
        val sim = old.copy()
        for (tick in 1..ticks) sim.step(if (tick == flipAt) flips else 0, if (tick == ticks) stray else -1)
        return sim
    }

    /** What else could have led to what is seen: a flip a little sooner, a clock out by one, or a stray random tick. */
    private fun explained(old: WaterSim, ticks: Int, flips: Int): WaterSim? {
        if (flips != 0) for (flipAt in ticks - 1 downTo 1) {
            after(old, ticks, flips, flipAt).takeIf { it.looksLike(cells) }?.let { return it }
        }
        for (count in intArrayOf(ticks - 1, ticks + 1)) {
            if (count < 0 || count == 0 && flips != 0) continue
            after(old, count, flips).takeIf { it.looksLike(cells) }?.let { return it }
        }
        if (ticks == 0) return null
        for (stray in after(old, ticks - 1, 0).moving()) {
            after(old, ticks, flips, stray = stray).takeIf { it.looksLike(cells) }?.let { return it }
        }
        return null
    }

    private fun rebuilt(mask: Int, like: WaterSim?): WaterSim = WaterSim.observed(
        layout, turn, now, mask, tapOpen, closed, cells, disturbedAt, landing,
        if (tapOpen && cells[SOURCE] == AIR) maxOf(tapAt, now + 1) else NEVER, like,
    )

    private fun changed(c: Int, old: Int, new: Int) {
        lastChange = now
        disturbedAt[c] = now
        if (c == SOURCE) {
            tapAt = if (old == SOLID && new == AIR) now + WaterSim.TAP_DELAY else NEVER
            return
        }
        val k = slotAt[c]
        if (k < 0) return
        landing[k] = NEVER
        if (new == SOLID) {
            landing[k] = now + WaterSim.LAND_DELAY
            // Water around a block pushed into empty space only notices once it has arrived.
            if (old == AIR) disturbedAt[c] = landing[k]
        }
    }

    /**
     * The block levers that are flipped away from the layout's rest state, or null while one lever's blocks do not
     * agree with each other, which means only half of its change has reached the client.
     */
    val mask: Int?
        get() {
            var flipped = 0
            var resting = 0
            for (k in layout.slotCell.indices) {
                val bit = 1 shl layout.slotLever[k]
                if ((cells[layout.slotCell[k]] == SOLID) != layout.slotOut[k]) flipped = flipped or bit
                else resting = resting or bit
            }
            return if (flipped and resting == 0) flipped else null
        }

    /** Whether the walls are still where the layout says. */
    val sameWalls: Boolean
        get() = (0 until SIZE).all { c -> !layout.open[c] || cells[c] != SOLID }

    /**
     * The doors to count as shut: what is standing there, corrected for a door that is about to move.
     *
     * The game moves a door a moment after the water reaches its outlet, so a door whose outlet has just gone wet
     * counts as moved already. If it still has not after [DOOR_GRACE] ticks it is not going to, and the block that
     * is really there wins. That case is exactly the one that leaves a puzzle unsolved after a perfect run.
     */
    val closed: Int
        get() {
            var result = seenClosed
            for (i in wetAt.indices) {
                if (wetAt[i] == NEVER || now - wetAt[i] >= DOOR_GRACE) continue
                if (movedAt[i] == NEVER || movedAt[i] < wetAt[i] - DOOR_EARLY) result = result xor (1 shl i)
            }
            return result
        }

    /** The doors that are standing shut right now, whatever is on its way. */
    val shutNow: Int get() = seenClosed

    /** The board as it is, ready to run forward. [mask] must not be null. */
    fun sim(): WaterSim = (beside?.takeIf { it.time == now } ?: rebuilt(mask ?: 0, null)).copy().also { it.closed = closed }

    companion object {
        /** How long after its outlet went wet a door may still move. */
        const val DOOR_GRACE = 25

        /** The door's packet may arrive a little before the water's. */
        private const val DOOR_EARLY = 4

        /** Ticks between two readings beyond which it is not worth working out what happened in between. */
        private const val LONGEST_GAP = 40
    }
}
