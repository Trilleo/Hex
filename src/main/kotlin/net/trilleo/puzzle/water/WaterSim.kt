package net.trilleo.puzzle.water

import net.trilleo.puzzle.water.WaterLayout.Companion.OUTLETS
import net.trilleo.puzzle.water.WaterLayout.Companion.SIZE
import net.trilleo.puzzle.water.WaterLayout.Companion.SOURCE
import net.trilleo.puzzle.water.WaterLayout.Companion.WIDTH
import java.util.*

/**
 * Runs the water through a [WaterLayout] one game tick at a time, and keeps score of the doors.
 *
 * Hypixel's dungeons run on Minecraft 1.8's water, which is not today's: a cell of moving water acts once, 5 ticks
 * after something disturbs it, then goes still until a neighbour changes. This follows those rules on the board's
 * plane —
 *
 *  - water with open space below it falls, and only spreads sideways once it lands on something solid;
 *  - it spreads toward the nearest drop within 5 blocks, or both ways when there is none, or two equally near;
 *  - each step sideways is one level weaker, and it stops after 7;
 *  - a cell that loses what fed it dries out, but only on its own next turn, so a cut-off stream drains from the
 *    top down and **keeps arriving below for a while**.
 *
 * The last rule and the 5-tick turns are what make the puzzle a matter of timing, and why the cells carry *when
 * they next act* and not only how full they are.
 *
 * Each door toggles when its outlet goes from dry to wet. Water that stays there does nothing more.
 *
 * Pure logic over plain arrays: safe on any thread, one thread at a time.
 */
