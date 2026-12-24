package net.trilleo.puzzle.water

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.*
import kotlin.math.roundToInt

class WaterBoardsTest {

    @Test
    fun `there is a plan for every three doors on every board`() {
        assertEquals(4, WaterBoards.all.size)
        val triples = (0..WaterDoor.ALL).filter { Integer.bitCount(it) == 3 }.toSet()
        for (board in WaterBoards.all) assertEquals(triples, board.doorSets)
    }

    @Test
    fun `a board is recognised whatever its levers are set to`() {
        for (board in WaterBoards.all) {
            val layout = board.layout
            for (mask in 0..63) {
                if (mask and layout.usedLevers != mask) continue
                val seen = WaterLayout(
                    layout.open, layout.slotCell, layout.slotLever,
                    BooleanArray(layout.slotCell.size) { layout.isOut(it, mask) },
                )
                assertSame(board, WaterBoards.match(seen))
                assertEquals(mask, layout.maskTo(seen))
            }
        }
    }

    @Test
    fun `half a lever's blocks is no lever setting at all`() {
        val layout = WaterBoards.all[0].layout
        val torn = layout.slotOut.copyOf().also { it[0] = !it[0] }
        assertNull(layout.maskTo(WaterLayout(layout.open, layout.slotCell, layout.slotLever, torn)))
    }

    @Test
    fun `every plan opens its doors whichever way the room faces, and they stay open`() {
        forEachPlan { name, board, closed, plan ->
            for (turn in 0..3) {
                val sim = play(board.layout, closed, plan, turn, null) { 0 }
                assertEquals(0, sim.closed, "$name facing $turn")
                assertTrue(sim.lastToggle <= SLOWEST, "$name takes ${sim.lastToggle} ticks")
            }
        }
    }

    @Test
    fun `every plan leaves time to get from one lever to the next`() {
        forEachPlan { name, _, _, plan ->
            for (i in 1 until plan.times.size) assertTrue(plan.times[i] - plan.times[i - 1] >= 10, name)
        }
    }

    @Test
    fun `every plan survives a real run`() {
        forEachPlan { name, board, closed, plan ->
            val seeds = SplittableRandom(3)
            val opened = (0 until RUNS).count { run ->
                val random = seeds.split()
                val offset = random.nextInt(-4, 5)
                play(board.layout, closed, plan, run % 4, random) {
                    offset + (random.nextGaussian() * 3 + 1.5).roundToInt()
                }.closed == 0
            }
            assertTrue(opened >= RUNS * 0.92, "$name opened every door in $opened of $RUNS runs")
        }
    }

    private fun forEachPlan(check: (String, WaterBoard, Int, WaterPlan) -> Unit) {
        WaterBoards.all.forEachIndexed { i, board ->
            for (closed in board.doorSets) check("board ${i + 1} doors $closed", board, closed, board.plan(closed)!!)
        }
    }

    private fun play(
        layout: WaterLayout,
        closed: Int,
        plan: WaterPlan,
        turn: Int,
        random: SplittableRandom?,
        off: () -> Int,
    ): WaterSim {
        val sim = WaterSim.dry(layout, plan.before, closed, turn)
        sim.random = random
        sim.step(WaterLever.WATER.bit)
        val flips = HashMap<Int, Int>()
        for (i in plan.times.indices) {
            flips.merge(sim.time + maxOf(1, plan.times[i] + off()), 1 shl plan.levers[i], Int::xor)
        }
        while (flips.isNotEmpty()) sim.step(flips.remove(sim.time + 1) ?: 0)
        sim.settle()
        return sim
    }

    private companion object {
        const val RUNS = 200

        /** Ticks: 15 seconds from opening the tap to the last door, for the slowest plan. */
        const val SLOWEST = 300
    }
}
