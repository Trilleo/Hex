package net.trilleo.puzzle.water

import net.trilleo.puzzle.water.WaterGuide.Phase
import net.trilleo.puzzle.water.WaterSim.Companion.NEVER
import java.util.*
import kotlin.math.abs

/**
 * Takes the player through the puzzle, and does not stop until the doors are really open.
 *
 * Every other solver works through a list of clicks and is finished when the list is. This one is a loop: read the
 * board, work out from what is *there* how it will end, and give the next step only from that. The list is a means;
 * the doors are the goal.
 *
 * ### The standard solution
 *
 * On a known board with three doors shut and the water off, the [WaterPlan] for it is followed. Once the water is
 * running, every reading is run forward with the clicks still to come:
 *
 *  - it ends with every door open: carry on;
 *  - it does not, but it would with the next click a little earlier or later: move the countdown;
 *  - it does not whatever the timing: the standard solution has failed, seconds before the doors would show it.
 *
 * ### Corrections
 *
 * From then on the [WaterPlanner] decides, starting from the board as it is with whatever is still flowing. Its
 * steps have an earliest moment but no tight deadline: from rest there is none at all, and one given while the water
 * still moves works for well over a second and is worked out afresh on every change. If one still does not do what it
 * should have, the difference is seen when the water rests, the next correction starts from there, and the planner stops
 * trusting that move. After [PATIENCE] of those, or of moves that are seen going wrong on the way, it also stops saving
 * time and waits for the water to rest before every step.
 *
 * It keeps watching after the doors are open, too: if one shuts again, it carries on.
 *
 * Pure logic, driven by [WaterReading]s and clicks. Not thread-safe; [WaterRoom] keeps it on one thread.
 *
 * @param seen the board as read from the world.
 * @param timed follow the fast, timed plans. When false, the first solution is worked out like a correction.
 */
class WaterCoach(seen: WaterLayout, turn: Int, private val timed: Boolean) {
    private val board: WaterBoard? = WaterBoards.match(seen)
    private val layout: WaterLayout = board?.layout ?: seen
    private val tracker = WaterTracker(layout, turn)
    private val planner = WaterPlanner(layout, turn)
    private val latency = ClickLatency()

    /** Whether this is one of the boards with timed plans. */
    val known: Boolean get() = board != null

    private class Click(val lever: WaterLever, val time: Int)

    /** Clicks the player has made that the board has not reacted to yet. */
    private val pending = ArrayList<Click>()
    private var lost: WaterLever? = null
    private var lostAt = NEVER

    private var lastMask = 0
    private var lastTap = false

    /** When the tap was first seen opening. */
    private var since: Int? = null

    /**
     * Whether the board has stopped looking like the one this was made for, so that it has to be read again. A few
     * odd readings while blocks are moving are normal and do not count.
     */
    var stale: Boolean = false
        private set
    private var oddReadings = 0

    private var phase = Phase.READING
    private var corrections = 0
    private var done = 0
    private var run: Run? = null

    /** The standard solution while it lasts. [left] holds the timed clicks still to come, by when they take effect. */
    private class Run(val plan: WaterPlan, val closed: Int) {
        var startedAt = NEVER
        val started: Boolean get() = startedAt != NEVER
        val left = ArrayList<Timed>()
        var failing = 0
    }

    private class Timed(val lever: WaterLever, var at: Int)

    // What the correction steps are expected to lead to, for noticing when they do not.
    private var expectedPlace = -1
    private var expectedClosed = 0
    private var restPlace = -1
    private var movedLever: WaterLever? = null
    private var movesSinceRest = 0
    private var surprises = 0
    private var astray = 0
    private var doubts = 0

    private var held: WaterLever? = null
    private var guide = WaterGuide(Phase.READING, emptyList(), 0, 0, 0, 0, null, null, 0)
    private var workedOutAt = NEVER
    private var changed = true

    /** The player clicked [lever] at server tick [time]. */
    fun clicked(lever: WaterLever, time: Int) {
        // Coal and terracotta move nothing on one of the boards, so there would be nothing to wait for.
        if (lever != WaterLever.WATER && layout.usedLevers and lever.bit == 0) return
        pending += Click(lever, time)
        if (lost == lever) lost = null
        changed = true
    }

