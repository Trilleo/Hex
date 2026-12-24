package net.trilleo.puzzle.water

import net.trilleo.puzzle.water.WaterGuide.Phase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*
import java.util.stream.IntStream

/** The coach against [LaggyRoom], which does to a run what a bad connection, a bad server and a real player do. */
class WaterCoachTest {

    private val ordinary = Trouble(trip = 2, jitter = 1)
    private val everything = Trouble(
        trip = 4, jitter = 6, stall = 0.02, stallLength = 25, lostClick = 0.08, stuckDoor = 0.08,
        leverDelay = 5, sloppy = 4.0, distracted = 0.1, wrongLever = 0.05,
    )

    @Test
    fun `an ordinary run is over quickly and hardly ever needs a correction`() {
        val runs = play(ordinary)
        assertTrue(runs.map { it.ticks }.average() < 18 * 20)
        assertTrue(runs.count { it.corrections > 0 } <= RUNS / 20)
    }

    @Test
    fun `a slow connection`() = finishes(Trouble(trip = 5, jitter = 5, leverDelay = 4))

    @Test
    fun `a server that keeps freezing`() = finishes(Trouble(trip = 2, jitter = 2, stall = 0.03, stallLength = 30))

    @Test
    fun `clicks that never arrive`() = finishes(Trouble(trip = 2, jitter = 2, lostClick = 0.2))

    @Test
    fun `doors that do not move when the water reaches them`() =
        finishes(Trouble(trip = 2, jitter = 2, stuckDoor = 0.2))

    /**
     * One door move is skipped, whichever it is, for players of every speed. A correction used to be able to chase the
     * water it had stirred up itself, asking for the same lever again and again without the board ever coming to rest.
     */
    @Test
    fun `a correction gets there without going round in circles`() {
        val runs = run { i ->
            val board = WaterBoards.all[i % 4]
            val slow = i / 8 % 8
            val trouble = Trouble(trip = 1 + slow % 3, sloppy = slow * 0.8, distracted = slow * 0.02, jammed = 1 + i % 3)
            val coach = WaterCoach(board.layout, i / 40 % 4, true)
            LaggyRoom(board.layout, 0, board.doorSets.elementAt(i / 4 % 10), i / 40 % 4, i + 1L, trouble, coach)
        }
        assertTrue(runs.all { it.corrections <= 3 }, "corrections: ${runs.maxOf { it.corrections }}")
        assertTrue(runs.all { it.clicks <= 40 }, "clicks: ${runs.maxOf { it.clicks }}")
    }

    @Test
    fun `a player who dawdles and flips the wrong levers`() =
        finishes(Trouble(trip = 2, jitter = 1, sloppy = 6.0, distracted = 0.2, wrongLever = 0.1))

    @Test
    fun `all of it at once, timed or not`() {
        finishes(everything)
        finishes(everything, timed = false)
    }

    /** The simulation will never be the real server's to the last tick. Being wrong about it has to be survivable. */
    @Test
    fun `water that does not behave quite as expected`() {
        run { i ->
            val board = WaterBoards.all[i % 4]
            val closed = board.doorSets.elementAt(i / 4 % 10)
            LaggyRoom(board.layout, 0, closed, i % 4, i + 1L, ordinary, WaterCoach(board.layout, (i + 1 + i / 4) % 4, true))
        }
    }

    @Test
    fun `any doors with any levers already flipped`() {
        run { i ->
            val layout = WaterBoards.all[i % 4].layout
            val mask = i * 37 and layout.usedLevers
            LaggyRoom(layout, mask, 1 + i * 7 % 31, i % 4, i + 1L, ordinary, WaterCoach(layout, i % 4, true))
        }
    }

    @Test
    fun `picking up a run someone else left half way`() {
        run { i ->
            val board = WaterBoards.all[i % 4]
            val random = SplittableRandom(i.toLong())
            val room = LaggyRoom(
                board.layout, 0, board.doorSets.elementAt(i / 4 % 10), i % 4, i + 1L, ordinary,
                WaterCoach(board.layout, i % 4, true),
            )
            val levers = listOf(WaterLever.WATER) + List(random.nextInt(4)) { WaterLever.BLOCKS[random.nextInt(6)] }
            room.also { it.messUp(levers, random.nextInt(5, 60)) }
        }
    }

    @Test
    fun `a board nobody has made a plan for`() {
        val known = WaterBoards.all[1].layout
        val walls = (62..76).flatMap { y -> (7..23).map { x -> WaterLayout.cell(x, y) } }
            .filter { !known.open[it] && it !in known.slotCell }
        // Knock out the first wall that leaves a board which can still be solved.
        val board = walls.map { wall ->
            WaterLayout(known.open.copyOf().also { it[wall] = true }, known.slotCell, known.slotLever, known.slotOut)
        }.first { board ->
            val planner = WaterPlanner(board, 0)
            val start = planner.place(WaterSim.dry(board, 0, 0))
            (0..2).all { planner.route(start, 0b00111 shl it) != null }
        }
        assertNull(WaterBoards.match(board))
        run { i -> LaggyRoom(board, 0, 0b00111 shl i % 3, i % 4, i + 1L, ordinary, WaterCoach(board, i % 4, true)) }
    }

