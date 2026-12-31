package net.trilleo.picker.gui

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Where the cursor and the view are once the rows of a list have changed. */
class PickListTest {

    /** Five rows of ten pixels fit. A name that starts with `#` is a heading. */
    private class Names : PickList<String>(0, 0, 100, 50, 10, Component.empty()) {
        override fun canChoose(row: String) = !row.startsWith("#")
        override fun narrate(row: String): Component = Component.empty()
        override fun press(row: String, x: Int, doubled: Boolean) = Unit
        override fun draw(extractor: GuiGraphicsExtractor, row: String, left: Int, top: Int, right: Int, hovered: Boolean, mouseX: Int, mouseY: Int) = Unit

        fun change(rows: List<String>, keepPlace: Boolean = true) = show(rows, Component.empty(), keepPlace)
    }

    private val letters = ('a'..'z').map { it.toString() }

    private fun list(rows: List<String> = letters, cursor: Int? = null) = Names().apply {
        change(rows, keepPlace = false)
        cursor?.let(::center)
    }

    @Test
    fun `a new list starts on the first row that can be chosen`() {
        val list = list(listOf("#", "a", "b"), cursor = 2)
        list.change(listOf("#", "x", "y"), keepPlace = false)
        assertEquals("x", list.current)
        assertEquals(0.0, list.scrollAmount())
    }

    @Test
    fun `what unfolds below the cursor moves nothing`() {
        val list = list(cursor = 10)
        val scroll = list.scrollAmount()
        list.change(letters.take(11) + listOf("- 1", "- 2", "- 3") + letters.drop(11))
        assertEquals("k", list.current)
        assertEquals(scroll, list.scrollAmount())
    }

    @Test
    fun `the cursor stays on its row when others turn up above it`() {
        val list = list(cursor = 10)
        val scroll = list.scrollAmount()
        list.change(listOf("#", "new", "#") + letters)
        assertEquals("k", list.current)
        assertEquals(scroll + 30, list.scrollAmount(), "and the row stays where it is on the screen")
        list.change(letters)
        assertEquals("k", list.current)
        assertEquals(scroll, list.scrollAmount())
    }

    @Test
    fun `at the top what is new there is seen`() {
        val list = list()
        list.change(listOf("#", "new", "#") + letters)
        assertEquals("a", list.current)
        assertEquals(0.0, list.scrollAmount())
    }

    @Test
    fun `a row that is gone leaves the cursor on one that can be chosen`() {
        val list = list(listOf("a", "b", "#", "c"), cursor = 1)
        list.change(listOf("a", "#", "c"))
        assertEquals("c", list.current)
        list.change(listOf("a", "#"))
        assertEquals("a", list.current)
        list.change(emptyList())
        assertEquals(-1, list.cursor)
        list.change(listOf("#", "z"))
        assertEquals("z", list.current)
    }
}
