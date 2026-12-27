package net.trilleo.finder

import net.trilleo.finder.model.BlockSpot
import net.trilleo.finder.model.MenuTitles
import net.trilleo.finder.model.PlaceCommands
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class MenuTitlesTest {
    private fun key(title: String) = MenuTitles.page(title)?.key

    @Test
    fun `reads the page on either side of the name`() {
        assertEquals(PlaceKey(PlaceKind.ENDER_CHEST, 3), key("Ender Chest (3/9)"))
        assertEquals(PlaceKey(PlaceKind.ENDER_CHEST, 2), key("Ender Chest ✦ (2/9)"))
        assertEquals(PlaceKey(PlaceKind.ENDER_CHEST, 1), key("Ender Chest"))
        assertEquals(PlaceKey(PlaceKind.ARMOR_SETS, 2), key("(2/3) Armor Sets"))
        assertEquals(PlaceKey(PlaceKind.ARMOR_SETS, 2), key("Wardrobe (2/2)"))
        assertEquals(PlaceKey(PlaceKind.EQUIPMENT_SETS, 1), key("(1/3) Equipment Sets"))
        assertEquals(PlaceKey(PlaceKind.RIFT_STORAGE, 2), key("Rift Storage (2/2)"))
        assertEquals(PlaceKey(PlaceKind.VAULT), key("Personal Vault"))
    }

    @Test
    fun `reads backpacks by slot and keeps their size`() {
        assertEquals(PlaceKey(PlaceKind.BACKPACK, 2), key("Jumbo Backpack (Slot #2)"))
        assertEquals(PlaceKey(PlaceKind.BACKPACK, 9), key("Small Backpack ✦ (Slot #9)"))
        assertEquals("Small Backpack", MenuTitles.page("Small Backpack ✦ (Slot #9)")?.title)
    }

    @Test
    fun `tells a sack from the menu of all sacks`() {
        assertEquals(PlaceKey(PlaceKind.SACK, name = "Enchanted Agronomy Sack"), key("Enchanted Agronomy Sack"))
        assertNull(key("Sack of Sacks"))
    }

    @Test
    fun `leaves other menus alone`() {
        listOf("SkyBlock Menu", "Storage", "Chest", "Bazaar", "Auction House", "", "Ender Chest (0/9)").forEach { assertNull(key(it), it) }
    }

    @Test
    fun `reads minions but not their recipes`() {
        assertEquals("Redstone Minion", MenuTitles.minion("Redstone Minion XII"))
        assertNull(MenuTitles.minion("Inferno Minion Recipes"))
        assertNull(MenuTitles.minion("Minion Chest"))
    }

    @Test
    fun `finds backpacks that are gone`() {
        assertEquals(4, MenuTitles.missingBackpack("Empty Backpack Slot 4"))
        assertEquals(17, MenuTitles.missingBackpack("Locked Backpack Slot 17"))
        assertNull(MenuTitles.missingBackpack("Backpack Slot 4"))
    }

    @Test
    fun `tells items from buttons`() {
        assertFalse(MenuTitles.holdsItem(PlaceKind.ENDER_CHEST, 8, hasId = true, blank = false))
        assertTrue(MenuTitles.holdsItem(PlaceKind.ENDER_CHEST, 9, hasId = false, blank = false))
        assertFalse(MenuTitles.holdsItem(PlaceKind.BACKPACK, 53, hasId = false, blank = true))
        assertTrue(MenuTitles.holdsItem(PlaceKind.CHEST, 0, hasId = false, blank = true))
        assertFalse(MenuTitles.holdsItem(PlaceKind.ARMOR_SETS, 36, hasId = true, blank = false))
        assertFalse(MenuTitles.holdsItem(PlaceKind.VAULT, 5, hasId = false, blank = false))
        assertTrue(MenuTitles.holdsItem(PlaceKind.MINION, 21, hasId = true, blank = false))
        assertFalse(MenuTitles.holdsItem(PlaceKind.MINION, 19, hasId = true, blank = false))
    }

    @Test
    fun `place keys survive being written`() {
        val keys = PlaceKind.entries.map {
            when {
                it.onIsland -> PlaceKey(it, pos = BlockSpot(12, 70, -5))
                it == PlaceKind.SACK -> PlaceKey(it, name = "Mining Sack")
                else -> PlaceKey(it, 3)
            }
        }
        keys.forEach { assertEquals(it, PlaceKey.decode(it.encode())) }
        listOf("", "chest:1,2", "chest:a,b,c", "backpack:0", "backpack:x", "sack:", "nowhere:1").forEach { assertNull(PlaceKey.decode(it), it) }
    }

    @Test
    fun `opens each place with its own command`() {
        assertEquals("ec 3", PlaceCommands.opening(PlaceKey(PlaceKind.ENDER_CHEST, 3)))
        assertEquals("bp 12", PlaceCommands.opening(PlaceKey(PlaceKind.BACKPACK, 12)))
        assertEquals("wd 2", PlaceCommands.opening(PlaceKey(PlaceKind.ARMOR_SETS, 2)))
        assertEquals("getfromsacks INK_SACK:4 64", PlaceCommands.fromSacks("INK_SACK:4", 64))
        PlaceKind.entries.filter { it.onIsland }.forEach { assertNull(PlaceCommands.opening(PlaceKey(it, pos = BlockSpot(0, 0, 0)))) }
    }

    @Test
    fun `points at the button that leads on`() {
        val sacks = listOf("Large Enchanted Mining Sack", "Large Mining Sack", "Close")
        assertEquals("Large Mining Sack", PlaceCommands.button(PlaceKey(PlaceKind.SACK, name = "Mining Sack"), null, sacks))
        assertEquals("Personal Vault", PlaceCommands.button(PlaceKey(PlaceKind.VAULT), null, listOf("Deposit Coins", "Personal Vault")))
        val second = PlaceKey(PlaceKind.ACCESSORY_BAG, 2)
        assertEquals("Next Page", PlaceCommands.button(second, PlaceKey(PlaceKind.ACCESSORY_BAG, 1), listOf("Next Page", "Close")))
        assertNull(PlaceCommands.button(second, PlaceKey(PlaceKind.QUIVER), listOf("Next Page")))
        assertNull(PlaceCommands.button(second, PlaceKey(PlaceKind.ACCESSORY_BAG, 3), listOf("Next Page")))
    }
}
