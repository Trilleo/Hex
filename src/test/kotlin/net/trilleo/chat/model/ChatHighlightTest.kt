package net.trilleo.chat.model

import net.trilleo.skyblock.Here
import net.trilleo.skyblock.LocationValue
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * The matching decisions a rule makes on its own, before anything of Minecraft is involved.
 *
 * [ChatHighlight] holds one component-building method, and nothing here calls it — the rest is string and enum
 * comparison, which is exactly the part worth pinning down: these three predicates are consulted on every chat
 * line, and each of them has an edge that is easy to get quietly wrong.
 */
class ChatHighlightTest {

    private fun rule(block: ChatHighlight.() -> Unit) = ChatHighlight().apply(block)

    // ---- text --------------------------------------------------------------------------------------------

    @Test
    fun `matching ignores capitals unless asked not to`() {
        val loose = rule { text = "Drop" }
        assertEquals(10, loose.indexIn("you got a drop!", 0))

        val strict = rule { text = "Drop"; caseSensitive = true }
        assertEquals(-1, strict.indexIn("you got a drop!", 0))
        assertEquals(10, strict.indexIn("you got a Drop!", 0))
    }

    @Test
    fun `an empty text never matches`() {
        // A half-typed rule in the editor must not claim every line in chat for the keystroke between d and drop.
        assertEquals(-1, rule { text = "" }.indexIn("anything at all", 0))
    }

    @Test
    fun `searching resumes past the previous hit`() {
        val r = rule { text = "ha" }
        val first = r.indexIn("ha ha ha", 0)
        val second = r.indexIn("ha ha ha", first + 2)

        assertEquals(0, first)
        assertEquals(3, second)
        assertEquals(6, r.indexIn("ha ha ha", second + 2))
        assertEquals(-1, r.indexIn("ha ha ha", 8))
    }

    // ---- islands -----------------------------------------------------------------------------------------

    private fun places(text: String) = rule { islands = LocationValue.normalize(text) }

    @Test
    fun `no island means anywhere, including an island that is not known yet`() {
        assertTrue(places("").appliesAt(Here.on("hub")))
        assertTrue(places("").appliesAt(Here.UNKNOWN))
    }

    @Test
    fun `a restricted rule takes any place in its list`() {
        val r = places("Hub, Dwarven Mines, The End/Dragon's Nest")

        assertTrue(r.appliesAt(Here.on("hub")))
        assertTrue(r.appliesAt(Here.on("dwarven mines", "royal mines")))
        assertTrue(r.appliesAt(Here.on("the end", "dragon's nest")))
        assertFalse(r.appliesAt(Here.on("the end", "void sepulture")))
    }

    @Test
    fun `a restricted rule declines an island it cannot see`() {
        // Guessing wrong here means painting chat somewhere the player deliberately excluded, and "not yet"
        // resolves within a second or two anyway.
        assertFalse(places("hub").appliesAt(Here.UNKNOWN))
    }

    // ---- channels ----------------------------------------------------------------------------------------

    @Test
    fun `ANY takes every channel, and takes a line that has none`() {
        val r = rule { channel = ChatChannel.ANY }

        assertTrue(r.matchesChannel(ChatChannel.PARTY))
        assertTrue(r.matchesChannel(ChatChannel.ALL))
        // A server broadcast belongs to no channel; ANY still wants it, which is what makes it the useful default.
        assertTrue(r.matchesChannel(null))
    }

    @Test
    fun `a scoped rule takes only its own channel`() {
        val r = rule { channel = ChatChannel.PARTY }

        assertTrue(r.matchesChannel(ChatChannel.PARTY))
        assertFalse(r.matchesChannel(ChatChannel.GUILD))
        assertFalse(r.matchesChannel(null))
    }
}
