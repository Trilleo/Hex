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
        typed: String = "", filter: LocationFilter = LocationFilter.ALL, recent: List<String> = emptyList(), chosen: List<String> = emptyList(), open: Set<String> = emptySet(),
    ) = rows(filter, typed, recent, chosen, open).map { row ->
        when (row) {
            is LocationRow.Heading -> "# ${row.key}"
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
            catalogue().show(open = setOf("hub")), "large ones first",
        )
    }

    @Test
    fun `where the player is comes first`() {
        val shown = catalogue(here = Here.on("dwarven mines", "royal mines")).show(recent = listOf("hub"))
        assertEquals(listOf("# here", "Dwarven Mines", "= royal mines", "# recent", "Hub", "# all"), shown.take(6))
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
        assertEquals(listOf("Hub"), whole.show(open = setOf("hub")).drop(3).take(1))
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
    }

    @Test
    fun `there is no button for a place nobody knows`() {
        assertFalse(LocationFilter.HERE in catalogue().filters)
        assertTrue(LocationFilter.HERE in catalogue(here = Here.on("hub")).filters)
    }
}
