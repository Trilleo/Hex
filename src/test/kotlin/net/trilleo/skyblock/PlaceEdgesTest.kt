package net.trilleo.skyblock

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** When a reminder about getting somewhere, or away from it, goes off. */
class PlaceEdgesTest {
    private val edges = PlaceEdges()

    /** What [here] does to a rule about [place]. */
    private fun go(here: Here, place: String): String? = edges.update(here)?.let {
        listOfNotNull("enter".takeIf { _ -> it.entered(place) }, "leave".takeIf { _ -> it.left(place) }).joinToString("+")
    }

    @Test
    fun `logging in somewhere is arriving there`() {
        assertNull(go(Here.UNKNOWN, "hub"))
        assertEquals("enter", go(Here.on("hub", "village"), "hub"))
        assertNull(go(Here.on("hub", "village"), "hub"), "and staying is not")
    }

    @Test
    fun `walking about on an island is neither for a rule about the island`() {
        go(Here.on("hub", "village"), "hub")
        assertEquals("", go(Here.on("hub", "graveyard"), "hub"))
    }

    @Test
    fun `walking between areas is both for the rules about them`() {
        go(Here.on("hub", "village"), "")
        val move = edges.update(Here.on("hub", "graveyard"))!!
        assertTrue(move.left("hub/village"))
        assertTrue(move.entered("hub/graveyard"))
        assertFalse(move.entered("hub/village, hub/graveyard"), "from one place of a rule to another of it")
        assertFalse(move.left("hub/village, hub/graveyard"))
    }

    @Test
    fun `a trip to another island leaves the first one, though the server changes in between`() {
        go(Here.on("hub", "village"), "hub")
        edges.arrived()
        assertNull(go(Here.UNKNOWN, "hub"), "not knowing is not leaving")
        val move = edges.update(Here.on("garden"))!!
        assertTrue(move.left("hub"))
        assertTrue(move.entered("garden"))
    }

    @Test
    fun `another server of the same island is arriving again, and not leaving`() {
        go(Here.on("hub", "village"), "hub")
        edges.arrived()
        assertEquals("enter", go(Here.on("hub", "village"), "hub"))
    }

    @Test
    fun `the sidebar missing a beat takes nobody out of an area`() {
        go(Here.on("hub", "village"), "hub/village")
        assertNull(go(Here.on("hub"), "hub/village"))
        assertNull(go(Here.on("hub", "village"), "hub/village"))
    }

    @Test
    fun `nothing is left behind on another server`() {
        go(Here.on("hub"), "hub")
        edges.reset()
        assertEquals("", go(Here.on("garden"), "hub"))
    }
}
