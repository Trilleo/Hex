package net.trilleo.config

import net.trilleo.config.gui.SidebarRows
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Which rows of the config menu's sidebar are shown when they do not all fit. */
class SidebarRowsTest {

    /** Three headers of 15, with the second one's three tabs of 17 open beneath it. */
    private val heights = listOf(15, 15, 17, 17, 17, 15)

    @Test
    fun `everything fits when there is room`() {
        assertEquals(6, SidebarRows.end(heights, 0, 96))
        assertEquals(0, SidebarRows.maxFirst(heights, 96))
    }

    @Test
    fun `a row that would be cut off is left out`() {
        assertEquals(5, SidebarRows.end(heights, 0, 95))
        assertEquals(2, SidebarRows.end(heights, 0, 46))
        assertEquals(3, SidebarRows.end(heights, 0, 47))
    }

    @Test
    fun `scrolling stops once the last row is in view`() {
        assertEquals(1, SidebarRows.maxFirst(heights, 95))
        assertEquals(3, SidebarRows.maxFirst(heights, 50))
    }

    @Test
    fun `a window too short for any row still shows one`() {
        assertEquals(3, SidebarRows.end(heights, 2, 5))
        assertEquals(5, SidebarRows.maxFirst(heights, 5))
        assertEquals(0, SidebarRows.maxFirst(emptyList(), 5))
    }

    @Test
    fun `revealing rows scrolls no further than it has to`() {
        // Already in view.
        assertEquals(0, SidebarRows.reveal(heights, 0, 50, 1, 2))
        // Below: the last of them ends up at the bottom.
        assertEquals(2, SidebarRows.reveal(heights, 0, 51, 3, 4))
        // Above: the first of them ends up at the top.
        assertEquals(1, SidebarRows.reveal(heights, 3, 50, 1, 1))
    }

    @Test
    fun `the first row wins when they do not all fit`() {
        assertEquals(1, SidebarRows.reveal(heights, 0, 40, 1, 4))
    }
}
