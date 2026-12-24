package net.trilleo.puzzle.water

import java.util.*
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * How bad a run is. Times are in ticks, chances per event.
 *
 * @property trip one way between client and server.
 * @property jitter how much longer a packet may take, at random.
 * @property stall chance per tick that the server stands still for up to [stallLength] ticks, then catches up.
 * @property lostClick chance that a click never does anything.
 * @property stuckDoor chance that a door does not move when the water reaches its outlet.
 * @property leverDelay how long the server takes to move the blocks after a click.
 * @property sloppy how far off the player's clicks are, as a standard deviation.
 * @property distracted chance per step that the player takes up to 3 seconds longer.
 * @property wrongLever chance per step that the player flips some other lever first.
 * @property jammed which door move of the run, counted from 1, does not happen. 0 for none.
 */
data class Trouble(
    val trip: Int = 1,
    val jitter: Int = 0,
    val stall: Double = 0.0,
    val stallLength: Int = 0,
    val lostClick: Double = 0.0,
    val stuckDoor: Double = 0.0,
    val leverDelay: Int = 2,
    val sloppy: Double = 2.0,
    val distracted: Double = 0.0,
    val wrongLever: Double = 0.0,
    val strayTicks: Boolean = true,
    val jammed: Int = 0,
)

/**
 * A Water Board room on a server that may be laggy, and a player who does what [WaterCoach] says about as well as a
 * person would. The room keeps its own truth; the coach sees only what the network delivers of it.
 */
class LaggyRoom(
    private val board: WaterLayout,
    mask: Int,
    closed: Int,
    turn: Int,
    seed: Long,
    private val trouble: Trouble,
    private val coach: WaterCoach,
) {
    private val random = SplittableRandom(seed)
    private val sim = WaterSim.dry(board, mask, closed, turn).also { if (trouble.strayTicks) it.random = random.split() }

    /** What is really shut on the server. */
    var closed = closed
        private set
    private var toggledBefore = 0
    private var moves = 0
    private var slot = 0
    private var stalled = 0
    private var owed = 0

    private class Sent(val at: Int, val reading: WaterReading)

    private val toClient = ArrayDeque<Sent>()
    private val toServer = PriorityQueue<Pair<Int, Int>>(compareBy { it.first })
    private val doorMoves = ArrayList<Pair<Int, Int>>()

    var clicks = 0
        private set
    var guide: WaterGuide? = null
        private set
    var slowest = 0L
        private set

    private var at = WaterLever.WATER
    private var readyAt = 0
    private var wantLever: WaterLever? = null
    private var wantCount = -1
    private var offset = 0
    private var dueSince = 0

    /** Plays until the coach calls it solved with every door really open, or [limit] ticks. Returns the ticks taken, or -1. */
    fun play(limit: Int = 4000): Int {
        while (slot < limit) {
            tickAndPlay()
            if (guide?.phase == WaterGuide.Phase.SOLVED && closed == 0) return slot
        }
        return -1
    }

    /**
     * Lets the room run on for [ticks], the player still doing anything the coach asks for. Returns whether every door
     * stayed open. Water is still running for a while after the doors open, and that is no reason to spoil it.
     */
    fun staysOpen(ticks: Int): Boolean {
        repeat(ticks) {
            tickAndPlay()
            if (closed != 0) return false
        }
        return true
    }

    private fun tickAndPlay() {
        slot++
        serve()
        var latest: WaterReading? = null
        while (toClient.isNotEmpty() && toClient.first().at <= slot) latest = toClient.removeFirst().reading
        // The player sees the advice from the tick before: it is worked out on another thread.
        val shown = guide
        if (latest != null) {
            val before = System.nanoTime()
            guide = coach.observe(latest)
            slowest = max(slowest, System.nanoTime() - before)
        }
        if (shown != null) act(shown, latest?.time ?: shown.time)
    }

    /** Shuts [door] for no reason at all. */
    fun shut(door: WaterDoor) {
        closed = closed or door.bit
    }

    /** Flips levers and lets [ticks] pass before the coach gets to see anything, as when joining a run half way. */
    fun messUp(levers: List<WaterLever>, ticks: Int) {
        for (lever in levers) {
            sim.step(lever.bit)
            repeat(ticks) { sim.step() }
        }
        closed = sim.closed
        toggledBefore = sim.toggled
    }

    private fun serve() {
        if (stalled > 0) {
            stalled--
            owed++
            return
        }
        if (trouble.stall > 0 && random.nextDouble() < trouble.stall) stalled = random.nextInt(1, trouble.stallLength + 1)
        val ticks = 1 + minOf(owed, 3)
        owed -= ticks - 1
        repeat(ticks) { tick() }
    }

    private fun tick() {
        var flips = 0
        while (toServer.isNotEmpty() && toServer.peek().first <= slot) flips = flips xor toServer.poll().second
        sim.step(flips)
        val moved = sim.toggled xor toggledBefore
        toggledBefore = sim.toggled
        for (door in WaterDoor.entries) {
            if (moved and door.bit == 0) continue
            if (++moves != trouble.jammed && random.nextDouble() >= trouble.stuckDoor) doorMoves += sim.time + 2 to door.bit
        }
        doorMoves.removeAll { (time, bit) -> (time <= sim.time).also { if (it) closed = closed xor bit } }
        val arrival = max(slot + trouble.trip + if (trouble.jitter > 0) random.nextInt(trouble.jitter + 1) else 0, toClient.lastOrNull()?.at ?: 0)
        toClient += Sent(arrival, WaterReading(sim.time, IntArray(WaterLayout.SIZE) { sim.view(it) }, closed))
    }

    private fun act(guide: WaterGuide, now: Int) {
        val step = guide.steps.firstOrNull() ?: return
        if (step.lever != wantLever || clicks != wantCount) {
            wantLever = step.lever
            wantCount = clicks
            dueSince = -1
            offset = (random.nextGaussian() * trouble.sloppy + 1).roundToInt()
            if (random.nextDouble() < trouble.distracted) offset += random.nextInt(60)
            readyAt = max(readyAt, slot) + if (step.lever == at) 4 else walk(at, step.lever)
            if (random.nextDouble() < trouble.wrongLever) {
                click(WaterLever.entries[random.nextInt(WaterLever.entries.size)], now)
                return
            }
        }
        // A person reacts to the countdown, so being early is off the time shown and being late is off when it hit zero.
        if (step.at > now - offset.coerceAtMost(0)) dueSince = -1 else if (dueSince < 0) dueSince = slot
        if (dueSince < 0 || slot < dueSince + max(0, offset) || slot < readyAt) return
        click(step.lever, now)
    }

    private fun click(lever: WaterLever, now: Int) {
        clicks++
        at = lever
        readyAt = slot + 5
        coach.clicked(lever, now)
        if (random.nextDouble() < trouble.lostClick) return
        val jitter = if (trouble.jitter > 0) random.nextInt(trouble.jitter + 1) else 0
        toServer += slot + trouble.trip + jitter + trouble.leverDelay to lever.bit
    }

    private fun walk(from: WaterLever, to: WaterLever): Int =
        (6 + 2 * max(0.0, hypot((from.x - to.x).toDouble(), (from.z - to.z).toDouble()) - 7)).roundToInt()
}
