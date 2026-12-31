package net.trilleo.picker

import net.trilleo.finder.model.ItemFace
import net.trilleo.finder.model.PlaceKey
import net.trilleo.finder.model.PlaceKind
import net.trilleo.finder.model.StoredItem
import net.trilleo.finder.model.StoredPlace
import net.trilleo.repo.ItemIndex
import net.trilleo.repo.RepoFixtures
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** What the item picker lists. */
class ItemCatalogueTest {
    private val a = "aaaaaaaa-0000-4000-8000-000000000001"
    private val b = "bbbbbbbb-0000-4000-8000-000000000002"

    private fun item(id: String, name: String, uuid: String? = null, count: Int = 1) = StoredItem(ItemFace(id, name), 0, count, uuid)

    private val places = listOf(
        StoredPlace(
            PlaceKey(PlaceKind.ENDER_CHEST, 1),
            listOf(item("HYPERION", "Withered Hyperion", a), item("HYPERION", "Heroic Hyperion", b), item("COAL", "Coal", count = 64)), 0,
        ),
        StoredPlace(PlaceKey(PlaceKind.INVENTORY), listOf(item("HYPERION", "Heroic Hyperion", b), item("COAL", "Coal", count = 3)), 0),
    )
    private val vanilla = listOf("minecraft:stone" to "Stone", "minecraft:coal" to "Coal", "minecraft:diamond_hoe" to "Diamond Hoe")

    private fun catalogue(scope: ItemScope = ItemScope.KINDS_AND_COPIES, live: Boolean = true, vanilla: List<Pair<String, String>> = emptyList()) =
        ItemCatalogue(if (live) RepoFixtures.data.items else ItemIndex.EMPTY, places, scope, vanilla = vanilla)

    private fun ItemCatalogue.show(
        typed: String = "", filter: ItemFilter = ItemFilter.ALL, recent: List<String> = emptyList(), chosen: List<String> = emptyList(),
        open: Set<RowKey<ItemFilter>> = emptySet(),
    ) = rows(filter, typed, recent, chosen, open).map { row ->
        when (row) {
            is ItemRow.Heading -> "# ${row.section.id}"
            is ItemRow.Typed -> "? ${row.value}"
            is ItemRow.Copy -> (if (row.under) "- " else "= ") + row.copy.face.name
            is ItemRow.Kind -> row.value + (row.owned?.let { " x${it.count}" } ?: "")
        }
    }

    @Test
    fun `an empty box shows what was chosen lately and then everything by name`() {
        val shown = catalogue().show(recent = listOf("COAL"))
        assertEquals(listOf("# recent", "COAL x67", "# all"), shown.take(3))
        assertEquals("ASPECT_OF_THE_VOID", shown[3])
        assertTrue("HYPERION x2" in shown)
    }

    @Test
    fun `what the player has comes first, and is not listed twice`() {
        assertEquals(listOf("# owned", "HYPERION x2"), catalogue().show("hyper").take(2))
        assertEquals(1, catalogue().show("hyper").count { it.startsWith("HYPERION") })
    }

    @Test
    fun `a whole name comes before the player's items that merely have it in theirs`() {
        val coal = listOf(StoredPlace(PlaceKey(PlaceKind.INVENTORY), listOf(item("ENCHANTED_COAL", "Enchanted Coal", count = 64)), 0))
        val shown = ItemCatalogue(RepoFixtures.data.items, coal, ItemScope.KINDS_AND_COPIES).show("coal")
        assertEquals(listOf("COAL", "# owned", "ENCHANTED_COAL x64"), shown)
    }

    @Test
    fun `a copy that was moved is in one place only`() {
        val shown = catalogue().show("hyper", open = setOf(RowKey(ItemFilter.ALL, "HYPERION")))
        assertEquals(listOf("# owned", "HYPERION x2", "- Heroic Hyperion", "- Withered Hyperion"), shown.take(4), "the one at hand first")
    }

    @Test
    fun `the copies are shown below the line that was clicked and no other`() {
        val copies = listOf("- Heroic Hyperion", "- Withered Hyperion")
        fun shown(section: ItemFilter) = catalogue().show(recent = listOf("HYPERION", "COAL"), open = setOf(RowKey(section, "HYPERION")))
        val recent = shown(ItemFilter.RECENT)
        assertEquals(listOf("# recent", "HYPERION x2") + copies + listOf("COAL x67", "# all"), recent.take(6))
        assertEquals(copies.size, recent.count { it.startsWith("-") })
        val all = shown(ItemFilter.ALL)
        assertEquals(listOf("# recent", "HYPERION x2", "COAL x67", "# all"), all.take(4))
        assertEquals(listOf("HYPERION x2") + copies, all.drop(4).dropWhile { it != "HYPERION x2" }.take(3))
        for (page in listOf(ItemFilter.RECENT, ItemFilter.CHOSEN)) {
            val lately = listOf("HYPERION", "COAL")
            assertEquals(listOf("HYPERION x2") + copies + "COAL x67", catalogue().show(filter = page, recent = lately, chosen = lately, open = setOf(RowKey(page, "HYPERION"))))
        }
    }

