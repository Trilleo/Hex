package net.trilleo.skyblock

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Every place a setting can hold, and whether the player is in it. */
class LocationValueTest {

    // ---- what older versions saved ---------------------------------------------------------------------

    @Test
    fun `one name reads as it always has`() {
        assertEquals("dwarven mines", LocationValue.normalize(" Dwarven Mines "))
        assertTrue(LocationValue.allows("dwarven mines", Here.on("dwarven mines")))
        assertFalse(LocationValue.allows("dwarven mines", Here.on("mines")))
    }

    @Test
    fun `several names are any of them`() {
        val list = LocationValue.normalize("Dwarven Mines,mineshaft ,, dwarven mines")
        assertEquals("dwarven mines, mineshaft", list)
        assertEquals(list, LocationValue.normalize(list), "normalizing twice changes nothing")
        assertTrue(LocationValue.allows(list, Here.on("mineshaft")))
        assertFalse(LocationValue.allows(list, Here.on("hub")))
    }

    @Test
    fun `no name is anywhere, and not knowing where is nowhere`() {
        assertTrue(LocationValue.allows("", Here.UNKNOWN))
        assertFalse(LocationValue.allows("hub", Here.UNKNOWN))
        assertFalse(LocationValue.isIn("", Here.on("hub")), "unless being somewhere is the whole point")
        assertEquals("", LocationValue.normalize(" , "))
    }

    @Test
    fun `an island that was renamed is still the same one`() {
        assertTrue(LocationValue.allows("gold mine", Here.on("golemforge")))
        assertTrue(LocationValue.allows("galatea", Here.on("moonglade marsh")))
        assertTrue(LocationValue.allows("moonglade marsh", Here.on("galatea")))
        assertTrue(LocationValue.allows("spiders den", Here.on("spider's den")))
        assertFalse(LocationValue.allows("gold mine", Here.on("deep caverns")))
    }

    @Test
    fun `an island nobody has heard of still works by its name`() {
        assertTrue(LocationValue.allows("some new place", Here.on("some new place")))
        assertFalse(LocationValue.allows("some new place", Here.on("another new place")))
    }

    @Test
    fun `a rule for an area by its bare name works where only the sidebar can tell`() {
        assertTrue(LocationValue.allows("village", Here.on(null, "village")))
    }

    // ---- areas -----------------------------------------------------------------------------------------

    @Test
    fun `an area is of its island`() {
        val village = LocationValue.normalize("Hub / Village")
        assertEquals("hub/village", village)
        assertTrue(LocationValue.allows(village, Here.on("hub", "village")))
        assertFalse(LocationValue.allows(village, Here.on("hub", "graveyard")))
        assertFalse(LocationValue.allows(village, Here.on("the rift", "village")))
        assertFalse(LocationValue.allows(village, Here.on("hub")))
        assertTrue(LocationValue.allows(village, Here.on(null, "village")), "while Hypixel has not said which island it is")
    }

    @Test
    fun `an area that ends like another is not it`() {
        assertFalse(LocationValue.allows("dwarven mines/mines", Here.on("dwarven mines", "royal mines")))
        assertFalse(LocationValue.allows("dwarven mines/royal mines", Here.on("dwarven mines", "mines")))
    }

    @Test
    fun `a slash with nothing behind it is the whole island`() {
        assertEquals("hub", LocationValue.normalize("hub/"))
        assertEquals("", LocationValue.normalize("/village"))
    }

    @Test
    fun `presence knows when it cannot tell`() {
        assertEquals(true, LocationValue.presence("hub", Here.on("hub")))
        assertEquals(false, LocationValue.presence("hub", Here.on("garden")))
        assertNull(LocationValue.presence("hub", Here.UNKNOWN))
        assertNull(LocationValue.presence("hub/village", Here.on("hub")), "somewhere on it")
        assertEquals(false, LocationValue.presence("hub/village", Here.on("garden")), "certainly not there")
        assertEquals(true, LocationValue.presence("hub/village, garden", Here.on("garden")))
    }

    // ---- showing it ------------------------------------------------------------------------------------

    @Test
    fun `a place is shown by the name it has today`() {
        assertEquals("Golemforge", LocationValue.title("gold mine"))
        assertEquals("Village (Hub)", LocationValue.title("hub/village"))
        assertEquals("Spider's Den", LocationValue.title("spider's den"))
        assertEquals("Some New Place", LocationValue.title("some new place"))
    }

    @Test
    fun `two spellings of a place are one`() {
        assertTrue(LocationValue.same("gold mine", "golemforge"))
        assertTrue(LocationValue.same("gold mine/x", "golemforge/x"))
        assertFalse(LocationValue.same("hub", "hub/village"))
    }
}