    /** Takes in the board as it is now and says what to do about it. */
    fun observe(reading: WaterReading): WaterGuide {
        val first = tracker.watched == 0 && workedOutAt == NEVER
        val shutBefore = tracker.closed
        tracker.accept(reading)
        val now = tracker.now
        // Null when half of a lever's blocks have moved and the rest have not reached the client yet.
        val mask = tracker.mask
        oddReadings = if (mask == null || !tracker.sameWalls) oddReadings + 1 else 0
        if (oddReadings > ODD_LIMIT) stale = true
        if (mask == null) return guide
        if (first) {
            lastMask = mask
            lastTap = tracker.tapOpen
        }
        val flipped = (mask xor lastMask) or (if (tracker.tapOpen != lastTap) WaterLever.WATER.bit else 0)
        lastMask = mask
        lastTap = tracker.tapOpen
        for (lever in WaterLever.entries) if (flipped and lever.bit != 0) arrived(lever, now)
        dropLostClicks(now)
        if (tracker.lastChange == now || tracker.closed != shutBefore) changed = true

        if (tracker.watched < WARM_UP) return guide.also { workedOutAt = now }
        if (!changed && now - workedOutAt < IDLE_INTERVAL) return refresh(now)
        changed = false
        workedOutAt = now
        guide = workOut(now)
        return guide
    }

    /** The same advice again, with the parts that go by the clock brought up to date. */
    private fun refresh(now: Int): WaterGuide {
        if (now == guide.time) return guide
        guide = WaterGuide(
            guide.phase, guide.steps, guide.setup, guide.done, tracker.shutNow, guide.corrections, lost, since, now,
        )
        return guide
    }

    // ---- what the player did -------------------------------------------------------------------------------------

    private fun arrived(lever: WaterLever, now: Int) {
        changed = true
        if (lever == WaterLever.WATER && tracker.tapOpen && since == null) since = now
        val index = pending.indexOfFirst { it.lever == lever }
        if (index >= 0) {
            val click = pending.removeAt(index)
            if (lever != WaterLever.WATER) latency.sample(now - click.time)
        }
        if (lost == lever) lost = null
        if (held == lever) held = null

        val run = run
        if (run != null) {
            if (!run.started) {
                if (lever == WaterLever.WATER && tracker.tapOpen) start(run, now)
                else done++
                return
            }
            val next = run.left.indexOfFirst { it.lever == lever }
            if (next >= 0) {
                run.left.removeAt(next)
                done++
            }
            return
        }

        done++
        movedLever = lever
        movesSinceRest++
        val outcome = tracker.sim()
        outcome.settle()
        expectedPlace = planner.place(outcome)
        expectedClosed = outcome.closed
    }

    private fun start(run: Run, now: Int) {
        run.startedAt = now
        done++
        val unset = lastMask xor run.plan.before
        var at = now + latency.ticks
        for (lever in WaterLever.BLOCKS) {
            if (unset and lever.bit == 0) continue
            run.left += Timed(lever, at)
            at += MIN_GAP
        }
        for (i in run.plan.levers.indices) {
            run.left += Timed(WaterLever.entries[run.plan.levers[i]], now + run.plan.times[i])
        }
        run.left.sortBy { it.at }
    }

    private fun dropLostClicks(now: Int) {
        val patience = latency.ticks + LOST_AFTER
        val gone = pending.filter { now - it.time > patience }
        if (gone.isNotEmpty()) {
            pending.removeAll(gone.toSet())
            lost = gone.last().lever
            lostAt = now
            changed = true
        }
        if (lost != null && now - lostAt > LOST_SHOWN) lost = null
    }

    // ---- working it out ------------------------------------------------------------------------------------------

