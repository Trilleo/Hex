package net.trilleo.puzzle.water

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*

class WaterSimTest {
    private val boards = WaterBoards.all.map { it.layout }

    @Test
    fun `water falls one block every five ticks`() {
        val sim = WaterSim.dry(boards[0], 0, 0)
        sim.step(WaterLever.WATER.bit)
        repeat(WaterSim.TAP_DELAY) { sim.step() }
        assertEquals(WaterSim.AIR, sim.view(WaterLayout.SOURCE - WaterLayout.WIDTH))
        for (depth in 1..3) {
            repeat(WaterSim.TICK_RATE) { sim.step() }
            assertTrue(sim.view(WaterLayout.SOURCE - depth * WaterLayout.WIDTH) >= 0)
            assertEquals(WaterSim.AIR, sim.view(WaterLayout.SOURCE - (depth + 1) * WaterLayout.WIDTH))
        }
    }

    @Test
    fun `a door moves when its outlet goes wet, and not again while it stays wet`() {
        for (layout in boards) {
            val sim = WaterSim.dry(layout, 0, 0)
            sim.step(WaterLever.WATER.bit)
            sim.settle()
            assertTrue(sim.settled)
            assertEquals(sim.wet, sim.toggled, "one pour on a dry board moves each door it reaches once")
            val before = sim.toggled
            repeat(200) { sim.step() }
            assertEquals(before, sim.toggled)
        }
    }

    @Test
    fun `everything drains once the tap is shut`() {
        for (layout in boards) {
            val sim = WaterSim.dry(layout, 0, 0)
            sim.step(WaterLever.WATER.bit)
            sim.settle()
            sim.step(WaterLever.WATER.bit)
            sim.settle()
            assertTrue(sim.dry)
        }
    }

    /**
     * Two things that decide where water ends up cannot be seen: which cells are about to act, and in which order. The
     * tracker has to know them all the same, because every step the coach gives comes from this.
     */
    @Test
    fun `a board that is only watched is known down to the last cell`() {
        for ((run, pair) in follow(400, strayTicks = false).withIndex()) {
            val (real, seen) = pair
            assertEquals(real.closed, seen.closed, "run $run")
            assertArrayEquals(cells(real), cells(seen), "run $run")
        }
    }

    /** Random ticks cannot be predicted, only noticed, so here it is the doors that count and a miss is allowed. */
    @Test
    fun `random ticks do not throw the tracker off`() {
        val runs = follow(1000, strayTicks = true)
        val same = runs.count { (real, seen) -> real.closed == seen.closed }
        assertTrue(same >= runs.size * 0.99, "the doors ended up the same in $same of ${runs.size} runs")
    }

    /** Watches boards with levers flipped at random moments, then lets the real one and the tracker's run on alone. */
    private fun follow(runs: Int, strayTicks: Boolean): List<Pair<WaterSim, WaterSim>> {
        val random = SplittableRandom(11)
        return List(runs) { run ->
            val layout = boards[run % 4]
            val turn = run / 4 % 4
            val real = WaterSim.dry(layout, 0, 0b10101, turn)
            if (strayTicks) real.random = random.split()
            val tracker = WaterTracker(layout, turn)
            real.step(WaterLever.WATER.bit)
            tracker.accept(read(real))
            repeat(random.nextInt(20, 260)) {
                real.step(if (random.nextInt(25) == 0) WaterLever.BLOCKS[random.nextInt(6)].bit else 0)
                tracker.accept(read(real))
            }
            real.random = null
            val seen = tracker.sim()
            repeat(300) {
                real.step()
                seen.step()
            }
            real to seen
        }
    }

    private fun cells(sim: WaterSim) = IntArray(WaterLayout.SIZE) { sim.view(it) }

    private fun read(sim: WaterSim) = WaterReading(sim.time, cells(sim), sim.closed)
}
