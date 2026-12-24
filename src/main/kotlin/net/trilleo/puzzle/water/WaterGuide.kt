package net.trilleo.puzzle.water

/**
 * One lever to flip.
 *
 * @property at the server tick to click it at. A tick that has passed means now; [LATER] means it depends on how the
 *   steps before it go.
 */
class WaterStep(val lever: WaterLever, val at: Int) {
    companion object {
        const val LATER = Int.MAX_VALUE
    }
}

/**
 * What to tell the player at one moment. Immutable, so it can be handed from the solver's thread to the renderer's.
 *
 * @property steps the levers to flip, next one first. Empty while there is nothing to do but watch.
 * @property setup how many of the first [steps] can be flipped in any order, before the water is on.
 * @property done how many steps of the current solution are already behind the player.
 * @property shut the doors standing shut right now, as [WaterDoor] bits.
 * @property corrections how many times the board did not do what it should have, and a new solution was needed.
 * @property lost the lever whose last click never arrived, or null.
 * @property since the server tick the water was first turned on at, or null before that.
 * @property time the server tick this was worked out at.
 */
class WaterGuide(
    val phase: Phase,
    val steps: List<WaterStep>,
    val setup: Int,
    val done: Int,
    val shut: Int,
    val corrections: Int,
    val lost: WaterLever?,
    val since: Int?,
    val time: Int,
) {
    enum class Phase {
        /** Just got here; still finding out what is moving. */
        READING,

        /** Following the first solution. */
        STANDARD,

        /** The first solution did not open every door. Following a new one from where the board is now. */
        CORRECTION,

        /** Every door is open, and nothing on the board is going to shut one again. */
        SOLVED,

        /** No way to open the doors is known. */
        STUCK,
    }
}
