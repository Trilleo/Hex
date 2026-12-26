package net.trilleo.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The ranking behind a completing settings field.
 *
 * Testable for the same reason [net.trilleo.notebook.md.NoteBlocksTest] is: [Suggestions] turns a list of
 * strings into a shorter list of strings and touches nothing of Minecraft. What it covers is the part with the
 * interesting edges — the three tiers, and which of them a candidate lands in when it would qualify for
 * several.
 */
class SuggestionsTest {

    private val entities = listOf(
        "minecraft:cave_spider",
        "minecraft:spider",
        "minecraft:zombie",
        "minecraft:zombie_horse",
        "othermod:zombie_king",
    )

    @Test
    fun `a path prefix outranks a match in the middle`() {
        val ranked = Suggestions.rank(entities, "spider")

        // "minecraft:spider" matches on its path; "minecraft:cave_spider" only somewhere inside. Both are
        // offered — dropping the second is what would make searching by a word feel broken.
        assertEquals(listOf("minecraft:spider", "minecraft:cave_spider"), ranked)
    }

    @Test
    fun `a full id prefix matches when the path does not`() {
        assertEquals(
            listOf("minecraft:zombie", "minecraft:zombie_horse"),
            Suggestions.rank(entities, "minecraft:zomb"),
        )
    }

    @Test
    fun `a path prefix outranks another namespace`() {
        assertEquals(
            listOf("minecraft:zombie", "minecraft:zombie_horse", "othermod:zombie_king"),
            Suggestions.rank(entities, "zombie"),
        )
    }

    @Test
    fun `an empty query offers everything, so the vocabulary is browsable`() {
        assertEquals(entities, Suggestions.rank(entities, ""))
        assertEquals(entities, Suggestions.rank(entities, "   "))
    }

    @Test
    fun `case and surrounding space do not matter`() {
        assertEquals(Suggestions.rank(entities, "zombie"), Suggestions.rank(entities, " ZOMBIE "))
    }

    @Test
    fun `a candidate is offered once even when it qualifies twice`() {
        // "minecraft:zombie" starts with its own path prefix and also contains it; landing in two tiers would
        // show it twice and make the arrow keys stop on it twice.
        val ranked = Suggestions.rank(entities, "zombie")

        assertEquals(ranked.distinct(), ranked)
    }

    @Test
    fun `nothing matching yields nothing`() {
        assertTrue(Suggestions.rank(entities, "dragon").isEmpty())
        assertTrue(Suggestions.rank(emptyList(), "zombie").isEmpty())
    }

    @Test
    fun `the limit caps the shortlist`() {
        val many = (1..100).map { "minecraft:mob_$it" }

        assertEquals(3, Suggestions.rank(many, "mob", limit = 3).size)
        assertEquals(Suggestions.LIMIT, Suggestions.rank(many, "mob").size)
    }

    @Test
    fun `a candidate with no namespace is still matched`() {
        // Nothing says a vocabulary has to be namespaced ids; substringAfter leaves such a value whole.
        assertEquals(listOf("tab"), Suggestions.rank(listOf("tab", "escape"), "ta"))
    }

    @Test
    fun `candidates in capitals are found as well`() {
        val items = listOf("ASPECT_OF_THE_VOID", "HYPERION", "minecraft:diamond_hoe")
        assertEquals(listOf("HYPERION"), Suggestions.rank(items, "hyp"))
        assertEquals(listOf("ASPECT_OF_THE_VOID"), Suggestions.rank(items, "void"))
        assertEquals(listOf("minecraft:diamond_hoe"), Suggestions.rank(items, "Diamond"))
    }

    @Test
    fun `the start of a word outranks the middle of one`() {
        val mobs = listOf("Banker Broadjaw", "Lord Jawbus", "Jawless Jawjaw")
        assertEquals(listOf("Jawless Jawjaw", "Lord Jawbus", "Banker Broadjaw"), Suggestions.rank(mobs, "jaw"))
        assertEquals(listOf("Broadjaw's Jaw"), Suggestions.rank(listOf("Broadjaw's Jaw"), "jaw"), "a later word counts")
    }

    @Test
    fun `in a list it is the last value that is being typed`() {
        val islands = listOf("hub", "dwarven mines", "mineshaft")
        assertEquals(listOf("mineshaft", "dwarven mines"), Suggestions.rankInList(islands, "hub, mine"))
        assertEquals(listOf("dwarven mines", "mineshaft"), Suggestions.rankInList(islands, "hub, "), "hub is there already")
        assertEquals(Suggestions.rank(islands, "mine"), Suggestions.rankInList(islands, "mine"))

        assertEquals("hub, mineshaft", Suggestions.pickInList("hub, mine", "mineshaft"))
        assertEquals("hub, mineshaft", Suggestions.pickInList("hub,mine", "mineshaft"))
        assertEquals("mineshaft", Suggestions.pickInList("mine", "mineshaft"))
        assertEquals("hub, mineshaft", Suggestions.pickInList("hub, mineshaft", "mineshaft"), "taking it twice changes nothing")
    }
}
