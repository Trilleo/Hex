package net.trilleo.puzzle.water

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class WaterPlannerTest {

    /** The promise corrections rest on: there is always a way, from anywhere, for whatever is shut. */
    @Test
    fun `every lever setting and every set of doors can be solved, on all four boards`() {
        for (board in WaterBoards.all) {
            val layout = board.layout
            val planner = WaterPlanner(layout, 0)
            for (mask in 0..63) {
                if (mask and layout.usedLevers != mask) continue
                val place = planner.place(WaterSim.dry(layout, mask, 0))
                for (closed in 1..WaterDoor.ALL) assertNotNull(planner.route(place, closed), "levers $mask doors $closed")
            }
        }
    }

    @Test
    fun `a route opens the doors when it is followed, however long each step takes`() {
        for (board in WaterBoards.all) for (turn in 0..3) {
            val planner = WaterPlanner(board.layout, turn)
            for (closed in 1..WaterDoor.ALL) {
                val sim = WaterSim.dry(board.layout, 0, closed, turn)
                val route = planner.route(planner.place(sim), closed)!!
                for ((i, move) in route.moves.withIndex()) {
                    sim.step(1 shl move.lever)
                    sim.settle()
                    repeat(i * 37) { sim.step() }
                }
                assertEquals(0, sim.closed)
            }
        }
    }

    @Test
    fun `a move that did not do what it should is avoided`() {
        val layout = WaterBoards.all[0].layout
        val planner = WaterPlanner(layout, 0)
        val place = planner.place(WaterSim.dry(layout, 0, 0))
        val first = planner.route(place, 0b00111)!!
        planner.blame(place, first.moves.first().lever)
        val second = planner.route(place, 0b00111)!!
        assertTrue(second.moves.first() !== first.moves.first())
    }
}
