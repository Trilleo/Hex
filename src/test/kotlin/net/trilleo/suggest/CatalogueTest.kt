package net.trilleo.suggest

import net.trilleo.suggest.context.ChatCues
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.model.CatalogList
import net.trilleo.suggest.model.Catalogue
import net.trilleo.suggest.model.CommandCatalog
import net.trilleo.suggest.model.Lexicon
import net.trilleo.suggest.model.Weights
import net.trilleo.suggest.outcome.RefusalKind
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** The shipped `commands.json` itself: that it reads, that it is consistent, and that its known mistakes stay gone. */
class CatalogueTest {
    private val file = CommandCatalog.read()!!
    private val catalogue: Lexicon = Catalogue(file)

    @Test
    fun `no command, value or place is listed twice`() {
        val names = file.commands.flatMap { listOf(it.name) + it.aliases }
        assertEquals(names.size, names.toSet().size, "names: ${names.groupBy { it }.filter { it.value.size > 1 }.keys}")
        file.commands.forEach { command ->
            val values = command.values.map { it.lowercase() } + command.places.flatMap { it.names }
            assertEquals(values.size, values.toSet().size, command.name)
            assertTrue(command.open.all { it in values || it == "*" && command.from.isNotEmpty() }, "${command.name} opens something it does not list")
        }
    }

    @Test
    fun `every slot, refusal kind and answer means something`() {
        val slots = file.commands.flatMap { it.slots } + file.subcommands.flatMap { it.slots }
        assertEquals(emptySet<String>(), slots.toSet() - setOf("enum", "player", "text"))
        assertTrue(file.refusals.all { RefusalKind.of(it.kind) != null })
        file.cues.flatMap { it.answers }.forEach { line ->
            assertTrue(line.substringBefore(' ') in catalogue.commands, "nothing called $line")
        }
        file.same.flatten().forEach { assertTrue(catalogue.knows(it), "$it is not a line anyone would be offered") }
        file.commands.filter { it.from.isNotEmpty() }.forEach { assertNotNull(CatalogList.of(it.from), it.from) }
    }

    @Test
    fun `warps hypixel refuses are not offered`() {
        for (bad in listOf("crimson_isle", "the_end", "dwarven_mines", "deep_caverns", "gold_mine", "arena", "magma", "stronghold")) {
            assertFalse(catalogue.knows("warp $bad"), bad)
        }
        for (good in listOf("hub", "dungeon_hub", "isle", "end", "mines", "deep", "gold", "crystals", "park", "nest", "galatea")) {
            assertTrue(catalogue.knows("warp $good"), good)
        }
    }

    @Test
    fun `names for one thing share a canonical line`() {
        assertEquals(catalogue.canonical("bazaar"), catalogue.canonical("bz"))
        assertEquals(catalogue.canonical("warp dungeon_hub"), catalogue.canonical("warp dh"))
        assertEquals(catalogue.canonical("is"), catalogue.canonical("warp home"))
        assertEquals(catalogue.canonical("is"), catalogue.canonical("warp island"))
        assertEquals(catalogue.canonical("hub"), catalogue.canonical("warp village"))
        assertEquals(catalogue.canonical("party kick notch"), catalogue.canonical("p kick notch"))
        assertEquals(catalogue.canonical("party list"), catalogue.canonical("pl"))
        assertNotEquals(catalogue.canonical("warp hub"), catalogue.canonical("warp da"))
        assertEquals("warp nowhere", catalogue.canonical("warp nowhere"))
    }

    @Test
    fun `a way onto an island is told from a spot within one`() {
        assertTrue(catalogue.leadsTo("hub", "hub"))
        assertTrue(catalogue.leadsTo("is", "private island"))
        assertTrue(catalogue.leadsTo("warp nether", "crimson isle"))
        assertFalse(catalogue.leadsTo("warp da", "hub"))
        assertFalse(catalogue.leadsTo("warp forge", "dwarven mines"))
    }

    @Test
    fun `it applies on hypixel and not in singleplayer`() {
        fun on(server: String?) =
            catalogue.appliesTo(ContextSnapshot(if (server == null) emptyMap() else mapOf(ContextSnapshot.SERVER to server)))
        assertTrue(on(Servers.HYPIXEL))
        assertTrue(on(null))
        assertFalse(on(Servers.SINGLEPLAYER))
        assertFalse(on("example.com"))
    }

    @Test
    fun `lines that need more are marked so`() {
        assertTrue(catalogue.open("party invite"))
        assertTrue(catalogue.open("p invite"))
        assertTrue(catalogue.open("warp"))
        assertFalse(catalogue.open("warp hub"))
        assertFalse(catalogue.open("party list"))
    }

    /** Everything the Why screen can name comes from a code, and a code without a name shows as a raw key. */
    @Test
    fun `every code a player can be shown has a name`() {
        val names = javaClass.getResourceAsStream("/assets/hex/lang/en_us.json")!!.reader().readText()
        val kinds = file.itemNames.keys + file.itemCategories.keys + file.itemKinds.keys
        val wanted = kinds.map { "kind.$it" } +
                (file.cues.map { it.tag } + ChatCues.builtinTags).map { "cue.$it" } +
                ContextSnapshot.ALL.map { "context.$it" } + Weights.IDS.map { "signal.$it" } +
                RefusalKind.entries.filter { it.hideMs > 0 }.map { "refusal.${it.name.lowercase()}" }
        assertEquals(emptyList<String>(), wanted.filter { "\"hex.suggest.$it\"" !in names })
    }
}