    @Test
    fun `no two lines have the same key`() {
        val open = ItemFilter.entries.map { RowKey(it, "HYPERION") }.toSet()
        val lately = listOf("HYPERION", "uuid:$a|Withered Hyperion", "COAL")
        for (page in ItemFilter.entries) for (typed in listOf("", "hyperion", "coal", "pet")) {
            val keys = catalogue(vanilla = vanilla).rows(page, typed, lately, lately, open).mapNotNull { it.key }
            assertEquals(keys.distinct(), keys, "$page, $typed")
        }
    }

    @Test
    fun `an item is found by what the player's own copy is called`() {
        assertTrue("HYPERION x2" in catalogue().show("withered"))
    }

    @Test
    fun `a setting that can't tell copies apart does not offer any`() {
        val kinds = catalogue(ItemScope.KINDS)
        assertFalse(kinds.show("hyper", open = setOf(RowKey(ItemFilter.ALL, "HYPERION"))).any { it.startsWith("-") })
        assertEquals(emptyList<String>(), kinds.show(filter = ItemFilter.RECENT, recent = listOf("uuid:$a|Withered Hyperion")))
    }

    @Test
    fun `a setting about single copies offers nothing else`() {
        val copies = catalogue(ItemScope.COPIES)
        assertEquals(listOf("= Heroic Hyperion", "= Withered Hyperion"), copies.show())
        assertEquals(listOf("= Withered Hyperion"), copies.show("wither"))
        assertEquals(listOf(ItemFilter.OWNED), copies.filters)
    }

    @Test
    fun `filters go by what an item is`() {
        assertEquals(listOf("ASPECT_OF_THE_VOID", "HYPERION x2"), catalogue().show(filter = ItemFilter.WEAPONS))
        assertEquals(listOf("GOLDEN_DRAGON;4"), catalogue().show(filter = ItemFilter.PETS))
        assertEquals(listOf("WISE_WITHER_CHESTPLATE"), catalogue().show(filter = ItemFilter.ARMOR))
        assertEquals(listOf("COAL x67", "HYPERION x2"), catalogue().show(filter = ItemFilter.OWNED))
        val sorted = RepoFixtures.data.items.all
        ItemFilter.entries.filter { it.ordinal in ItemFilter.WEAPONS.ordinal..ItemFilter.OTHER.ordinal }
            .flatMap { filter -> sorted.filter(filter::covers).map { it.id } }.let { assertEquals(sorted.map { it.id }.toSet(), it.toSet()) }
    }

    @Test
    fun `what no list has can still be typed`() {
        assertEquals("? BRAND_NEW_SWORD", catalogue().show("brand new sword").last())
        assertFalse(catalogue().show("hyperion").any { it.startsWith("?") }, "but not what is already there")
        assertFalse(catalogue().show("minecraft:stone").any { it.startsWith("?") }, "nor what the setting does not take")
        assertTrue(catalogue().show("pet").contains("PET"), "any pet")
    }

    @Test
    fun `Minecraft's items are there for the settings that take them`() {
        val both = catalogue(vanilla = vanilla)
        assertEquals(listOf("# vanilla", "minecraft:coal"), both.show("coal").takeLast(3).filter { !it.startsWith("?") }.takeLast(2))
        assertEquals(listOf("minecraft:stone", "minecraft:coal", "minecraft:diamond_hoe"), both.show(filter = ItemFilter.VANILLA))
        assertFalse(ItemFilter.VANILLA in catalogue().filters)
    }

    @Test
    fun `without live data the player's own items remain`() {
        val offline = catalogue(live = false)
        assertEquals(listOf(ItemFilter.ALL, ItemFilter.RECENT, ItemFilter.OWNED, ItemFilter.CHOSEN), offline.filters)
        assertEquals(listOf("# owned", "HYPERION x2"), offline.show("hyper").take(2))
        assertEquals(listOf("COAL x67", "HYPERION x2"), offline.show(filter = ItemFilter.OWNED))
    }

    @Test
    fun `what is chosen can be looked through whatever has become of it`() {
        val chosen = listOf("uuid:$a|Old Name", "uuid:cccccccc-0000-4000-8000-000000000003|Sold Sword", "GONE_ITEM")
        assertEquals(
            listOf("= Withered Hyperion", "uuid:cccccccc-0000-4000-8000-000000000003|Sold Sword", "GONE_ITEM"),
            catalogue().show(filter = ItemFilter.CHOSEN, chosen = chosen),
        )
    }
}
