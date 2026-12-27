package net.trilleo.finder

import net.trilleo.finder.model.SackChange
import net.trilleo.finder.model.SackEntry
import net.trilleo.finder.model.SackText
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class SackTextTest {

    @Test
    fun `reads an ordinary item`() {
        val lore = listOf("Item ID: minecraft:cobblestone", "", "Stored: 28,183/60.5k", "", "Click to pickup!")
        assertEquals(listOf(SackEntry("COBBLESTONE", "Cobblestone", 28_183)), SackText.entries("COBBLESTONE", "Cobblestone", lore))
        assertEquals(0, SackText.entries("COAL", "Coal", listOf("Stored: 0/2,240")).single().count)
    }

    @Test
    fun `reads every quality of a gemstone`() {
        val lore = listOf(" Rough: 78,999 (78,999)", " Flawed: 12 (960)", " Fine: 0 (0)")
        val expected = listOf(
            SackEntry("ROUGH_JADE_GEM", "Rough Jade Gemstone", 78_999),
            SackEntry("FLAWED_JADE_GEM", "Flawed Jade Gemstone", 12),
            SackEntry("FINE_JADE_GEM", "Fine Jade Gemstone", 0),
        )
        assertEquals(expected, SackText.entries(null, "☘ Jade Gemstones", lore))
        assertEquals(expected.take(1), SackText.entries("ROUGH_JADE_GEM", "☘ Rough Jade Gemstone", listOf(" Amount: 78,999")))
    }

    @Test
    fun `reads each level of a rune`() {
        val entries = SackText.entries("RUNE", "◆ Blood Rune", listOf(" I: 3/64", " II: 0/64", " III: 1/64"))
        assertEquals(listOf("Blood Rune I" to 3, "Blood Rune II" to 0, "Blood Rune III" to 1), entries.map { it.name to it.count })
    }

    @Test
    fun `finds nothing in a button`() {
        assertTrue(SackText.entries(null, "Insert inventory", listOf("Inserts your inventory", "Click to put items in!")).isEmpty())
        assertTrue(SackText.entries(null, "Close", emptyList()).isEmpty())
    }

    @Test
    fun `reads what a message says when hovered`() {
        val added = "Added items:\n  +14 Cobblestone (Mining Sack)\n  +1,200 Rough Jade Gemstone (Gemstones Sack)\n\nThis message can be disabled in the settings."
        val removed = "Removed items:\n  -11 Fish Bait (Bait Sack, Fishing Sack)"
        val message = SackText.message("[Sacks] +1,214 items, -11 items. (Last 8s.)", listOf(added, added, removed))
        assertEquals(
            listOf(
                SackChange(14, "Cobblestone", listOf("Mining Sack")),
                SackChange(1200, "Rough Jade Gemstone", listOf("Gemstones Sack")),
                SackChange(-11, "Fish Bait", listOf("Bait Sack", "Fishing Sack")),
            ),
            message.changes,
        )
        assertEquals(8000, message.windowMillis)
        assertFalse(message.cutShort)
    }

    @Test
    fun `notices what a message left out`() {
        val hover = "Added items:\n  +14 Cobblestone (Mining Sack)\n  +60 other items"
        val message = SackText.message("[Sacks] +74 items. (Last 5s.)", listOf(hover))
        assertEquals(1, message.changes.size)
        assertTrue(message.cutShort)
    }

    @Test
    fun `only takes sack messages for sack messages`() {
        assertTrue(SackText.isMessage("[Sacks] +14 items. (Last 5s.)"))
        assertFalse(SackText.isMessage("Party > Someone: [Sacks] +14 items."))
    }

    @Test
    fun `reads the answers to getfromsacks`() {
        assertEquals(10 to "Wheat", SackText.moved("Moved 10 Wheat from your Sacks to your inventory."))
        assertEquals(2240 to "Rough Jade Gemstone", SackText.moved("Moved 2,240 ☘ Rough Jade Gemstone from your Sacks to your inventory."))
        assertEquals("Compost", SackText.noneLeft("You have no Compost in your Sacks!"))
        assertNull(SackText.moved("You have no Compost in your Sacks!"))
        assertNull(SackText.noneLeft("You have no unclaimed rewards!"))
    }

    @Test
    fun `reads short numbers`() {
        assertEquals(60_500, SackText.number("60.5k"))
        assertEquals(1_200_000, SackText.number("1.2M"))
        assertEquals(Int.MAX_VALUE, SackText.number("90b"))
        assertNull(SackText.number("lots"))
        assertNull(SackText.number(""))
    }
}