    private fun workOut(now: Int): WaterGuide {
        if (phase == Phase.READING) begin()

        // Open doors are the goal, not a finished list: whatever was left to do is dropped the moment they are open
        // and stay open with nothing more done.
        if (tracker.closed == 0 && tracker.shutNow == 0) {
            val end = ahead()
            end.settle()
            // Water still on its way can shut a door for a moment and open it again. That is not solved yet.
            if (end.closed == 0 && end.lastToggle == tracker.sim().lastToggle) {
                run = null
                held = null
                phase = Phase.SOLVED
                doubts = 0
                return say(now, emptyList())
            }
            // A correction nobody needed can shut a door that would have stayed open, so be sure of it first.
            if (phase == Phase.SOLVED && ++doubts < DOUBTFUL_READINGS) {
                changed = true
                return say(now, emptyList())
            }
        }
        if (phase == Phase.SOLVED) fail()

        run?.let { run ->
            val steps = if (run.started) follow(run, now) else prepare(run, now)
            if (steps != null) return say(now, steps, setup = if (run.started) 0 else setupCount)
            fail()
        }
        return correct(now)
    }

    /** The first look at a board: is it one to start on from scratch? */
    private fun begin() {
        phase = Phase.STANDARD
        val plan = board?.plan(tracker.closed)
        if (timed && plan != null && !tracker.tapOpen && tracker.sim().dry) run = Run(plan, tracker.closed)
    }

    private fun fail() {
        run = null
        held = null
        phase = Phase.CORRECTION
        corrections++
        done = 0
        movesSinceRest = 0
        restPlace = -1
        expectedPlace = -1
    }

    private fun say(now: Int, steps: List<WaterStep>, setup: Int = 0): WaterGuide =
        WaterGuide(phase, steps, setup, done, tracker.shutNow, corrections, lost, since, now)

    /** The board run forward to just after every click that is still on its way has taken effect. */
    private fun ahead(): WaterSim {
        val sim = tracker.sim()
        for (click in pending) {
            val at = click.time + latency.ticks
            while (sim.time < at - 1) sim.step()
            sim.step(click.lever.bit)
        }
        return sim
    }

    // ---- the standard solution -----------------------------------------------------------------------------------

    private var setupCount = 0

    /** Before the water: the levers to set, then the tap, then a look at what follows. */
    private fun prepare(run: Run, now: Int): List<WaterStep>? {
        if (tracker.closed != run.closed) return null
        val tap = pending.firstOrNull { it.lever == WaterLever.WATER }
        var set = lastMask
        for (click in pending) set = set xor click.lever.bit and BLOCK_BITS
        val need = set xor run.plan.before
        val steps = ArrayList<WaterStep>()
        for (lever in WaterLever.BLOCKS) if (need and lever.bit != 0) steps += WaterStep(lever, now)
        setupCount = steps.size
        if (tap == null) steps += WaterStep(WaterLever.WATER, if (need == 0) now else WaterStep.LATER)
        for (i in run.plan.levers.indices) {
            val at = if (tap == null) WaterStep.LATER else tap.time + run.plan.times[i]
            steps += WaterStep(WaterLever.entries[run.plan.levers[i]], at)
        }
        return steps
    }

    /** With the water running: the clicks still to come, moved if they have to be, or null when it cannot work out. */
    private fun follow(run: Run, now: Int): List<WaterStep>? {
        val todo = ArrayList(run.left)
        for (click in pending) {
            val index = todo.indexOfFirst { it.lever == click.lever }
            if (index >= 0) todo.removeAt(index)
        }

        // Whatever is overdue can happen now at the earliest, and nobody flips two levers at once.
        var earliest = now + latency.ticks
        val times = IntArray(todo.size) { i -> maxOf(todo[i].at, earliest).also { earliest = it + MIN_GAP } }

        val base = tracker.sim()
        if (todo.isNotEmpty() && pending.isEmpty() && base.settled) {
            // The water has come to rest, so there is nothing left to time. Either the next click is as good now as
            // whenever the player gets to it, or this is no longer the plan that was meant.
            val shift = now + latency.ticks - times[0]
            for (i in times.indices) times[i] += shift
            if (REST_DELAYS.any { !opens(base, todo, times, it, it) }) return null
            for (i in todo.indices) todo[i].at = times[i]
            return todo.mapIndexed { i, step -> WaterStep(step.lever, times[i] - latency.ticks) }
        }
        if (now - run.startedAt > RUN_LIMIT) return null
        if (opens(base, todo, times, 0, 0)) {
            run.failing = 0
            if (todo.isNotEmpty() && !comfortable(base, todo, times)) retime(base, todo, times, now)
        } else if (todo.isNotEmpty() && retime(base, todo, times, now)) {
            run.failing = 0
        } else if (++run.failing > FAILING_READINGS) {
            return null
        } else {
            // One odd reading is not a failure. Look again on the very next one.
            changed = true
        }
        return todo.mapIndexed { i, step -> WaterStep(step.lever, times[i] - latency.ticks) }
    }

