package net.trilleo.picker

import net.trilleo.repo.LiveArea
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.Island
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** What the location picker lists. */
class LocationCatalogueTest {
    private val islands = listOf(
        Island("hub", "Hub", listOf(LiveArea("Village", false), LiveArea("Bank", true), LiveArea("The Graveyard", false))),
        Island("mining_1", "Golemforge", emptyList()),
        Island("mining_3", "Dwarven Mines", listOf(LiveArea("Royal Mines", false))),
        Island("combat_3", "The End", listOf(LiveArea("Dragon's Nest", false))),
    )

    private fun catalogue(areas: Boolean = true, here: Here = Here.UNKNOWN, seen: Map<String, List<LiveArea>> = emptyMap()) =
        LocationCatalogue(islands, areas, here, here.area, { seen[it].orEmpty() })

    private fun LocationCatalogue.show(
        typed: String = "", filter: LocationFilter = LocationFilter.ALL, recent: List<String> = emptyList(), chosen: List<String> = emptyList(),
        open: Set<RowKey<LocationFilter>> = emptySet(),
    ) = rows(filter, typed, recent, chosen, open).map { row ->
        when (row) {
            is LocationRow.Heading -> "# ${row.section.id}"
            is LocationRow.Typed -> "? ${row.value}"
            is LocationRow.Whole -> row.title
            is LocationRow.Part -> (if (row.under) "- " else "= ") + row.title
        }
    }

    @Test
    fun `every island is there, and its areas when asked for`() {
        assertEquals(listOf("Hub", "Golemforge", "Dwarven Mines", "The End"), catalogue().show())
        assertEquals(
            listOf("Hub", "- The Graveyard", "- Village", "- Bank", "Golemforge", "Dwarven Mines", "The End"),
            catalogue().show(open = setOf(RowKey(LocationFilter.ALL, "hub"))), "large ones first",
        )
    }

    @Test
    fun `where the player is comes first`() {
        val shown = catalogue(here = Here.on("dwarven mines", "royal mines")).show(recent = listOf("hub"))
        assertEquals(listOf("# here", "Dwarven Mines", "= royal mines", "# recent", "Hub", "# all"), shown.take(6))
    }

    @Test
    fun `the areas are shown below the line that was clicked and no other`() {
        val all = catalogue(here = Here.on("hub", "village"))
        fun shown(section: LocationFilter) = all.show(recent = listOf("the end", "hub"), open = setOf(RowKey(section, "hub")))
        val areas = listOf("- The Graveyard", "- Village", "- Bank")
        val here = listOf("# here", "Hub")
        val recent = listOf("= village", "# recent", "The End", "Hub")
        val rest = listOf("# all", "Hub")
        val end = listOf("Golemforge", "Dwarven Mines", "The End")
        assertEquals(here + areas + recent + rest + end, shown(LocationFilter.HERE))
        assertEquals(here + recent + areas + rest + end, shown(LocationFilter.RECENT))
        assertEquals(here + recent + rest + areas + end, shown(LocationFilter.ALL))
    }

    @Test
    fun `an island unfolds on the page it is on`() {
        val lately = listOf("the end", "hub")
        for (page in listOf(LocationFilter.RECENT, LocationFilter.CHOSEN)) {
            val open = setOf(RowKey(page, "the end"))
            assertEquals(listOf("The End", "- Dragon's Nest", "Hub"), catalogue().show(filter = page, recent = lately, chosen = lately, open = open))
            assertEquals(listOf("The End", "- Dragon's Nest"), catalogue().show("the end", page, recent = lately, chosen = lately, open = open))
        }
        val renamed = catalogue().show(filter = LocationFilter.RECENT, recent = listOf("gold mine"), open = setOf(RowKey(LocationFilter.RECENT, "golemforge")))
        assertEquals(listOf("Golemforge"), renamed, "without areas there is nothing to unfold")
    }

    @Test
    fun `the page about where the player is lists the areas without unfolding`() {
        val rows = catalogue(here = Here.on("hub", "village")).rows(LocationFilter.HERE, "", emptyList(), emptyList(), setOf(RowKey(LocationFilter.HERE, "hub")))
        assertEquals(listOf("hub", "hub/village", "hub/the graveyard", "hub/bank"), rows.map { it.value })
        assertEquals(0, (rows.first() as LocationRow.Whole).areas)
    }

    @Test
    fun `no two lines have the same key`() {
        val open = LocationFilter.entries.map { RowKey(it, "hub") }.toSet()
        val lately = listOf("hub", "hub/village", "the end")
        for (page in LocationFilter.entries) {
            val keys = catalogue(here = Here.on("hub", "village")).rows(page, "", lately, lately, open).mapNotNull { it.key }
            assertEquals(keys.distinct(), keys)
        }
    }

    @Test
    fun `an area is found without knowing its island`() {
        assertEquals(listOf("= Village"), catalogue().show("village"))
        assertEquals(listOf("= Dragon's Nest"), catalogue().show("dragons nest"))
        assertEquals("= Bank", catalogue().show("hub bank").first())
    }

    @Test
    fun `an island is found by its former name and by a misspelled one`() {
        assertEquals("Golemforge", catalogue().show("gold mine").first())
        assertEquals(listOf("Dwarven Mines", "= Royal Mines", "Golemforge"), catalogue().show("mines").take(3), "once the Gold Mines")
        assertEquals("Dwarven Mines", catalogue().show("dwaven mines").first())
    }

    @Test
    fun `a setting about islands has no areas`() {
        val whole = catalogue(areas = false, here = Here.on("hub", "village"))
        assertNull(whole.currentArea)
        assertEquals("hub", whole.current)
        assertEquals(listOf("# here", "Hub", "# all"), whole.show(recent = listOf("hub/village")).take(3))
        assertEquals(listOf("Hub"), whole.show(open = setOf(RowKey(LocationFilter.ALL, "hub"))).drop(3).take(1))
        assertEquals("? nowhere", whole.show("nowhere/at all").single())
    }

    @Test
    fun `areas that only the sidebar told of are listed with the rest`() {
        val shown = catalogue(seen = mapOf("mining_1" to listOf(LiveArea("Secret Room", false)))).show("secret")
        assertEquals(listOf("= Secret Room"), shown.take(1))
    }

    @Test
    fun `what no list has can still be typed`() {
        assertEquals("? hub/new corner", catalogue().show("Hub/New Corner").last())
        assertFalse(catalogue().show("gold mine").any { it.startsWith("?") }, "a former name is no new place")
        LocationFilter.entries.forEach { page ->
            assertFalse("? village" in catalogue().show("village", page), "an area is no island, and is not taken for one where it is not listed")
        }
    }

    @Test
    fun `there is no button for a place nobody knows`() {
        assertFalse(LocationFilter.HERE in catalogue().filters)
        assertTrue(LocationFilter.HERE in catalogue(here = Here.on("hub")).filters)
    }
}