class WaterSim private constructor(
    val layout: WaterLayout,
    private val turn: Int,
    private val cells: IntArray,
    private val due: IntArray,
    private val queue: Array<IntArray>,
    private val queued: IntArray,
    private val landing: IntArray,
) {
    /** Game ticks run so far, from whatever the simulation started at. */
    var time: Int = 0
        private set

    /** Levers flipped away from the layout's rest state. Never includes the tap; see [tapOpen]. */
    var mask: Int = 0
        private set

    var tapOpen: Boolean = false
        private set

    /** Doors that are shut, as [WaterDoor] bits. */
    var closed: Int = 0

    /** Outlets with water in them, as [WaterDoor] bits. */
    var wet: Int = 0
        private set

    /** When a door last moved, or [NEVER]. */
    var lastToggle: Int = NEVER
        private set

    /** Every door that has moved an odd number of times since the simulation started. */
    var toggled: Int = 0
        private set

    /** Source of stray random ticks, or null for water that behaves exactly on schedule. */
    var random: SplittableRandom? = null

    private var pending = 0
    private var tapAt = NEVER
    private var dirty = false

    private val plus = turn == 2 || turn == 3
    private val notifyOrder: IntArray = when (turn) {
        0 -> intArrayOf(-1, 1, -WIDTH, WIDTH)
        1 -> intArrayOf(-WIDTH, WIDTH, -1, 1)
        2 -> intArrayOf(1, -1, -WIDTH, WIDTH)
        else -> intArrayOf(-WIDTH, WIDTH, 1, -1)
    }

    /** Whether nothing on the board will change any more until a lever is flipped. */
    val settled: Boolean get() = pending == 0 && tapAt == NEVER

    /** Whether there is no water anywhere on the board. */
    val dry: Boolean get() = cells.none { it >= 0 }

    /** Water level in [cell] as the game numbers it — 0 to 7 spreading, 8 and up falling — [AIR] or [SOLID]. */
    fun view(cell: Int): Int = cells[cell].let { if (it >= 0) it and LEVEL else it }

    /** Whether every cell looks the way [seen] has it. What cannot be seen, [seen] cannot tell. */
    fun looksLike(seen: IntArray): Boolean = cells.indices.all { view(it) == seen[it] }

    /** The cells that are about to act. */
    fun moving(): List<Int> = cells.indices.filter { cells[it] >= 0 && cells[it] and MOVING != 0 }

    /** The same board in the same state. With a [clock], the copy counts its time from there instead. */
    fun copy(clock: Int = time): WaterSim {
        val later = clock - time
        fun moved(at: Int): Int = if (at == NEVER) NEVER else at + later
        val other = WaterSim(
            layout, turn, cells.copyOf(), IntArray(SIZE) { moved(due[it]) },
            Array(BUCKETS) { queue[(it - later) and (BUCKETS - 1)].copyOf() },
            IntArray(BUCKETS) { queued[(it - later) and (BUCKETS - 1)] },
            IntArray(landing.size) { moved(landing[it]) },
        )
        other.time = clock
        other.mask = mask
        other.tapOpen = tapOpen
        other.closed = closed
        other.wet = wet
        other.lastToggle = moved(lastToggle)
        other.toggled = toggled
        other.pending = pending
        other.tapAt = moved(tapAt)
        other.dirty = dirty
        return other
    }

    /**
     * Advances one tick, then applies [flips] — a mask of [WaterLever] bits — the way the server does: levers are
     * handled after the world has had its turn. A cell given as [stray] acts this tick although it is not due.
     */
    fun step(flips: Int = 0, stray: Int = -1) {
        time++
        val bucket = time and (BUCKETS - 1)
        if (queued[bucket] != 0) runDue(bucket)
        random?.let(::strayTicks)
        if (stray >= 0 && cells[stray] >= 0 && cells[stray] and MOVING != 0) act(stray)
        if (tapAt == time) {
            tapAt = NEVER
            if (tapOpen) put(SOURCE, FALLING or MOVING, true)
        }
        if (dirty) {
            dirty = false
            readOutlets()
        }
        if (flips != 0) flip(flips)
        if (pending != 0) land()
    }

    /** Runs until [settled], or for [limit] ticks. Returns how many ticks that took. */
    fun settle(limit: Int = SETTLE_LIMIT): Int {
        val from = time
        while (!settled && time - from < limit) step()
        return time - from
    }

    private fun flip(flips: Int) {
        if (flips and WaterLever.WATER.bit != 0) {
            tapOpen = !tapOpen
            if (tapOpen) {
                tapAt = time + TAP_DELAY
            } else {
                tapAt = NEVER
                put(SOURCE, SOLID, true)
            }
        }
        val blocks = flips and layout.usedLevers
        if (blocks == 0) return
        mask = mask xor blocks
        for (k in layout.slotCell.indices) {
            if (blocks and (1 shl layout.slotLever[k]) != 0) move(k, layout.isOut(k, mask))
        }
    }

    /**
     * A piston drawing back leaves air at once. One pushing out destroys any water in the way at once too, but the
     * block only *arrives* two ticks later, and that is when the water around it notices.
     */
    private fun move(k: Int, out: Boolean) {
        val c = layout.slotCell[k]
        if (landing[k] != NEVER) {
            landing[k] = NEVER
            pending--
        }
        if (out) {
            if (cells[c] >= 0) put(c, AIR, true)
            cells[c] = SOLID
            dirty = true
            landing[k] = time + LAND_DELAY
            pending++
        } else {
            put(c, AIR, true)
        }
    }

    private fun land() {
        for (k in landing.indices) {
            if (landing[k] != time) continue
            landing[k] = NEVER
            pending--
            put(layout.slotCell[k], SOLID, true)
        }
    }

    private fun readOutlets() {
        var now = 0
        for (i in OUTLETS.indices) if (cells[OUTLETS[i]] >= 0) now = now or (1 shl i)
        val arrived = now and wet.inv()
        wet = now
        if (arrived == 0) return
        closed = closed xor arrived
        toggled = toggled xor arrived
        lastToggle = time
    }

    private fun put(c: Int, value: Int, notify: Boolean) {
        val wasMoving = cells[c] >= 0 && cells[c] and MOVING != 0
        cells[c] = value
        dirty = true
        if (value >= 0 && value and MOVING != 0 && !wasMoving) schedule(c)
        if (notify) disturb(c)
    }

    /** Still water beside a change starts moving again, and acts 5 ticks from now. */
    private fun disturb(c: Int) {
        for (d in notifyOrder) {
            val n = c + d
            if (n !in 0 until SIZE) continue
            val v = cells[n]
            if (v >= 0 && v and MOVING == 0) {
                cells[n] = v or MOVING
                schedule(n)
            }
        }
    }

    private fun schedule(c: Int, at: Int = time + TICK_RATE) {
        if (due[c] != NEVER) return
        due[c] = at
        val bucket = at and (BUCKETS - 1)
        if (queued[bucket] == queue[bucket].size) queue[bucket] = queue[bucket].copyOf(queue[bucket].size * 2)
        queue[bucket][queued[bucket]++] = c
        pending++
    }

    private fun runDue(bucket: Int) {
        // The bucket is taken whole: acting on one cell schedules others, always for a later tick.
        val count = queued[bucket]
        val list = queue[bucket]
        queued[bucket] = 0
        pending -= count
        for (i in 0 until count) due[list[i]] = NEVER
        for (i in 0 until count) {
            val v = cells[list[i]]
            if (v >= 0 && v and MOVING != 0) act(list[i])
        }
    }

    /**
     * Minecraft also ticks a few blocks at random every tick, and moving water that is picked acts early. It is rare
     * for any one block, but a flow is dozens of blocks for hundreds of ticks, so a real one usually runs a little
     * ahead of schedule somewhere. Plans are tested against this.
     */
    private fun strayTicks(random: SplittableRandom) {
        var c = gap(random)
        while (c < SIZE) {
            val v = cells[c]
            if (v >= 0 && v and MOVING != 0) act(c)
            c += 1 + gap(random)
        }
    }

    private fun gap(random: SplittableRandom): Int =
        (Math.log(1.0 - random.nextDouble()) / LOG_NO_STRAY).toInt().coerceAtMost(SIZE)

    private fun level(c: Int): Int = if (cells[c] >= 0) cells[c] and LEVEL else -1

    private fun act(c: Int) {
        var level = cells[c] and LEVEL
        if (level > 0) {
            val next = fedLevel(c)
            if (next == level) {
                cells[c] = level
            } else {
                level = next
                if (next < 0) {
                    put(c, AIR, true)
                    return
                }
                cells[c] = next or MOVING
                dirty = true
                schedule(c)
                disturb(c)
            }
        } else {
            cells[c] = level
        }

        val below = c - WIDTH
        if (cells[below] == AIR) {
            put(below, (if (level >= FALLING) level else level + FALLING) or MOVING, true)
        } else if (level == 0 || cells[below] == SOLID) {
            val spread = if (level >= FALLING) 1 else level + 1
            if (spread >= FALLING) return
            val ways = ways(c)
            if (plus) {
                if (ways and RIGHT != 0) enter(c + 1, spread)
                if (ways and LEFT != 0) enter(c - 1, spread)
            } else {
                if (ways and LEFT != 0) enter(c - 1, spread)
                if (ways and RIGHT != 0) enter(c + 1, spread)
            }
        }
    }

    /** The level [c] should have, going by what feeds it, or -1 when nothing does. */
    private fun fedLevel(c: Int): Int {
        // The shaft's top cell is fed by the reservoir behind the plug, which this grid does not hold.
        if (c == SOURCE) return FALLING
        val above = level(c + WIDTH)
        if (above >= 0) return if (above >= FALLING) above else above + FALLING
        val strongest = minOf(sideways(c - 1), sideways(c + 1))
        return if (strongest + 1 >= FALLING) -1 else strongest + 1
    }

    private fun sideways(c: Int): Int {
        val v = level(c)
        return if (v < 0) NOTHING else if (v >= FALLING) 0 else v
    }

    private fun enter(c: Int, level: Int) {
        if (cells[c] == AIR) put(c, level or MOVING, true)
    }

    /** Which sides [c] spreads to: toward the nearest drop, or both ways on a tie. */
    private fun ways(c: Int): Int {
        val left = distance(c, -1)
        val right = distance(c, 1)
        if (left == BLOCKED && right == BLOCKED) return 0
        return when {
            left < right -> LEFT
            right < left -> RIGHT
            else -> LEFT or RIGHT
        }
    }

    /** Steps from [c] to the first drop on the [side] it is asked about, [FAR] when there is none in reach. */
    private fun distance(c: Int, side: Int): Int {
        var at = c + side
        if (cells[at] == SOLID) return BLOCKED
        for (steps in 0..SEARCH) {
            if (cells[at - WIDTH] != SOLID) return steps
            at += side
            if (cells[at] == SOLID) return FAR
        }
        return FAR
    }

    companion object {
        const val AIR = -1
        const val SOLID = -2
        const val NEVER = Int.MIN_VALUE

        /** Ticks between water being disturbed and it acting. */
        const val TICK_RATE = 5

        /** Ticks between the tap opening and the first water being in the shaft: one turn of the reservoir. */
        const val TAP_DELAY = 5

        /** Longer than any flow or drain on any board takes, so a run past it means something never settles. */
        const val SETTLE_LIMIT = 1200

        /** Ticks a block pushed into the board takes to get there. */
        const val LAND_DELAY = 2

        private const val LEVEL = 15
        private const val MOVING = 16
        private const val FALLING = 8
        private const val BUCKETS = 8
        private const val SEARCH = 4
        private const val FAR = 1000
        private const val BLOCKED = 2000
        private const val NOTHING = 100
        private const val LEFT = 1
        private const val RIGHT = 2

        /** Three of a 16³ section's 4096 blocks are picked every tick. */
        private val LOG_NO_STRAY = Math.log(1.0 - 3.0 / 4096.0)

        /**
         * A dry board with the levers in [mask] flipped and the doors in [closed] shut.
         *
         * [turn] is how many quarter turns the room is rotated by. The game works through a block's neighbours in
         * compass order, so which side of the board goes first depends on which way the room faces.
         */
        fun dry(layout: WaterLayout, mask: Int, closed: Int, turn: Int = 0): WaterSim {
            val cells = IntArray(SIZE) { if (layout.open[it]) AIR else SOLID }
            for (k in layout.slotCell.indices) cells[layout.slotCell[k]] = if (layout.isOut(k, mask)) SOLID else AIR
            return WaterSim(
                layout, turn, cells, IntArray(SIZE) { NEVER },
                Array(BUCKETS) { IntArray(16) }, IntArray(BUCKETS), IntArray(layout.slotCell.size) { NEVER },
            ).also {
                it.mask = mask and layout.usedLevers
                it.closed = closed
            }
        }

        /**
         * A board as it was seen in the world at [now], ready to be run on from there.
         *
         * Only a cell's level can be seen, not whether it is about to act. That follows from when things last
         * changed: water acts 5 ticks after it, or anything beside it, was disturbed, so a cell with a change next
         * to it in the last 5 ticks is due and every other one is still.
         *
         * @param cells what is in each cell, as [view] reports it.
         * @param disturbedAt when each cell last disturbed its neighbours, or [NEVER].
         * @param landing when each block that is still being pushed out arrives, or [NEVER].
         * @param tapAt when the first water comes through an open tap, or [NEVER] if it has or the tap is shut.
         * @param like a simulation of the same moment that turned out not quite right. Which of two cells due in the
         *   same tick goes first cannot be seen either, and can decide where the water ends up, so it is taken from here.
         */
        fun observed(
            layout: WaterLayout,
            turn: Int,
            now: Int,
            mask: Int,
            tapOpen: Boolean,
            closed: Int,
            cells: IntArray,
            disturbedAt: IntArray,
            landing: IntArray,
            tapAt: Int,
            like: WaterSim? = null,
        ): WaterSim {
            val sim = WaterSim(
                layout, turn, cells.copyOf(), IntArray(SIZE) { NEVER },
                Array(BUCKETS) { IntArray(16) }, IntArray(BUCKETS), landing.copyOf(),
            )
            sim.time = now
            sim.mask = mask and layout.usedLevers
            sim.tapOpen = tapOpen
            sim.closed = closed
            sim.tapAt = tapAt
            sim.pending = landing.count { it != NEVER }
            for (i in OUTLETS.indices) if (cells[OUTLETS[i]] >= 0) sim.wet = sim.wet or (1 shl i)
            val at = IntArray(SIZE) { NEVER }
            for (c in WIDTH until SIZE - WIDTH) {
                if (cells[c] < 0) continue
                // Water that changed is due again from then on, whatever happened beside it before or since. Water
                // that did not is due from the first thing beside it that did.
                var first = disturbedAt[c].takeIf { it > now - TICK_RATE && it <= now } ?: NEVER
                if (first == NEVER) for (n in intArrayOf(c - 1, c + 1, c - WIDTH, c + WIDTH)) {
                    val then = disturbedAt[n]
                    if (then > now - TICK_RATE && then <= now && (first == NEVER || then < first)) first = then
                }
                if (first == NEVER) continue
                sim.cells[c] = cells[c] or MOVING
                at[c] = first + TICK_RATE
            }
            if (like != null) for (bucket in 0 until BUCKETS) for (i in 0 until like.queued[bucket]) {
                val c = like.queue[bucket][i]
                if (at[c] != NEVER && at[c] == like.due[c]) sim.schedule(c, at[c])
            }
            for (c in 0 until SIZE) if (at[c] != NEVER) sim.schedule(c, at[c])
            return sim
        }
    }
}