    /** Whether every door ends up open with [todo] flipped at [times], the first [first] and the rest [rest] ticks later. */
    private fun opens(base: WaterSim, todo: List<Timed>, times: IntArray, first: Int, rest: Int): Boolean {
        val sim = base.copy()
        val flips = TreeMap<Int, Int>()
        for (click in pending) {
            flips.merge(maxOf(sim.time + 1, click.time + latency.ticks), click.lever.bit, Int::xor)
        }
        for (i in todo.indices) {
            val at = maxOf(sim.time + 1, times[i] + if (i == 0) first else rest)
            flips.merge(at, todo[i].lever.bit, Int::xor)
        }
        for ((at, bits) in flips) {
            while (sim.time < at - 1) sim.step()
            sim.step(bits)
        }
        sim.settle()
        return sim.closed == 0
    }

    /** Whether the next click can also be a few ticks off either way. */
    private fun comfortable(base: WaterSim, todo: List<Timed>, times: IntArray): Boolean =
        opens(base, todo, times, SLACK, 0) &&
                (times[0] - SLACK <= base.time + latency.ticks || opens(base, todo, times, -SLACK, 0))

    /**
     * Looks for a better moment for the next click, on its own or with everything after it, and moves the plan there.
     * The best moment is the one with the most room for error on both sides. Returns whether there is one at all.
     */
    private fun retime(base: WaterSim, todo: List<Timed>, times: IntArray, now: Int): Boolean {
        val right = now + latency.ticks - times[0]
        val soonest = maxOf(RETIME_FROM, right)
        // A click cannot be made in the past, so the present is not an edge that one could fall off.
        val open = right >= RETIME_FROM
        var bestShift = 0
        var bestTogether = false
        var bestRoom = 0
        for (together in booleanArrayOf(false, true)) {
            if (together && todo.size == 1) continue
            val works = BooleanArray((RETIME_TO - soonest) / RETIME_STEP + 1) { i ->
                val shift = soonest + i * RETIME_STEP
                opens(base, todo, times, shift, if (together) shift else 0)
            }
            for (i in works.indices) {
                if (!works[i]) continue
                var room = 1
                // Late is likelier than early, so room after counts for one step further than room before.
                for (d in 1..2) if (if (i - d >= 0) works[i - d] else open) room++ else break
                for (d in 1..3) if (i + d < works.size && works[i + d]) room++ else break
                val shift = soonest + i * RETIME_STEP
                if (room > bestRoom || room == bestRoom && abs(shift) < abs(bestShift)) {
                    bestRoom = room
                    bestShift = shift
                    bestTogether = together
                }
            }
        }
        if (bestRoom == 0) return false
        for (i in todo.indices) {
            if (i > 0 && !bestTogether) break
            times[i] += bestShift
        }
        for (i in 1 until times.size) times[i] = maxOf(times[i], times[i - 1] + MIN_GAP)
        for (i in todo.indices) todo[i].at = times[i]
        return true
    }

    // ---- corrections ---------------------------------------------------------------------------------------------

    /** What clicking a lever at some moment leads to once the water rests. */
    private class Outcome(val place: Int, val closed: Int, val time: Int) {
        fun same(other: Outcome): Boolean = place == other.place && closed == other.closed
    }

