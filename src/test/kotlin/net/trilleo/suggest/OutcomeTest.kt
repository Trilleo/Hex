package net.trilleo.suggest

import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.model.CommandParser
import net.trilleo.suggest.outcome.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/** Reading a reply as a refusal, and giving it to the command it belongs to. */
class OutcomeTest {

    private fun kind(text: String, red: Boolean = true, key: String? = null) = Refusals.read(text, red, key)?.kind

    @Test
    fun `hypixel's own wordings are understood`() {
        assertEquals(RefusalKind.BAD_ARGUMENT, kind("Unknown destination! Check the Fast Travel menu to view options!"))
        assertEquals(RefusalKind.UNKNOWN_COMMAND, kind("Unknown command. Type \"/help\" for help. ('wrap')"))
        assertEquals(RefusalKind.LOCKED, kind("You haven't unlocked this fast travel destination!"))
        assertEquals(RefusalKind.NO_PLAYER, kind("Can't find a player by the name of 'Foo'"))
        assertEquals(RefusalKind.THROTTLED, kind("You are sending commands too fast! Please slow down."))
        assertEquals(RefusalKind.SITUATION, kind("Couldn't warp you! Try again later."))
        assertEquals(RefusalKind.SITUATION, kind("You are not currently in a party."))
        assertEquals(RefusalKind.SITUATION, kind("You cannot invite that player since they're not online."))
    }

    @Test
    fun `what was quoted is found, and help never is`() {
        assertEquals("wrap", Refusals.read("Unknown command. Type \"/help\" for help. ('wrap')", true)?.subject)
        assertNull(Refusals.read("Unknown command. Type \"/help\" for help.", true)?.subject)
        assertEquals("foo", Refusals.read("Can't find a player by the name of 'Foo'", true)?.subject)
    }

    @Test
    fun `an error framed by rules is still read`() {
        val rule = "-----------------------------"
        assertEquals(RefusalKind.SITUATION, kind("$rule\nYou are not currently in a party.\n$rule"))
    }

    @Test
    fun `a player cannot say it for the server`() {
        assertNull(kind("[MVP+] Steve: Unknown command"))
        assertNull(kind("Party > Steve: Unknown destination!"))
        assertNull(kind("From [VIP] Steve: Invalid usage!"))
    }

    @Test
    fun `an unlisted wording has to be red`() {
        assertEquals(RefusalKind.BAD_ARGUMENT, kind("Invalid page number!"))
        assertNull(kind("Invalid page number!", red = false))
        assertNull(kind("You need 500 coins to continue your quest", red = false))
        assertNull(kind("You caught a Sea Walker!"))
    }

    @Test
    fun `a vanilla error is read by its key whatever the language`() {
        assertEquals(RefusalKind.UNKNOWN_COMMAND, kind("未知或不完整的命令", key = "command.unknown.command"))
        assertEquals(RefusalKind.BAD_ARGUMENT, kind("?", key = "argument.enum.invalid"))
        assertNull(kind("Steve joined the game", key = "multiplayer.player.joined"))
    }

    // ---- whose it is -----------------------------------------------------------------------------------

    private class Log : CommandLedger.Sink {
        val events = mutableListOf<String>()
        override fun accepted(command: PendingCommand, proven: Boolean) {
            events += "${if (proven) "proven" else "ok"} ${command.parsed.key}"
        }

        override fun refused(command: PendingCommand, refusal: Refusal) {
            events += "${refusal.kind} ${command.parsed.key}"
        }

        override fun dropped(command: PendingCommand) {
            events += "dropped ${command.parsed.key}"
        }
    }

    private val log = Log()
    private val ledger = CommandLedger(log)

    private fun send(line: String, at: Long, trust: Int = 0) =
        ledger.submit(PendingCommand(CommandParser.parse(line)!!, ContextSnapshot.EMPTY, null, trust, at))

    private fun hear(text: String, at: Long) = ledger.onRefusal(Refusals.read(text, true)!!, at)

    @Test
    fun `silence is acceptance, but only after the wait`() {
        send("warp hub", 1_000)
        ledger.tick(1_000 + CommandLedger.WAIT_MS - 1)
        assertTrue(log.events.isEmpty())
        ledger.tick(1_000 + CommandLedger.WAIT_MS)
        assertEquals(listOf("ok warp hub"), log.events)
        assertTrue(ledger.idle)
    }

    @Test
    fun `a refused warp is never accepted`() {
        send("warp dugneon_hub", 1_000)
        hear("Unknown destination! Check the Fast Travel menu to view options!", 1_200)
        ledger.tick(60_000)
        assertEquals(listOf("BAD_ARGUMENT warp dugneon_hub"), log.events)
    }

    @Test
    fun `a refusal about warping skips a newer command that is not a warp`() {
        send("warp nowhere", 1_000)
        send("party list", 1_100)
        hear("Unknown destination!", 1_200)
        assertEquals(listOf("BAD_ARGUMENT warp nowhere"), log.events)
    }

    @Test
    fun `a quoted word decides, over trust and over order`() {
        send("wrap hub", 1_000, trust = 3)
        send("foo", 1_100)
        hear("Unknown command. Type \"/help\" for help. ('wrap')", 1_200)
        assertEquals(listOf("UNKNOWN_COMMAND wrap hub"), log.events)
    }

    @Test
    fun `without one, the stranger is blamed rather than the regular`() {
        send("pte", 1_000)
        send("pets", 1_100, trust = 10)
        hear("Unknown command. Type \"/help\" for help.", 1_200)
        assertEquals(listOf("UNKNOWN_COMMAND pte"), log.events)
    }

    @Test
    fun `a bad moment drops the command without blaming it`() {
        send("party list", 1_000)
        hear("You are not currently in a party.", 1_200)
        assertEquals(listOf("dropped party list"), log.events)
    }

    @Test
    fun `an error that belongs to nobody blames nobody`() {
        send("pets", 1_000)
        hear("Can't find a player by the name of 'Foo'", 1_200)
        hear("Unknown destination!", 1_300)
        assertTrue(log.events.isEmpty())
    }

    @Test
    fun `arriving somewhere proves the command that led there`() {
        send("pets", 1_000)
        send("warp hub", 1_500)
        ledger.onWorldChange()
        assertEquals(listOf("ok pets", "proven warp hub"), log.events)
    }
}