    @Test
    fun `a door that shuts again after the puzzle was solved starts a correction`() {
        val board = WaterBoards.all[0]
        val coach = WaterCoach(board.layout, 0, true)
        val room = LaggyRoom(board.layout, 0, 0b00111, 0, 5, ordinary, coach)
        assertTrue(room.play() > 0)
        assertEquals(Phase.SOLVED, room.guide!!.phase)
        room.shut(WaterDoor.BLUE)
        assertFalse(room.staysOpen(20))
        assertTrue(room.play() > 0, "still shut: ${room.closed}")
        assertEquals(1, room.guide!!.corrections)
    }

    @Test
    fun `an open room is left alone`() {
        val board = WaterBoards.all[2]
        val room = LaggyRoom(board.layout, 0, 0, 0, 1, ordinary, WaterCoach(board.layout, 0, true))
        assertTrue(room.play(40) > 0)
        assertEquals(0, room.clicks)
    }

    @Test
    fun `a lever that moves nothing on this board is not waited for`() {
        val board = WaterBoards.all[2]
        val coach = WaterCoach(board.layout, 0, true)
        fun look(time: Int) = coach.observe(reading(WaterSim.dry(board.layout, 0, 0b00111), time))
        for (time in 0..10) look(time)
        coach.clicked(WaterLever.COAL, 11)
        val steps = (12..60).map { look(it) }.last()
        assertNull(steps.lost)
        assertFalse(steps.steps.any { it.lever == WaterLever.COAL })
    }

    @Test
    fun `a board that is no longer there is noticed`() {
        val board = WaterBoards.all[0]
        val coach = WaterCoach(board.layout, 0, true)
        for (time in 0..10) coach.observe(reading(WaterSim.dry(board.layout, 0, 0b00111), time))
        assertFalse(coach.stale)
        for (time in 11..60) coach.observe(WaterReading(time, IntArray(WaterLayout.SIZE) { WaterSim.SOLID }, 0))
        assertTrue(coach.stale)
    }

    private fun reading(sim: WaterSim, time: Int) =
        WaterReading(time, IntArray(WaterLayout.SIZE) { sim.view(it) }, sim.closed)

    /** What is left of a room once it was played. The room itself is megabytes of worked-out routes. */
    private class Played(
        val ticks: Int, val stayedOpen: Boolean, val shut: Int, val phase: Phase, val corrections: Int, val clicks: Int,
    )

    private fun finishes(trouble: Trouble, timed: Boolean = true) {
        play(trouble, timed)
    }

    private fun play(trouble: Trouble, timed: Boolean = true): List<Played> = run { i ->
        val board = WaterBoards.all[i % 4]
        val turn = i / 40 % 4
        val mask = if (i % 3 == 0) i * 37 and board.layout.usedLevers else 0
        val coach = WaterCoach(board.layout, turn, timed)
        LaggyRoom(board.layout, mask, board.doorSets.elementAt(i / 4 % 10), turn, i * 7919L + 1, trouble, coach)
    }

    /**
     * Plays [RUNS] rooms and requires every last one to end with all doors open on the server, and to stay that way with
     * the player still following the coach. Only a click still on its way, or a door that jams, may spoil that, so it is
     * allowed to happen once in a while, but then it has to be put right.
     */
    private fun run(make: (Int) -> LaggyRoom): List<Played> {
        val runs = IntStream.range(0, RUNS).parallel().mapToObj { i ->
            val room = make(i)
            val ticks = room.play()
            val stayedOpen = ticks > 0 && room.staysOpen(LINGER)
            if (ticks > 0 && !stayedOpen) room.play(ticks + LINGER + 4000)
            Played(ticks, stayedOpen, room.closed, room.guide!!.phase, room.guide!!.corrections, room.clicks)
        }.toList()
        runs.forEachIndexed { i, run ->
            assertTrue(run.ticks > 0, "run $i never finished: ${run.phase}, shut ${run.shut}")
            assertEquals(0, run.shut, "run $i was left with a door shut")
        }
        val spoiled = runs.count { !it.stayedOpen }
        assertTrue(spoiled <= RUNS / 100, "$spoiled of $RUNS rooms had a door shut again after they were solved")
        return runs
    }

    private companion object {
        const val RUNS = 320

        /** Ticks to go on watching after the doors open: longer than any water takes to come to rest. */
        const val LINGER = 300
    }
}