    private fun correct(now: Int): WaterGuide {
        val base = ahead()
        val rest = base.copy()
        rest.settle()
        val place = planner.place(rest)
        if (pending.isEmpty() && base.settled) atRest(place) else if (pending.isEmpty()) onTheWay(place, rest.closed)

        // The doors are opening by themselves. Nothing to click, but not done until they stand open.
        if (rest.closed == 0) return say(now, emptyList())
        val route = planner.route(place, rest.closed)
        if (route == null) {
            phase = Phase.STUCK
            return say(now, emptyList())
        }
        if (phase == Phase.STUCK) phase = Phase.CORRECTION

        if (base.settled) {
            held = null
            if (!base.dry) return say(now, steps(null, maxOf(now, tracker.lastChange + QUIET), route))
            // Levers flipped on a dry board do nothing by themselves, so all of them can be done at once.
            val setup = route.moves.takeWhile { it.wait == 0 }.size
            return say(now, steps(null, now, route, setup), setup)
        }
        if (surprises >= PATIENCE) return say(now, steps(null, rest.time + QUIET, route))

        // The water is still moving. Waiting for it to rest is always right; often something can be done sooner.
        val soonest = maxOf(base.time + 1, now + latency.ticks)
        val options = ArrayList<Option>()
        val next = route.moves.first()
        earliest(base, rest, next.lever, soonest)?.let { (at, outcome) -> option(next.lever, at, outcome)?.let(options::add) }
        for (lever in WaterLever.entries) {
            if (lever != WaterLever.WATER && layout.usedLevers and lever.bit == 0) continue
            anyMoment(base, lever.ordinal, soonest)?.let { option(lever.ordinal, soonest, it)?.let(options::add) }
        }
        val best = options.minByOrNull { it.cost }
        if (best == null) return say(now, steps(null, rest.time - latency.ticks + QUIET, route))
        // Two ways that take about as long would trade places with every reading; stay with the one being shown.
        val chosen = options.filter { it.lever == held && it.cost <= best.cost + SWITCH_MARGIN }
            .minByOrNull { it.cost } ?: best
        held = chosen.lever
        return say(now, steps(chosen.lever, chosen.at - latency.ticks, chosen.route))
    }

    private class Option(val lever: WaterLever, val at: Int, val route: WaterPlanner.Route, val cost: Int)

    private fun option(lever: Int, at: Int, outcome: Outcome): Option? {
        val route = planner.route(outcome.place, outcome.closed) ?: return null
        return Option(WaterLever.entries[lever], at, route, outcome.time + WaterPlanner.CLICK_COST + route.cost)
    }

    private fun steps(first: WaterLever?, at: Int, route: WaterPlanner.Route, setup: Int = 1): List<WaterStep> {
        val steps = ArrayList<WaterStep>()
        if (first != null) steps += WaterStep(first, at)
        for (move in route.moves) {
            steps += WaterStep(WaterLever.entries[move.lever], if (steps.size < maxOf(setup, 1)) at else WaterStep.LATER)
        }
        return steps
    }

    private fun outcome(base: WaterSim, lever: Int, at: Int, random: SplittableRandom? = null): Outcome {
        val sim = base.copy()
        sim.random = random
        while (sim.time < at - 1) sim.step()
        sim.step(1 shl lever)
        sim.settle()
        return Outcome(planner.place(sim), sim.closed, sim.time)
    }

    /**
     * The first moment from which clicking [lever] leads to the same end as clicking it at rest does, however much
     * later it is clicked, or null when only at rest will do.
     */
    private fun earliest(base: WaterSim, rest: WaterSim, lever: Int, soonest: Int): Pair<Int, Outcome>? {
        val wanted = outcome(rest, lever, rest.time + 1)
        var at = rest.time + 1
        while (at - SCAN_STEP >= soonest) {
            if (!outcome(base, lever, at - SCAN_STEP).same(wanted)) break
            at -= SCAN_STEP
        }
        if (at > rest.time) return null
        // Not right at the edge: the water may run a little behind what was seen.
        if (at - SCAN_STEP >= soonest) at = minOf(at + SCAN_STEP, rest.time + 1)
        return at to outcome(base, lever, at)
    }

