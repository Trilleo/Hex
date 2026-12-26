package net.trilleo.suggest

import net.trilleo.repo.LiveWarp
import net.trilleo.repo.RepoFixtures
import net.trilleo.repo.SkyblockData
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.model.*
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** The bundled commands with live data laid over them: what is new gets in, and nothing that worked is lost. */
class LiveCommandsTest {
    private val bundled = CommandCatalog.read()!!.commands.single { it.name == "warp" }.places

    /** Live data that agrees with the bundled list, apart from [without] and [plus]. */
    private fun data(without: Set<String> = emptySet(), vararg plus: LiveWarp): SkyblockData {
        val warps = bundled.map { place -> LiveWarp(place.names.filter { it !in without }, place.islands.firstOrNull(), place.islands.isNotEmpty()) }
            .filter { it.names.isNotEmpty() } + plus
        return SkyblockData(warps = warps, warpNames = warps.flatMapTo(HashSet()) { it.names })
    }

    private fun merged(data: SkyblockData): CatalogFile = CommandCatalog.read()!!.also { LiveCommands.merge(it, data) }

    private fun places(data: SkyblockData) = merged(data).commands.single { it.name == "warp" }.places

    @AfterEach
    fun tearDown() {
        Ranker.lexicon = Lexicon.Empty
        SuggestModel.adopt(ModelData())
    }

    private fun rank(catalogue: Lexicon, typed: String): List<String> {
        SuggestModel.adopt(ModelData())
        Ranker.lexicon = catalogue
        val hub = ContextSnapshot(mapOf(ContextSnapshot.SERVER to Servers.HYPIXEL, ContextSnapshot.ISLAND to "hub"))
        return Ranker.rank(typed, hub, emptyList(), 5, System.currentTimeMillis()).map { it.text }
    }

    @Test
    fun `no live data changes nothing`() {
        assertEquals(bundled.map { it.names }, places(SkyblockData.EMPTY).map { it.names })
        assertEquals(bundled.map { it.names }, places(data()).map { it.names })
        assertTrue(places(data()).none { it.doubtful })
    }

    @Test
    fun `a warp nobody told this build about is offered`() {
        val live = data(plus = arrayOf(LiveWarp(listOf("safari"), "critter safari", arrival = true)))
        val catalogue = Catalogue(merged(live), live)
        assertEquals("warp safari", rank(catalogue, "warp sa").first())
        assertTrue(catalogue.leadsTo("warp safari", "critter safari"))
        assertTrue(catalogue.arguments("warp").any { it.form == "critter safari" && it.target == "safari" }, "the island's name leads to it too")
    }

    @Test
    fun `another name for a known place joins that place`() {
        val live = data(plus = arrayOf(LiveWarp(listOf("mines", "dwarves", "newmines"), "dwarven mines", arrival = true)))
        val catalogue = Catalogue(merged(live), live)
        assertEquals(catalogue.canonical("warp mines"), catalogue.canonical("warp newmines"))
        assertEquals(bundled.size, places(live).size)
    }

    @Test
    fun `an island that was renamed answers to both names`() {
        val live = data(plus = arrayOf(LiveWarp(listOf("gold"), "golemforge", arrival = false)))
        val catalogue = Catalogue(merged(live), live)
        assertTrue(catalogue.leadsTo("warp gold", "golemforge"))
        assertTrue(catalogue.leadsTo("warp gold", "gold mine"))
        // A spot within an island is still not the way onto it.
        assertFalse(catalogue.leadsTo("warp forge", "dwarven mines"))
    }

    @Test
    fun `a warp the live list has not heard of sinks but is still there`() {
        val live = data(without = setOf("wasteland", "hub"))
        val catalogue = Catalogue(merged(live), live)
        assertTrue(catalogue.prior("warp wasteland") < catalogue.prior("warp carnival"))
        assertEquals(listOf("warp wasteland"), rank(catalogue, "warp wastel"))
        assertEquals("village", places(live).first().names.first(), "the name that still works leads")
    }

    @Test
    fun `a list that cannot be right is ignored`() {
        val nonsense = SkyblockData(warps = listOf(LiveWarp(listOf("oops"), null, false)), warpNames = setOf("oops", "hub"))
        assertEquals(bundled.map { it.names }, places(nonsense).map { it.names })
    }

    @Test
    fun `no name ends up in two places`() {
        val names = places(data(plus = arrayOf(LiveWarp(listOf("mines", "deeper", "deep"), "dwarven mines", true)))).flatMap { it.names }
        assertEquals(names.size, names.toSet().size)
    }

    // ---- lists out of the repositories -----------------------------------------------------------------

    private val live = Catalogue(CommandCatalog.read()!!, RepoFixtures.data)

    @Test
    fun `items are completed once there is something to go on`() {
        assertEquals(listOf("gfs COAL"), live.completions("gfs co").toList())
        assertEquals("gfs COAL", rank(live, "gfs co").first())
        assertEquals("viewrecipe HYPERION", rank(live, "viewrecipe hyp").first())
        assertEquals("call mismyla", rank(live, "call mis").first())
        assertTrue(live.completions("gfs c").isEmpty())
        assertTrue(live.completions("gfs").isEmpty())
        assertTrue(live.completions("gfs COAL 6").isEmpty(), "the amount is not an item")
        assertTrue(live.completions("warp co").isEmpty())
    }

    @Test
    fun `an item from the sacks wants an amount and a recipe wants nothing`() {
        assertTrue(live.open("gfs coal"))
        assertFalse(live.open("gfs nonsense"))
        assertFalse(live.open("viewrecipe hyperion"))
    }

    @Test
    fun `there are never more of them than can be looked at`() = assertTrue(live.completions("gfs pad").size <= 40)

    // ---- what an item is for ---------------------------------------------------------------------------

    @Test
    fun `an item is what hypixel says it is`() {
        assertEquals("combat", live.kindOf("HYPERION"))
        assertEquals("foraging", live.kindOf("TREECAPITATOR_AXE"))
        assertEquals("travel", live.kindOf("ASPECT_OF_THE_VOID"), "a sword on paper")
        assertNull(live.kindOf("WISE_WITHER_CHESTPLATE"))
    }

    @Test
    fun `an item nobody knows is judged by its id`() {
        val alone = Catalogue(CommandCatalog.read()!!)
        assertEquals("mining", alone.kindOf("TITANIUM_DRILL_9"))
        assertEquals("mining", live.kindOf("TITANIUM_DRILL_9"))
        assertNull(alone.kindOf("COAL"))
    }
}
