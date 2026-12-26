package net.trilleo.suggest

import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.model.Cadence
import net.trilleo.suggest.model.Fuzzy
import net.trilleo.suggest.model.Gap
import net.trilleo.suggest.model.Near
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** The small pure pieces: spelling distance, match quality, rhythm and server names. */
class MatchingTest {

    @Test
    fun `one slip is one slip, a swap included`() {
        assertEquals(1, Near.distance("wrap", "warp", 2))
        assertEquals(1, Near.distance("dungeon", "dungon", 2))
        assertEquals(0, Near.distance("HUB", "hub", 0))
        assertNull(Near.distance("hub", "garden", 2))
    }

    @Test
    fun `lines are compared word by word`() {
        assertEquals(1, Near.lines("warp dugneon_hub", "warp dungeon_hub"))
        assertNull(Near.lines("warp end", "warp nest"))
        assertNull(Near.lines("warp da", "warp dh"), "too short to call a slip")
        assertNull(Near.lines("warp", "warp hub"))
    }

    @Test
    fun `of two equally near lines the used one wins`() {
        val pool = listOf("warp park", "warp dark")
        assertEquals("warp dark", Near.best("warp bark", pool) { if (it == "warp dark") 5.0 else 0.0 })
        assertEquals("warp park", Near.best("warp bark", pool) { if (it == "warp park") 5.0 else 0.0 })
        assertNull(Near.best("warp park", listOf("warp park")) { 1.0 }, "a line is not its own correction")
    }

    @Test
    fun `better matches score higher`() {
        val scores = listOf("warp dungeon_hub" to "warp dungeon_hub", "warp du" to "warp dungeon_hub", "w dh" to "warp dungeon_hub")
            .map { (typed, line) -> Fuzzy.score(typed, line) }
        assertEquals(1.0, scores[0])
        assertTrue(scores[0] > scores[1] && scores[1] > scores[2] && scores[2] > 0.0, scores.toString())
        assertEquals(0.0, Fuzzy.score("zzz", "warp hub"))
        assertTrue(Fuzzy.score("", "warp hub") > 0.0, "a bare slash matches everything")
    }

    @Test
    fun `only a literal continuation completes inline`() {
        assertEquals("ngeon_hub", Fuzzy.completionOf("warp du", "warp dungeon_hub"))
        assertNull(Fuzzy.completionOf("dungeon", "warp dungeon_hub"))
        assertNull(Fuzzy.completionOf("warp hub", "warp hub"))
    }

    @Test
    fun `a steady rhythm is due when its time comes round and not before`() {
        val hour = 3_600_000L
        val gap = Gap()
        var last = 1_000_000L
        repeat(8) { Cadence.observe(gap, last, last + hour); last += hour }
        assertTrue(Cadence.due(gap, last, last + hour) > 0.5)
        assertTrue(Cadence.due(gap, last, last + hour / 20) < 0.0)
        assertEquals(0.0, Cadence.due(gap, last, last + 30 * hour), "long missed is no longer being kept")
        assertEquals(0.0, Cadence.due(Gap(), last, last + hour))
    }

    @Test
    fun `every hypixel address is one server and a lookalike is not`() {
        for (address in listOf("mc.hypixel.net", "hypixel.net:25565", "MC.Hypixel.net.", "alpha.hypixel.net")) {
            assertEquals(Servers.HYPIXEL, Servers.canonical(address))
        }
        assertEquals("nothypixel.net", Servers.canonical("nothypixel.net"))
        assertEquals("hypixel.net.example.com", Servers.canonical("hypixel.net.example.com"))
    }
}