    /** What clicking [lever] leads to, if that is the same whether it is clicked right now or well over a second late. */
    private fun anyMoment(base: WaterSim, lever: Int, soonest: Int): Outcome? {
        val now = outcome(base, lever, soonest)
        for (delay in DELAYS) if (!outcome(base, lever, soonest + delay).same(now)) return null
        val random = SplittableRandom(soonest.toLong())
        for (delay in DELAYS) if (!outcome(base, lever, soonest + delay, random.split()).same(now)) return null
        return now
    }

    /**
     * The water is still moving: is it going where the last move was to send it? Moves made on a wrong idea of the
     * water can follow each other without it ever coming to rest, so this cannot wait for that.
     */
    private fun onTheWay(place: Int, closed: Int) {
        if (expectedPlace < 0 || expectedPlace == place && expectedClosed == closed) {
            astray = 0
            return
        }
        changed = true
        if (++astray < ASTRAY_READINGS) return
        astray = 0
        surprises++
        expectedPlace = place
        expectedClosed = closed
    }

    /** The water rests: did it end up where it should have? */
    private fun atRest(place: Int) {
        val closed = tracker.closed
        if (expectedPlace >= 0 && (expectedPlace != place || expectedClosed != closed)) {
            surprises++
            if (phase == Phase.CORRECTION || phase == Phase.STANDARD) {
                phase = Phase.CORRECTION
                corrections++
                done = 0
            }
            val lever = movedLever
            if (restPlace >= 0 && movesSinceRest == 1 && lever != null) planner.blame(restPlace, lever.ordinal)
        }
        restPlace = place
        movesSinceRest = 0
        movedLever = null
        expectedPlace = place
        expectedClosed = closed
    }

    private companion object {
        /** Ticks to watch before saying anything: long enough for everything that is moving to have shown it. */
        const val WARM_UP = 7

        const val ODD_LIMIT = 40

        /** Without any change on the board, how often to work things out again anyway. */
        const val IDLE_INTERVAL = 5

        /** A click with no effect this long after it should have had one is gone. */
        const val LOST_AFTER = 20
        const val LOST_SHOWN = 80

        /** The least time between two clicks. */
        const val MIN_GAP = 8

        /** How far off the next timed click may be before the plan is moved to make room. */
        const val SLACK = 4
        const val RETIME_FROM = -16
        const val RETIME_TO = 40
        const val RETIME_STEP = 2

        /** Readings in a row that have to agree that the standard solution cannot work any more. */
        const val FAILING_READINGS = 5

        /** On a resting board, how much later the rest of the plan has to work as well. */
        val REST_DELAYS = intArrayOf(0, 10, 25)

        /** Every plan is long over by then, so a run that is still going is not going anywhere. */
        const val RUN_LIMIT = 500

        /** Readings in a row that have to agree that a solved board will not stay that way. */
        const val DOUBTFUL_READINGS = 10

        /** Readings in a row that have to agree that a move is not leading where it was to. */
        const val ASTRAY_READINGS = 4

        const val PATIENCE = 2
        const val SCAN_STEP = 5
        const val QUIET = 6
        const val SWITCH_MARGIN = 30
        val DELAYS = intArrayOf(7, 16, 28)
        val BLOCK_BITS = WaterLever.WATER.bit - 1
    }
}

/**
 * How long a click takes to show on the board: to the server, whatever it does there, and back.
 *
 * Measured from the player's own clicks and taken off every countdown, so that a player on a slow connection is told
 * to click earlier by just as much.
 */
class ClickLatency {
    private val samples = ArrayDeque<Int>()

    /** The typical delay in ticks. */
    var ticks: Int = DEFAULT
        private set

    fun sample(delay: Int) {
        if (delay !in 0..LONGEST) return
        samples += delay
        if (samples.size > KEPT) samples.removeFirst()
        ticks = samples.sorted()[samples.size / 2]
    }

    private companion object {
        const val DEFAULT = 5
        const val LONGEST = 30
        const val KEPT = 7
    }
}
