package net.trilleo.finder

import net.trilleo.finder.model.BlockSpot
import net.trilleo.finder.model.FinderIndex
import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.PlaceGroup
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.StoredItem
import net.trilleo.finder.model.StoredPlace
import net.trilleo.skyblock.item.Upgrades
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class FinderIndexTest {
    private val chest = PlaceKey(PlaceKind.CHEST, pos = BlockSpot(1, 70, 1))
    private val ender = PlaceKey(PlaceKind.ENDER_CHEST, 1)
    private val pack = PlaceKey(PlaceKind.BACKPACK, 3)

    private fun item(id: String, name: String, count: Int = 1, uuid: String? = null, detail: String = "", lore: List<String> = emptyList()) =
        StoredItem(ItemFace(id, name, detail, lore), 0, count, uuid)

    private fun index(vararg places: StoredPlace, carried: Set<String> = emptySet()) =
        FinderIndex(places.toList(), carried, words) { it.label.ifEmpty { "${it.key.kind.id.replace('_', ' ')} ${it.key.page}" } }

    private val words = FinderIndex.Words(
        nameOf = { mapOf("HYPERION" to "Hyperion", "SHARPNESS;7" to "Sharpness VII")[it] },
        upgrades = { if (it.recombobulated) "recombobulated" else "" },
    )

    private val stocked = index(
        StoredPlace(
            chest,
            listOf(
                item("ENCHANTED_COAL", "Enchanted Coal", 64), item("COAL", "Coal", 64), item("COAL", "Coal", 32),
                item("COAL_BLOCK", "Block of Coal", 5),
            ),
            0, label = "Mining mats",
        ),
        StoredPlace(
            ender,
            listOf(
                item("ASPECT_OF_THE_VOID", "Heroic Aspect of the Void", uuid = "a", lore = listOf("Damage: +120", "Ability: Instant Transmission")),
                item("ENCHANTED_BOOK", "Enchanted Book", detail = "Sharpness VII"),
                item("ENCHANTED_BOOK", "Enchanted Book", detail = "Growth VI"),
                item("WISE_WITHER_CHESTPLATE", "Storm's Chestplate", uuid = "b"),
            ),
            0,
        ),
        StoredPlace(pack, listOf(item("COAL", "Coal", 10)), 0),
    )

    private fun names(typed: String, group: PlaceGroup? = null) = stocked.search(typed, group).map { it.face.detail.ifEmpty { it.face.name } }

    @Test
    fun `the item itself comes before what merely has it in its name`() {
        assertEquals(listOf("Coal", "Coal", "Block of Coal", "Enchanted Coal"), names("coal"))
    }

    @Test
    fun `stacks in one place are one result and know the total`() {
        val coal = stocked.search("coal").take(2)
        // The backpack is a command away, so it comes before the chest.
        assertEquals(listOf(pack, chest), coal.map { it.place.key })
        assertEquals(listOf(10L, 96L), coal.map { it.count })
        assertTrue(coal.all { it.total == 106L && it.places == 2 })
    }

    @Test
    fun `finds by initials, id, enchantment, tooltip and without apostrophes`() {
        assertEquals("Heroic Aspect of the Void", names("aspect void").first())
        assertEquals("Heroic Aspect of the Void", names("aotv").first())
        assertEquals("Storm's Chestplate", names("storms chest").first())
        assertEquals("Storm's Chestplate", names("wise wither").first())
        assertEquals(listOf("Sharpness VII"), names("sharpness"))
        assertEquals(listOf("Heroic Aspect of the Void"), names("instant transmission"))
    }

    @Test
    fun `the name of a chest finds what is in it`() {
        assertEquals(3, names("mining mats").size)
        assertEquals(listOf("Coal"), names("backpack 3"))
    }

    @Test
    fun `a slip only counts when nothing else matches`() {
        assertEquals(listOf("Storm's Chestplate"), names("chesplate"))
        assertEquals(listOf("Sharpness VII"), names("sharpnes"))
        assertTrue(names("zzzzzz").isEmpty())
    }

    @Test
    fun `narrows to a group`() {
        assertEquals(listOf("Coal"), names("coal", PlaceGroup.STORAGE))
        assertEquals(listOf(PlaceGroup.ISLAND, PlaceGroup.STORAGE), stocked.groups)
        assertEquals(8, names("").size)
    }

    @Test
    fun `what the player carries is not in storage any more`() {
        val inventory = StoredPlace(PlaceKey(PlaceKind.INVENTORY), listOf(item("HYPERION", "Hyperion", uuid = "h")), 0)
        val found = index(StoredPlace(ender, listOf(item("HYPERION", "Hyperion", uuid = "h")), 0), inventory, carried = setOf("h")).search("hyperion")
        assertEquals(listOf(PlaceKind.INVENTORY), found.map { it.place.key.kind })
    }

    @Test
    fun `an item is the same item whatever was done to it`() {
        fun blade(name: String, uuid: String, upgrades: Upgrades) =
            StoredItem(ItemFace("HYPERION", name, upgrades = upgrades), 0, 1, uuid)

        val stocked = index(
            StoredPlace(ender, listOf(blade("Heroic Hyperion", "a", Upgrades("heroic", stars = 5)), blade("Hyperion", "b", Upgrades.NONE)), 0),
            StoredPlace(
                pack, listOf(blade("Hyperion", "c", Upgrades(recombobulated = true)), item("HYPERION_SKIN", "Hyperion Skin", uuid = "d")), 0,
            ),
        )
        val found = stocked.search("hyperion")
        assertEquals(listOf("Hyperion", "Hyperion", "Heroic Hyperion", "Hyperion Skin"), found.map { it.face.name })
        assertEquals(listOf(3L, 3L, 3L, 1L), found.map { it.total })
        assertEquals(listOf(2, 2, 2, 1), found.map { it.places })
        assertEquals(3, stocked.byType.getValue("HYPERION").size)
        assertEquals(listOf("c"), stocked.search("recombobulated").map { it.items.single().uuid })
    }

    @Test
    fun `an emptied sack entry is not a result`() {
        assertTrue(index(StoredPlace(PlaceKey(PlaceKind.SACK, name = "Mining Sack"), listOf(item("COAL", "Coal", 0)), 0)).isEmpty)
    }
}
