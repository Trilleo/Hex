package net.trilleo.puzzle.water

import java.util.*

/**
 * Finds a way to open the doors that are still shut, from any state the board can be in.
 *
 * This is what a correction is made of, and it is built so that **no step can come too late**. A board whose water
 * has come to rest stays exactly as it is until a lever is flipped, so if every lever is flipped only at rest, the
 * outcome of each one is certain however slow the player, the network or the server is. That turns the puzzle from a
 * matter of timing into a map: every resting board is a place, every lever a road to another one, and each road
 * toggles the doors whose outlets went from dry to wet along the way. The answer is the shortest route to a place
 * where nothing is shut.
 *
 * On all four of Hypixel's boards such a route exists from every lever setting to every set of doors.
 *
 * The map is drawn as it is needed and kept for as long as the room is, since the same places come up again. Not
 * thread-safe.
 */
class WaterPlanner(private val layout: WaterLayout, private val turn: Int) {

    /**
     * One lever flipped on a resting board.
     *
     * @property to the resting board it leads to.
     * @property toggles doors that move on the way, as [WaterDoor] bits.
     * @property wait ticks until the water rests again.
     */
    class Move(val lever: Int, val to: Int, val toggles: Int, val wait: Int) {
        /** Extra cost for a move that has not done what it should have. */
        var penalty = 0

        /** Whether it has been checked against water that does not keep to the schedule. */
        var checked = false
    }

    /** The levers to flip in order, waiting for the water to rest before each, and what that costs in ticks. */
    class Route(val moves: List<Move>, val cost: Int)

    private val places = ArrayList<WaterSim>()
    private val roads = ArrayList<Array<Move?>?>()
    private val ids = HashMap<String, Int>()
    private val routes = HashMap<Long, Route?>()

    /** The number of the resting board [sim] is on. */
    fun place(sim: WaterSim): Int {
        val key = StringBuilder(WaterLayout.SIZE + 2)
        key.append(if (sim.tapOpen) 'o' else 's').append(sim.mask.toChar())
        for (c in 0 until WaterLayout.SIZE) key.append((sim.view(c) + VIEW_OFFSET).toChar())
        return ids.getOrPut(key.toString()) {
            places += sim.copy().also { it.random = null }
            roads += null
            places.size - 1
        }
    }

    fun move(from: Int, lever: Int): Move? = moves(from)[lever]

    /** Marks a move that turned out differently in the world, so that routes prefer another way round. */
    fun blame(from: Int, lever: Int) {
        val move = move(from, lever) ?: return
        move.penalty += BLAME_COST
        routes.clear()
    }

    /** The best route from [place] with the doors in [closed] shut, or null when there is none. */
    fun route(place: Int, closed: Int): Route? = routes.getOrPut(place.toLong() shl 8 or closed.toLong()) {
        var found = search(place, closed)
        // A move is only checked once a route wants it, since checking costs several times what finding it did.
        while (found != null) {
            var at = place
            var changed = false
            for (move in found.moves) {
                if (!move.checked) changed = check(at, move) || changed
                at = move.to
            }
            if (!changed) break
            found = search(place, closed)
        }
        found
    }

    private fun search(place: Int, closed: Int): Route? {
        val cost = HashMap<Int, Int>()
        val from = HashMap<Int, Pair<Int, Move>>()
        val queue = PriorityQueue<IntArray>(compareBy { it[0] })
        val start = place * DOOR_SETS + closed
        cost[start] = 0
        queue += intArrayOf(0, start)
        while (queue.isNotEmpty()) {
            val (spent, state) = queue.poll()
            if (cost.getValue(state) < spent) continue
            if (state % DOOR_SETS == 0) {
                val moves = ArrayList<Move>()
                var at = state
                while (true) {
                    val (previous, move) = from[at] ?: break
                    moves += move
                    at = previous
                }
                return Route(moves.asReversed(), spent)
            }
            for (move in moves(state / DOOR_SETS)) {
                if (move == null) continue
                val next = move.to * DOOR_SETS + ((state % DOOR_SETS) xor move.toggles)
                val total = spent + CLICK_COST + move.wait + move.penalty
                if (total < (cost[next] ?: Int.MAX_VALUE)) {
                    cost[next] = total
                    from[next] = state to move
                    queue += intArrayOf(total, next)
                }
            }
        }
        return null
    }

    private fun moves(place: Int): Array<Move?> = roads[place] ?: arrayOfNulls<Move>(WaterLever.entries.size).also {
        roads[place] = it
        for (lever in WaterLever.entries) {
            if (lever != WaterLever.WATER && layout.usedLevers and lever.bit == 0) continue
            it[lever.ordinal] = run(places[place].copy(), lever.ordinal)
        }
    }

    private fun run(sim: WaterSim, lever: Int): Move? {
        val before = sim.toggled
        sim.step(1 shl lever)
        val wait = sim.settle() + 1
        if (!sim.settled) return null
        val dryFlip = sim.dry && wait <= WaterSim.LAND_DELAY + 1
        return Move(lever, place(sim), sim.toggled xor before, if (dryFlip) 0 else wait)
    }

    /** Runs [move] under stray ticks. Returns whether that made it cost more. */
    private fun check(from: Int, move: Move): Boolean {
        move.checked = true
        if (move.wait == 0) return false
        var wrong = 0
        val seeds = SplittableRandom(CHECK_SEED)
        repeat(CHECKS) {
            val sim = places[from].copy().also { it.random = seeds.split() }
            val before = sim.toggled
            sim.step(1 shl move.lever)
            sim.settle()
            if (sim.toggled xor before != move.toggles || place(sim) != move.to) wrong++
        }
        move.penalty += wrong * WRONG_COST
        return wrong > 0
    }

    companion object {
        /** Ticks to walk to a lever and click it. */
        const val CLICK_COST = 14

        private const val DOOR_SETS = 32
        private const val VIEW_OFFSET = 2
        private const val CHECKS = 8
        private const val CHECK_SEED = 7L
        private const val WRONG_COST = 40
        private const val BLAME_COST = 300
    }
}
