package net.trilleo.suggest

import net.trilleo.suggest.input.ArrowAction
import net.trilleo.suggest.input.HistoryWalk
import net.trilleo.suggest.input.ListKeys
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Who gets the arrow keys, and what a walk through matching history returns. */
class InputTest {
    private val sent = listOf("/warp hub", "hello", "/Warp da", "/is", "/warp hub")

    @Test
    fun `while walking history no arrow ever goes to the list`() {
        for (up in listOf(true, false)) for (showing in listOf(true, false)) for (row in 0..3) {
            assertEquals(ArrowAction.HISTORY, ListKeys.arrow(up, showing, walking = true, row, leaves = true))
            assertEquals(ArrowAction.HISTORY, ListKeys.arrow(up, showing, walking = true, row, leaves = false))
        }
    }

    @Test
    fun `the list has the arrows while it is up, except up from its first row`() {
        assertEquals(ArrowAction.LIST_DOWN, ListKeys.arrow(false, true, false, 0, true))
        assertEquals(ArrowAction.LIST_UP, ListKeys.arrow(true, true, false, 2, true))
        assertEquals(ArrowAction.HISTORY, ListKeys.arrow(true, true, false, 0, true))
        assertEquals(ArrowAction.LIST_UP, ListKeys.arrow(true, true, false, 0, false))
        assertEquals(ArrowAction.HISTORY, ListKeys.arrow(true, false, false, 0, false))
    }

    @Test
    fun `a walk goes newest first, once per line, and back to the draft`() {
        val walk = HistoryWalk.from("/wa", sent)!!
        assertEquals("/warp hub", walk.older())
        assertEquals("/Warp da", walk.older())
        assertEquals("/Warp da", walk.older(), "stays on the oldest")
        assertFalse(walk.atDraft)
        assertEquals("/warp hub", walk.newer())
        assertEquals("/wa", walk.newer())
        assertTrue(walk.atDraft)
        assertEquals("/warp hub", walk.older(), "and can start again")
    }

    @Test
    fun `nothing to search for is left to vanilla`() {
        assertNull(HistoryWalk.from("/", sent))
        assertNull(HistoryWalk.from("", sent))
        assertNull(HistoryWalk.from("hel", sent))
        assertNull(HistoryWalk.from("/party", sent))
        assertNull(HistoryWalk.from("/is", sent), "the line itself is not a match for itself")
    }
}
