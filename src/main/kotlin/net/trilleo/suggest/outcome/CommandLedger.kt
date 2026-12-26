package net.trilleo.suggest.outcome

import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.model.Candidate
import net.trilleo.suggest.model.ParsedCommand

/** One ranking example: these were on screen, and this is the one the player wanted. */
class Lesson(val shown: List<Candidate>, val chosen: Candidate)

/**
 * A command that has been sent and not yet answered.
 *
 * @property context the situation it was sent in, taken then, because by the time it is judged the player may be on
 *   another island.
 * @property trust how much reason there already was to think the line is real, see [CommandLedger].
 */
class PendingCommand(
    val parsed: ParsedCommand,
    val context: ContextSnapshot,
    val lesson: Lesson?,
    val trust: Int,
    val sentAt: Long,
)

/**
 * Holds each command back until the server has had a chance to turn it down.
 *
 * Learning a command the moment it is sent means learning the typos along with it, and nothing afterwards can tell
 * them apart. So a command waits here for a few seconds and leaves in one of three ways: *accepted* and learned,
 * *refused* and remembered as wrong, or *dropped* because the reply was about the moment and says nothing about the
 * line.
 *
 * **Silence is acceptance.** Most commands that work say nothing; they open a menu. A world change or a line like
 * `Warping...` is better than silence and settles it at once.
 *
 * **Deciding whose refusal it is.** Servers answer in well under a second and seldom name the command, so when several
 * are waiting the refusal goes to the one with the least [PendingCommand.trust], and among equals to the newest. A
 * line the player has used fifty times is not what "Unknown command" is about if there is a stranger next to it.
 */
class CommandLedger(private val sink: Sink) {

    interface Sink {
        /** [proven] when something said so, rather than nothing saying otherwise. */
        fun accepted(command: PendingCommand, proven: Boolean)
        fun refused(command: PendingCommand, refusal: Refusal)
        fun dropped(command: PendingCommand)
    }

    private val waiting = ArrayDeque<PendingCommand>()

    val idle: Boolean get() = waiting.isEmpty()

    fun submit(command: PendingCommand) {
        while (waiting.size >= MAX_WAITING) sink.accepted(waiting.removeFirst(), proven = false)
        waiting += command
    }

    /** Gives a refusal to the command it belongs to. Does nothing when it belongs to none of them. */
    fun onRefusal(refusal: Refusal, now: Long) {
        tick(now)
        val command = ownerOf(refusal) ?: return
        waiting.remove(command)
        if (refusal.kind.hideMs > 0L) sink.refused(command, refusal) else sink.dropped(command)
    }

    private fun ownerOf(refusal: Refusal): PendingCommand? {
        var candidates: List<PendingCommand> = waiting
        refusal.names?.let { names -> candidates = candidates.filter { it.parsed.name in names } }
        refusal.subject?.let { subject ->
            candidates = candidates.filter { it.parsed.raw.contains(subject, ignoreCase = true) }
        }
        return candidates.sortedWith(compareBy<PendingCommand> { it.trust }.thenByDescending { it.sentAt })
            .firstOrNull()
    }

    /** The server said a command is going through. The newest one waiting is the one it means. */
    fun onConfirmed(now: Long) {
        tick(now)
        waiting.removeLastOrNull()?.let { sink.accepted(it, proven = true) }
    }

    /**
     * The player arrived on another server.
     *
     * The newest command is what took them there. Anything older had its chance to be refused and was not.
     */
    fun onWorldChange() {
        val newest = waiting.lastOrNull()
        settle { it === newest }
    }

    /** Accepts everything whose wait is over. */
    fun tick(now: Long) {
        while (true) {
            val first = waiting.firstOrNull() ?: return
            // A clock set back must not leave a command waiting for the time it lost.
            if (now - first.sentAt in 0 until WAIT_MS) return
            waiting.removeFirst()
            sink.accepted(first, proven = false)
        }
    }

    /** Accepts everything still waiting, for the end of a session. */
    fun settleAll() = settle { false }

    private fun settle(proven: (PendingCommand) -> Boolean) {
        val all = waiting.toList()
        waiting.clear()
        all.forEach { sink.accepted(it, proven(it)) }
    }

    companion object {
        /** Long enough for a refusal over a very bad connection. Nothing is waiting on this but the counts. */
        const val WAIT_MS: Long = 5_000L

        private const val MAX_WAITING = 32
    }
}
