package net.trilleo.skyblock

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class IslandListTest {
    @Test
    fun `one name reads as it always has`() {
        assertEquals("dwarven mines", IslandList.normalize(" Dwarven Mines "))
        assertTrue(IslandList.allows("dwarven mines", "dwarven mines"))
        assertFalse(IslandList.allows("dwarven mines", "mines"))
    }

    @Test
    fun `several names are any of them`() {
        val list = IslandList.normalize("Dwarven Mines,mineshaft ,, dwarven mines")
        assertEquals("dwarven mines, mineshaft", list)
        assertTrue(IslandList.allows(list, "mineshaft"))
        assertFalse(IslandList.allows(list, "hub"))
    }

    @Test
    fun `no name is anywhere, and not knowing where is nowhere`() {
        assertTrue(IslandList.allows("", null))
        assertFalse(IslandList.allows("hub", null))
        assertEquals("", IslandList.normalize(" , "))
    }
}
