package net.trilleo.suggest

import net.trilleo.suggest.context.ChatOffers
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.model.*
import net.trilleo.suggest.outcome.RefusalKind
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** What actually ends up in the list, for situations a Skyblock player is in every day. */
class RankerTest {
    private val now = System.currentTimeMillis()
    private val minute = 60_000L
    private val catalogue = Catalogue(CommandCatalog.read()!!)

    @BeforeEach
    fun setUp() {
        SuggestModel.adopt(ModelData())
        ChatOffers.reset()
        Ranker.lexicon = catalogue
        CommandParser.slotProvider = catalogue::slotsFor
    }

    @AfterEach
    fun tearDown() {
        SuggestModel.adopt(ModelData())
        ChatOffers.reset()
        Ranker.lexicon = Lexicon.Empty
        CommandParser.slotProvider = { _, _ -> null }
    }

    private fun at(island: String, vararg more: Pair<String, String>, server: String = Servers.HYPIXEL) =
        ContextSnapshot(mapOf(ContextSnapshot.SERVER to server, ContextSnapshot.ISLAND to island, *more))

    private fun use(line: String, times: Int, context: ContextSnapshot = at("hub"), ago: Long = 60 * 24 * minute) =
        repeat(times) { SuggestModel.record(CommandParser.parse(line)!!, context, now - ago) }

    private fun rank(typed: String, context: ContextSnapshot = at("hub"), extra: List<String> = emptyList()) =
        Ranker.rank(typed, context, extra, 5, now).map { it.key }

    @Test
    fun `a refused warp is gone from the list and answered with the right one`() {
        use("warp dungeon_hub", 10)
        use("warp dugneon_hub", 1)
        assertTrue("warp dugneon_hub" in rank("warp du"))
        SuggestModel.refuse("warp dugneon_hub", Servers.HYPIXEL, RefusalKind.BAD_ARGUMENT, now, "warp dungeon_hub")
        assertFalse("warp dugneon_hub" in rank("warp du"))
        val answer = Ranker.rank("warp dugneon_hub", at("hub"), emptyList(), 5, now)
        assertEquals("warp dungeon_hub", answer.first().key)
        assertTrue(answer.first().correction)
    }

    @Test
    fun `a refused line stays out even when the server or the catalogue offers it`() {
        SuggestModel.refuse("warp wasteland", Servers.HYPIXEL, RefusalKind.BAD_ARGUMENT, now)
        assertFalse("warp wasteland" in rank("warp waste", extra = listOf("warp wasteland")))
    }

    @Test
    fun `a mistyped command name lists what the right one would have`() {
        use("warp dungeon_hub", 10)
        SuggestModel.refuse("wrap", Servers.HYPIXEL, RefusalKind.UNKNOWN_COMMAND, now, "warp")
        assertEquals("warp dungeon_hub", rank("wrap du").first())
    }

    @Test
    fun `habit follows the island`() {
        use("warp hub", 12, at("dungeon hub"))
        use("sacks", 12, at("dwarven mines"))
        use("pets", 12, at("garden"))
        assertEquals("sacks", rank("", at("dwarven mines")).first())
        assertEquals("pets", rank("", at("garden")).first())
        assertEquals("warp hub", rank("", at("dungeon hub")).first())
    }

    @Test
    fun `letters beat habit`() {
        use("warp hub", 200)
        assertEquals("pets", rank("pet").first())
    }

    @Test
    fun `a clickable invite is the first thing a slash offers`() {
        use("warp hub", 50)
        assertTrue(ChatOffers.accept("/party accept Notch", now - 2_000))
        assertEquals("party accept notch", rank("").first())
        assertEquals("party accept Notch", Ranker.rank("", at("hub"), emptyList(), 5, now).first().text)
        assertFalse("party accept notch" in Ranker.rank("", at("hub"), emptyList(), 5, now + 2 * minute).map { it.key })
    }

    @Test
    fun `one thing is not listed twice under two names`() {
        use("bz", 5)
        val listed = rank("")
        assertTrue("bz" in listed)
        assertFalse("bazaar" in listed)
    }

    @Test
    fun `the way to where you already are is not worth leading with`() {
        use("warp garden", 6, at("hub"))
        use("pets", 5, at("hub"))
        assertTrue(rank("", at("garden")).indexOf("pets") < rank("", at("garden")).indexOf("warp garden").let { if (it < 0) 99 else it })
    }

    @Test
    fun `someone you party with is offered to message`() {
        use("party invite Notch", 6)
        assertEquals("msg notch", rank("msg no").first())
        assertEquals("msg Notch", Ranker.rank("msg no", at("hub"), emptyList(), 5, now).first().text)
    }

    @Test
    fun `another server's lines stay there`() {
        use("warp hub", 20)
        assertEquals(emptyList<String>(), rank("", at("?", server = Servers.SINGLEPLAYER).let {
            ContextSnapshot(mapOf(ContextSnapshot.SERVER to Servers.SINGLEPLAYER))
        }))
    }

    @Test
    fun `the first session is not blank and holds nothing useless`() {
        val listed = rank("")
        assertEquals(5, listed.size)
        assertFalse("warp" in listed)
        assertFalse(listed.any { catalogue.leadsTo(it, "hub") }, listed.toString())
    }

    @Test
    fun `a pin leads and a block never shows`() {
        use("pets", 30)
        use("sacks", 1)
        SuggestModel.setPinned("sacks", true)
        SuggestModel.setBlocked("pets", true)
        val listed = rank("")
        assertEquals("sacks", listed.first())
        assertFalse("pets" in listed)
        assertFalse("pets" in rank("pets", extra = listOf("pets")))
    }

    @Test
    fun `ranking a large model stays well inside a frame`() {
        repeat(1000) { use("cmd$it value$it", 1, at("hub", ContextSnapshot.HELD to "ITEM_$it")) }
        repeat(50) { rank("c") }
        val start = System.nanoTime()
        repeat(50) { rank("c") }
        val each = (System.nanoTime() - start) / 50 / 1_000_000.0
        assertTrue(each < 8.0, "took $each ms")
    }
}
