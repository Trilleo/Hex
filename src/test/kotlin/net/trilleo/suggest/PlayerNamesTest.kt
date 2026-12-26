package net.trilleo.suggest

import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.OnlinePlayers
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.model.*
import net.trilleo.suggest.outcome.RefusalKind
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Completing the names of players: where they are read from, and where they are offered. */
class PlayerNamesTest {
    private val now = System.currentTimeMillis()
    private val catalogue = Catalogue(CommandCatalog.read()!!)
    private val here = ContextSnapshot(mapOf(ContextSnapshot.SERVER to Servers.HYPIXEL, ContextSnapshot.ISLAND to "hub"))
    private val lobby = listOf("Alexandra", "Benny", "Grumm", "Notch", "Stella", "Steve")

    @BeforeEach
    fun setUp() {
        SuggestModel.adopt(ModelData())
        Ranker.lexicon = catalogue
        CommandParser.slotProvider = catalogue::slotsFor
        People.online = { lobby }
    }

    @AfterEach
    fun tearDown() {
        SuggestModel.adopt(ModelData())
        Ranker.lexicon = Lexicon.Empty
        CommandParser.slotProvider = { _, _ -> null }
        People.online = { emptyList() }
    }

    private fun rank(typed: String, asking: Boolean = false) =
        Ranker.rank(typed, here, emptyList(), 100, now, window = 5, asking = asking).map { it.text }

    @Test
    fun `players are read out of the lines skyblock writes them in`() {
        assertEquals("Notch", OnlinePlayers.named("[212] Notch"))
        assertEquals("Notch", OnlinePlayers.named(" [7] Notch ♲"))
        assertEquals("jeb_", OnlinePlayers.named("[401] [MVP++] jeb_ ⚔ (Mage XXXI)"))
        for (line in listOf("Players (24)", "Area: Hub", "[Lvl 100] Golden Dragon", "", "Gems: 1,204", "[212] ", "[212] no-name")) {
            assertNull(OnlinePlayers.named(line), line)
        }
    }

    @Test
    fun `the entries the list is padded with are nobody`() {
        assertTrue(OnlinePlayers.isFiller("!A-a"))
        assertTrue(OnlinePlayers.isFiller("!D-t"))
        assertFalse(OnlinePlayers.isFiller("Notch"))
        assertFalse(OnlinePlayers.isFiller("!Notch"))
    }

    @Test
    fun `party shows names beside its subcommands and holds all of them further down`() {
        val listed = rank("party ")
        assertEquals("party invite", listed.first())
        assertEquals(2, listed.take(5).count { it.removePrefix("party ") in lobby }, listed.take(5).toString())
        assertTrue(lobby.all { "party $it" in listed }, listed.toString())
        assertTrue("party kickoffline" in listed)
        assertEquals(listed.size, listed.toSet().size)
    }

    @Test
    fun `someone known comes before a stranger`() {
        repeat(4) { SuggestModel.record(CommandParser.parse("msg Steve hi")!!, here, now - 86_400_000) }
        assertEquals("party Steve", rank("party ").first { it.removePrefix("party ") in lobby })
    }

    @Test
    fun `every command that takes a player offers the ones who are here`() {
        assertEquals(listOf("party Stella", "party Steve"), rank("party st").take(2))
        assertEquals(listOf("party invite Stella", "party invite Steve"), rank("party invite St").take(2))
        assertEquals(listOf("visit Notch"), rank("visit no").take(1))
        assertEquals(lobby.map { "msg $it" }, rank("msg "))
        assertEquals(lobby.map { "boop $it" }, rank("boop "))
        assertTrue(rank("warp ").none { line -> lobby.any { it in line } })
        assertEquals(emptyList<String>(), rank("party chat ").filter { line -> lobby.any { it in line } })
    }

    @Test
    fun `a message gets names only when asked`() {
        assertTrue(rank("pc hello St").isEmpty())
        assertEquals(listOf("pc hello Stella", "pc hello Steve"), rank("pc hello St", asking = true))
        assertEquals(listOf("msg Notch have you seen Benny"), rank("msg Notch have you seen b", asking = true))
    }

    @Test
    fun `a name straight after party is a name, for privacy as well`() {
        assertEquals("party notch", CommandParser.parse("party Notch")!!.key)
        assertEquals("party", CommandParser.parse("party Notch", learnPlayerNames = false)!!.key)
        assertEquals("party list", CommandParser.parse("party list", learnPlayerNames = false)!!.key)
        assertEquals("party poll", CommandParser.parse("party poll Which one", learnPlayerNames = false)!!.key.substringBefore(" which"))
        assertEquals("notch", People.nameIn("party notch"))
        assertNull(People.nameIn("party warp"))
    }

    @Test
    fun `seeing a player disproves that there is no such player`() {
        SuggestModel.refuse("msg notch", Servers.HYPIXEL, RefusalKind.NO_PLAYER, now)
        SuggestModel.refuse("msg herobrine", Servers.HYPIXEL, RefusalKind.NO_PLAYER, now)
        assertTrue("msg Notch" in rank("msg no"))
        assertTrue(rank("msg hero").isEmpty())
        SuggestModel.refuse("msg steve", Servers.HYPIXEL, RefusalKind.BY_HAND, now)
        assertFalse("msg Steve" in rank("msg st"))
    }
}
