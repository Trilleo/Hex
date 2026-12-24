package net.trilleo.puzzle.water

import java.util.*
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * The search that produced the plans in [WaterBoards]. Not a test and never part of the mod: run [main] from the IDE
 * when a board changes, and paste what it prints.
 *
 * Simulated annealing over "levers to set first, then up to seven timed flips". What makes the plans hold up is the
 * cost: besides the time to the last door, it counts how often a plan *fails* when it is played the way it would be
 * in a real run, with clicks off by a few ticks, blocks that move late, and water that runs ahead of schedule.
 */
object WaterPlanSearch {
    private class Draft(val before: Int, val times: IntArray, val levers: IntArray) {
        override fun toString(): String {
            val first = WaterLever.BLOCKS.filter { before and it.bit != 0 }.joinToString("") { it.symbol.toString() }
            val timed = times.indices.map { " ${WaterLever.entries[levers[it]].symbol}@${times[it]}" }
            return first.ifEmpty { "-" } + timed.joinToString("")
        }
    }

    /** The least time between two clicks: a moment to aim, and more when the levers are across the room. */
    private val gaps = Array(WaterLever.entries.size) { a ->
        IntArray(WaterLever.entries.size) { b ->
            val (from, to) = WaterLever.entries[a] to WaterLever.entries[b]
            val distance = hypot((from.x - to.x).toDouble(), (from.z - to.z).toDouble())
            if (a == b) 12 else (10 + 2 * max(0.0, distance - 7)).roundToInt()
        }
    }

    private fun play(layout: WaterLayout, closed: Int, draft: Draft, turn: Int, offset: Int, random: SplittableRandom?): WaterSim {
        val sim = WaterSim.dry(layout, draft.before, closed, turn)
        sim.random = random
        sim.step(WaterLever.WATER.bit)
        val flips = HashMap<Int, Int>()
        for (i in draft.times.indices) {
            val click = if (random == null) 0 else (random.nextGaussian() * 3 + 1.5).roundToInt()
            flips.merge(sim.time + max(1, draft.times[i] + offset + click), 1 shl draft.levers[i], Int::xor)
        }
        while (flips.isNotEmpty()) sim.step(flips.remove(sim.time + 1) ?: 0)
        sim.settle()
        return sim
    }

    private fun rushed(draft: Draft): Int {
        var missing = 0
        var last = WaterLever.WATER.ordinal
        var at = 0
        for (i in draft.times.indices) {
            missing += max(0, at + gaps[last][draft.levers[i]] - draft.times[i])
            last = draft.levers[i]
            at = draft.times[i]
        }
        return missing
    }

    private fun cost(layout: WaterLayout, closed: Int, draft: Draft, runs: Int, bound: Double): Double {
        val clean = play(layout, closed, draft, 0, 0, null)
        val rushed = rushed(draft)
        if (clean.closed != 0) return 4000.0 + 400 * Integer.bitCount(clean.closed) + 20 * rushed + 5 * draft.times.size
        var cost = clean.lastToggle + 30.0 * rushed + 10.0 * draft.times.size + 3.0 * Integer.bitCount(draft.before)
        for (offset in intArrayOf(-5, 5, 9)) if (play(layout, closed, draft, 0, offset, null).closed != 0) cost += 60
        val seeds = SplittableRandom(1)
        for (run in 0 until runs) {
            if (cost > bound) return cost
            val random = seeds.split()
            if (play(layout, closed, draft, run % 4, random.nextInt(-4, 5), random).closed != 0) cost += 900.0 / runs
        }
        return cost
    }

    private fun mutate(draft: Draft, random: SplittableRandom, usable: List<Int>): Draft {
        val steps = draft.times.indices.map { intArrayOf(draft.times[it], draft.levers[it]) }.toMutableList()
        var before = draft.before
        fun lever() = usable[random.nextInt(usable.size)]
        fun step() = steps[random.nextInt(steps.size)]
        when (random.nextInt(14)) {
            0, 1 -> before = before xor (1 shl lever())
            2, 3 -> steps += intArrayOf(10 + random.nextInt(230), lever())
            4, 5 -> if (steps.isNotEmpty()) steps.removeAt(random.nextInt(steps.size))
            6 -> if (steps.isNotEmpty()) step()[1] = lever()
            7 -> lever().let {
                before = before xor (1 shl it)
                steps += intArrayOf(10 + random.nextInt(200), it)
            }

            8 -> if (steps.isNotEmpty()) {
                val from = step()[0]
                val shift = random.nextInt(-12, 13)
                for (step in steps) if (step[0] >= from) step[0] = max(8, step[0] + shift)
            }

            else -> if (steps.isNotEmpty()) step().let {
                it[0] = max(8, it[0] + if (random.nextInt(3) == 0) random.nextInt(-40, 41) else random.nextInt(-6, 7))
            }
        }
        steps.sortBy { it[0] }
        return Draft(before, steps.map { it[0] }.toIntArray(), steps.map { it[1] }.toIntArray())
    }

    private fun anneal(layout: WaterLayout, closed: Int, seed: Long, millis: Long): Pair<Draft, Double> {
        val random = SplittableRandom(seed)
        val usable = WaterLever.BLOCKS.filter { layout.usedLevers and it.bit != 0 }.map { it.ordinal }
        var current = Draft(0, IntArray(0), IntArray(0))
        var currentCost = cost(layout, closed, current, 8, Double.MAX_VALUE)
        var best = current to currentCost
        val start = System.nanoTime()
        while (true) {
            val progress = (System.nanoTime() - start) / 1e6 / millis
            if (progress >= 1) return best
            val heat = HOTTEST * (COLDEST / HOTTEST).pow(progress)
            val next = mutate(current, random, usable)
            if (next.times.size > 7) continue
            val limit = currentCost - heat * ln(random.nextDouble() + 1e-12)
            val nextCost = cost(layout, closed, next, if (progress < 0.5) 8 else 24, limit)
            if (nextCost > limit) continue
            current = next
            currentCost = nextCost
            if (nextCost < best.second) best = next to nextCost
        }
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val pool = Executors.newFixedThreadPool(max(1, Runtime.getRuntime().availableProcessors() - 2))
        for ((i, board) in WaterBoards.all.withIndex()) {
            println("board ${i + 1}")
            for (closed in board.doorSets) {
                val drafts = List(16) { k -> pool.submit(Callable { anneal(board.layout, closed, closed * 100L + k, 3000) }) }
                    .map { it.get() }.sortedBy { it.second }.take(12).map { it.first }
                val best = drafts.minBy { cost(board.layout, closed, it, 1500, Double.MAX_VALUE) }
                println(WaterDoor.entries.joinToString("") { if (closed and it.bit != 0) "x" else "-" } + " $best")
            }
        }
        pool.shutdown()
    }

    private const val HOTTEST = 120.0
    private const val COLDEST = 1.5
}
