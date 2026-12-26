package net.trilleo.suggest

import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.model.*
import net.trilleo.suggest.outcome.RefusalKind
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** What the model holds on to, what it lets go of, and what it does with a line that turned out to be wrong. */
class ModelTest {
    private val now = System.currentTimeMillis()
    private val here = ContextSnapshot(mapOf(ContextSnapshot.SERVER to Servers.HYPIXEL, ContextSnapshot.ISLAND to "hub"))

    @BeforeEach
    fun fresh() = SuggestModel.adopt(ModelData())

    private fun use(line: String, times: Int = 1, context: ContextSnapshot = here) =
        repeat(times) { SuggestModel.record(CommandParser.parse(line)!!, context, now) }

    private fun refuse(line: String, kind: RefusalKind = RefusalKind.BAD_ARGUMENT, fix: String? = null) =
        SuggestModel.refuse(line, Servers.HYPIXEL, kind, now, fix)

    private fun hidden(line: String, server: String = Servers.HYPIXEL, at: Long = now) =
        SuggestModel.refusal(line, server, at) != null

    @Test
    fun `capitals do not make a second habit, and are kept for show`() {
        use("msg Notch hi")
        use("msg notch hi")
        assertEquals(1, SuggestModel.data.keys.size)
        assertEquals(2, SuggestModel.stat("msg notch")!!.uses)
        use("msg Notch again")
        assertEquals("msg Notch", SuggestModel.stat("msg notch")!!.text)
    }

    @Test
    fun `message text is never held, not even from an unknown command`() {
        use("msg Notch meet me at the auction")
        use("somemod buy the dragon armour")
        assertEquals(setOf("msg notch", "somemod buy"), SuggestModel.data.keys.keys)
    }

    @Test
    fun `a refused line is hidden where it was refused and nowhere else`() {
        refuse("warp dugneon_hub")
        assertTrue(hidden("warp dugneon_hub"))
        assertFalse(hidden("warp dungeon_hub"))
        assertFalse(hidden("warp dugneon_hub", server = "example.com"))
    }

    @Test
    fun `an unknown command takes its arguments with it and suggests the right name for all of them`() {
        refuse("wrap", RefusalKind.UNKNOWN_COMMAND, fix = "warp")
        assertTrue(hidden("wrap hub"))
        assertEquals("warp da", SuggestModel.meant("wrap da", Servers.HYPIXEL, now))
        assertFalse(hidden("wrapper"))
    }

    @Test
    fun `a habit outweighs a stray refusal until refusals keep coming`() {
        use("pets", 5)
        refuse("pets", RefusalKind.UNKNOWN_COMMAND)
        assertFalse(hidden("pets"))
        refuse("pets", RefusalKind.UNKNOWN_COMMAND)
        assertTrue(hidden("pets"))
    }

    @Test
    fun `a destination that was removed goes at once`() {
        use("warp oldplace", 12)
        refuse("warp oldplace")
        assertTrue(hidden("warp oldplace"))
    }

    @Test
    fun `working again clears it, and so does time`() {
        refuse("warp hub")
        use("warp hub")
        assertFalse(hidden("warp hub"))
        refuse("warp isle", RefusalKind.LOCKED)
        assertTrue(hidden("warp isle"))
        assertFalse(hidden("warp isle", at = now + 8L * 24 * 60 * 60 * 1000))
    }

    @Test
    fun `forgetting a line takes its share out of everything`() {
        use("warp hub", 3)
        use("pets", 2)
        assertTrue(SuggestModel.forget("warp hub"))
        assertEquals(2.0, SuggestModel.total(now), 1e-6)
        assertEquals(0.0, SuggestModel.nameCount("warp", now), 1e-6)
        assertEquals(2.0, SuggestModel.marginalCount(ContextSnapshot.ISLAND, "hub", now), 1e-6)
    }

    @Test
    fun `training moves trust towards what was chosen`() {
        val before = Weights.current()
        fun candidate(key: String, signal: Int) =
            Candidate(key, key, DoubleArray(Weights.COUNT).also { it[signal] = 1.0 }, 1.0)
        val shown = listOf(candidate("a", Weights.HABIT), candidate("b", Weights.PLACE))
        repeat(50) { Weights.train(shown, shown[1]) }
        val after = Weights.current()
        assertTrue(after[Weights.PLACE] > before[Weights.PLACE])
        assertTrue(after[Weights.HABIT] < before[Weights.HABIT])
        assertEquals(before[Weights.PINNED], after[Weights.PINNED])
        assertEquals(after[Weights.PLACE], SuggestModel.data.blend["place"])
    }
}
