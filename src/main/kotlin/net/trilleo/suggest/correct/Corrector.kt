package net.trilleo.suggest.correct

import net.trilleo.suggest.model.CommandParser
import net.trilleo.suggest.model.SlotKind
import net.trilleo.suggest.model.SuggestModel
import java.util.*

/**
 * Looks over a line in the chat box and says what to change, if anything.
 *
 * Knows nothing of screens or keys, and changes nothing by itself: [net.trilleo.suggest.FixSession] shows what comes
 * out of here, and only the player's key puts it in the box.
 */
class Corrector(private val words: WordList, typos: Map<String, String>, val handsOff: HandsOff) {
    private val speller = Speller(words, typos, handsOff)
    private val chat = ChatCorrector(speller, handsOff)

    /** Corrections the player saw and sent the line without. Asking twice is nagging. */
    private val declined = HashSet<String>()

    /** Words the player has added to the dictionary, lower-cased. */
    var own: Set<String> = emptySet()

    /**
     * @param level what to look for in a message.
     * @param commands how to check commands, or null not to.
     * @param sure how certain a guess at a word has to be, from 0 to 1.
     * @param cursor where the player is typing, or null when they have stopped. The word there is still being written,
     *   and the middle of a word nearly always looks like a mistake.
     */
    fun check(line: String, level: ChatFixes, commands: CommandCorrector?, sure: Double, cursor: Int?): Correction? {
        if (line.isBlank()) return null
        val settled = cursor == null
        val edits = ArrayList<Edit>()
        val slash = when {
            line[0] == '/' -> true
            commands == null -> false
            else -> missingSlash(line, commands, settled)?.let { edits += it } != null
        }
        if (slash) {
            // A slash put in where there was none leaves the rest of the line where it is, so offsets hold either way.
            val start = if (line[0] == '/' || edits.any { it.end > it.start }) 1 else 0
            val command = line.substring(start)
            val found = commands?.check(command, start, settled)
            if (found != null) edits += found.edits
            val message = if (found != null) found.message else messageIn(command)?.plus(start)
            if (message != null) edits += chat.check(line.substring(message), message, level, sure, settled)
        } else {
            edits += chat.check(line, 0, level, sure, settled)
        }
        return Correction.of(line, edits.filter { edit ->
            (edit.proven || !unwanted(line, edit)) && (cursor == null || cursor <= edit.start || cursor > edit.end)
        })
    }

    /** Takes in words from something the game wrote; see [HandsOff.learn]. */
    fun learn(text: String) = handsOff.learn(text, words)

    /** The words among [names] that no dictionary has, for [HandsOff.know]. Safe from any thread. */
    fun unusual(names: Sequence<String>): Set<String> = names.flatMapTo(HashSet()) { HandsOff.unusual(it, words) }

    private fun unwanted(line: String, edit: Edit): Boolean =
        memo(line, edit) in declined || line.substring(edit.start, edit.end).lowercase(Locale.ROOT) in own

    /** The player sent [correction]'s line without it. */
    fun decline(correction: Correction) {
        correction.edits.forEach { declined += memo(correction.line, it) }
    }

    private fun memo(line: String, edit: Edit): String =
        "${line.substring(edit.start, edit.end).lowercase(Locale.ROOT)}\n${edit.text.lowercase(Locale.ROOT)}"

    /** Where the message in [command] begins, for when commands themselves are not being checked. */
    private fun messageIn(command: String): Int? {
        val tokens = Regex("\\S+").findAll(command).toList()
        val name = tokens.firstOrNull()?.value?.lowercase(Locale.ROOT) ?: return null
        val at = CommandParser.messageAt(name, tokens.getOrNull(1)?.value) ?: return null
        return tokens.getOrNull(at + 1)?.range?.first
    }

    /**
     * The slash a line should have had, or null when it is just a message.
     *
     * Two ways to lose one. Something else was typed in its place: the key next to it, or the `、` a Chinese input
     * method puts there. Or nothing was, and then the line has to be a command that reads as nothing else, because
     * "party warp" is also a thing to say to a party.
     */
    private fun missingSlash(line: String, commands: CommandCorrector, settled: Boolean): Edit? {
        val lookalike = line[0] in NOT_QUITE_SLASHES
        val tokens = line.drop(if (lookalike) 1 else 0).split(' ').filter { it.isNotEmpty() }
        val name = tokens.firstOrNull()?.lowercase(Locale.ROOT) ?: return null
        if (name.length < 2 || !commands.known(name)) return null
        if (lookalike) return if (line[1].isWhitespace()) null else Edit(0, 1, "/", Mistake.SLASH)

        // Whatever comes next could still make a sentence of it.
        if (!settled || tokens.size < 2) return null
        val argument = tokens[1].lowercase(Locale.ROOT)
        val key = tokens.joinToString(" ").lowercase(Locale.ROOT)
        val surely = when {
            (SuggestModel.stat(key)?.uses ?: 0) >= HABIT -> true
            commands.goes(name) -> tokens.size == 2 && commands.takes(name, argument)
            CommandParser.slotAt(name, argument, 0) == SlotKind.PLAYER ->
                handsOff.isPlayer(argument) && (tokens.size == 2 || speller.level(name).let { it == null || it >= WordList.NEVER_OFFERED })
            else -> tokens.size == 3 && commands.takes(name, argument) && handsOff.isPlayer(tokens[2])
        }
        return if (surely) Edit(0, 0, "/", Mistake.SLASH) else null
    }

    private companion object {
        /** The full-width slash, what Chinese input methods type for it, and the keys beside it. */
        const val NOT_QUITE_SLASHES = "／、\\."

        /** Sent this often as a command, a line is one. */
        const val HABIT = 2
    }
}
