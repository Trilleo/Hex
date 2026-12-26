package net.trilleo.suggest

import net.trilleo.suggest.context.ChatCues
import net.trilleo.suggest.context.ChatOffers
import net.trilleo.suggest.context.SessionMemory
import net.trilleo.suggest.model.CommandParser
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** What the session remembers, and what chat is allowed to put in front of the player. */
class ContextTest {
    private val now = 1_800_000_000_000L

    @BeforeEach
    @AfterEach
    fun fresh() {
        SessionMemory.reset()
        ChatCues.reset()
        ChatOffers.reset()
        CommandParser.literals = { 0 }
    }

    @Test
    fun `a warp is still the last command on the other side of it`() {
        assertFalse(SessionMemory.join("hypixel.net", now))
        SessionMemory.note("warp dungeon_hub", now + 1_000)
        SessionMemory.tick(now + 2_000)
        assertTrue(SessionMemory.join("hypixel.net", now + 8_000))
        assertEquals("warp dungeon_hub", SessionMemory.prev1(now + 9_000))
    }

    @Test
    fun `coming back later, or somewhere else, is a new session`() {
        SessionMemory.join("hypixel.net", now)
        SessionMemory.note("pets", now)
        assertFalse(SessionMemory.join("example.com", now + 5_000))
        assertNull(SessionMemory.prev1(now + 5_000))
        SessionMemory.note("pets", now + 6_000)
        assertFalse(SessionMemory.join("example.com", now + 600_000))
        assertNull(SessionMemory.prev1(now + 600_000))
    }

    @Test
    fun `a routine goes stale, and a refused command was never part of it`() {
        SessionMemory.note("warp hub", now)
        SessionMemory.note("pets", now + 1_000)
        assertEquals("warp hub", SessionMemory.prev2(now + 2_000))
        assertNull(SessionMemory.prev1(now + 3_600_000))
        SessionMemory.note("warp dugneon_hub", now + 2_000)
        SessionMemory.retract("warp dugneon_hub")
        assertEquals("pets", SessionMemory.prev1(now + 3_000))
    }

    @Test
    fun `chat raises a cue and players do not`() {
        ChatCues.offer("Steve: your auction was a scam")
        assertNull(ChatCues.current())
        ChatCues.offer("From [MVP+] Steve: hi")
        assertEquals(ChatCues.PRIVATE_MESSAGE, ChatCues.current())
        ChatCues.offer("[MVP+] Steve has invited you to join their party!")
        assertEquals("party-invite", ChatCues.current())
    }

    @Test
    fun `only commands worth typing are offered`() {
        assertTrue(ChatOffers.accept("/party accept Steve", now))
        assertTrue(ChatOffers.accept("/pickupstash", now))
        assertFalse(ChatOffers.accept("/socialoptions Steve", now))
        assertFalse(ChatOffers.accept("/viewauction 1b4e28ba-2fa1-11d2-883f-0016d3cca427", now))
        assertFalse(ChatOffers.accept("/msg Steve hello there", now))
        assertFalse(ChatOffers.accept("/", now))
        assertEquals(setOf("party accept steve", "pickupstash"), ChatOffers.current(now).keys)
        assertTrue(ChatOffers.current(now + 61_000).isEmpty())
    }

    @Test
    fun `a mod's own subcommands are learned whole and what follows them is not`() {
        CommandParser.literals = { tokens -> if (tokens.take(3) == listOf("hexa", "suggest", "why")) 2 else 0 }
        val parsed = CommandParser.parse("hexa suggest why warp")!!
        assertEquals("hexa suggest why", parsed.key)
        assertTrue(parsed.truncated)
        assertEquals("hexa suggest why warp", parsed.raw)
    }
}
