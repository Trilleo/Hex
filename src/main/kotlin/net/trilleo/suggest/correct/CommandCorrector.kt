package net.trilleo.suggest.correct

import net.trilleo.suggest.model.*
import net.trilleo.suggest.outcome.RefusalKind
import java.util.*
import kotlin.math.ln

/** What the command trees published by the server and by other mods say. */
interface Outline {
    /** Whether anyone says there is a command called [name]. */
    fun knows(name: String): Boolean

    fun names(): Collection<String>

    /** The words that may follow [path], or null when anything at all may, or nothing is known about it. */
    fun choices(path: List<String>): Collection<String>?

    object Empty : Outline {
        override fun knows(name: String): Boolean = false
        override fun names(): Collection<String> = emptyList()
        override fun choices(path: List<String>): Collection<String>? = null
    }
}

/**
 * Finds what is wrong with a command before the server has to say so.
 *
 * A command is easier to be sure about than a message, because nearly everything that may stand in it is known: from
 * the catalogue, from the command trees, from what the player has used before, and from what was refused before. What
 * is *not* known is still far more likely to be new than wrong, so an unknown word is only ever corrected towards a
 * known one it closely resembles; see [Odds].
 *
 * **Players' names are never corrected**, neither where a command wants one nor where one could stand.
 *
 * @param lexicon the commands of this server, or [Lexicon.Empty] for one the catalogue does not describe.
 */
class CommandCorrector(
    private val lexicon: Lexicon,
    private val outline: Outline,
    private val handsOff: HandsOff,
    private val server: String,
    private val now: Long,
    private val sure: Double,
) {
    /** @property message where a message to other people begins, or null when there is none. */
    class Findings(val edits: List<Edit>, val message: Int?)

    private class Token(val text: String, val start: Int, val end: Int) {
        val folded: String = text.lowercase(Locale.ROOT)
    }

    /** Checks [line], a command without its slash, which begins at [offset] of what is in the chat box. */
    fun check(line: String, offset: Int, settled: Boolean): Findings {
        val tokens = TOKEN.findAll(line).map { Token(it.value, offset + it.range.first, offset + it.range.last + 1) }.toMutableList()
        if (tokens.isEmpty()) return NOTHING
        val edits = ArrayList<Edit>()

        // "/ warp hub", which the server would look up under an empty name.
        if (tokens[0].start > offset) edits += Edit(offset, tokens[0].start, "", Mistake.SLASH)
        // "//warp hub". Some servers do have commands that begin with a second slash.
        val doubled = tokens[0].folded
        if (doubled.length > 1 && doubled[0] == '/' && !known(doubled) && known(doubled.substring(1))) {
            edits += Edit(tokens[0].start, tokens[0].start + 1, "", Mistake.SLASH)
            tokens[0] = Token(tokens[0].text.substring(1), tokens[0].start + 1, tokens[0].end)
        }

        val writing = !line.last().isWhitespace()
        val done = if (writing && !settled) tokens.size - 1 else tokens.size
        if (done == 0) return Findings(edits, null)

        if (done == tokens.size) refused(tokens)?.let { return Findings(edits + it, null) }

        val name = tokens[0]
        val command = if (known(name.folded)) name.folded else {
            if (writing && tokens.size == 1 && names().any { it.startsWith(name.folded) }) return Findings(edits, null)
            val meant = refusedName(name.folded) ?: nameFor(name.folded) ?: return Findings(edits, null)
            edits += Edit(name.start, name.end, meant, Mistake.COMMAND)
            // A command and its argument run together: the rest of the line cannot be lined up with either any more.
            if (' ' in meant) return Findings(edits, null)
            meant
        }
        if (tokens.size == 1) return Findings(edits, null)

        val first = if (done > 1) argument(command, tokens, done, writing, edits) else tokens[1].folded
        if (first != null) deeper(command, first, tokens, done, writing, edits)
        val message = CommandParser.messageAt(command, first)?.let { tokens.getOrNull(it + 1)?.start }
        return Findings(edits, message)
    }

    /** Whether there is a command by this name, as far as anyone can tell. */
    fun known(name: String): Boolean =
        name in lexicon.commands || outline.knows(name) ||
                SuggestModel.nameCount(name, now) > 0.0 && SuggestModel.refusal(name, server, now) == null

    /** Whether [name] takes [argument] straight after it. */
    fun takes(name: String, argument: String): Boolean = lexicon.arguments(name).any { it.right && it.form == argument }

    /** Whether [name] is a way of getting somewhere. */
    fun goes(name: String): Boolean = lexicon.travels(name)

    // ---- what has gone wrong before --------------------------------------------------------------------

    /**
     * The answer to a line that has been turned down before. No guess: either the player has already put the same line
     * right once, or it was close enough to a real one to be answered with it at the time.
     */
    private fun refused(tokens: List<Token>): List<Edit>? {
        val key = tokens.joinToString(" ") { it.folded }
        val entry = SuggestModel.refusal(key, server, now) ?: return null
        val meant = SuggestModel.meant(key, server, now) ?: return null
        if (entry.kind == RefusalKind.NO_PLAYER.name && !lexicon.knows(meant)) return null
        if (SuggestModel.refusal(meant, server, now) != null) return null

        val spelled = (SuggestModel.stat(meant)?.text ?: lexicon.lines[meant] ?: meant).split(' ')
        val mistake = if (spelled[0].equals(tokens[0].text, ignoreCase = true)) Mistake.ARGUMENT else Mistake.COMMAND
        if (spelled.size != tokens.size) {
            return listOf(Edit(tokens[0].start, tokens.last().end, spelled.joinToString(" "), mistake, proven = true))
        }
        return tokens.indices.filterNot { spelled[it].equals(tokens[it].text, ignoreCase = true) }
            .map { Edit(tokens[it].start, tokens[it].end, spelled[it], mistake, proven = true) }
            .takeIf { it.isNotEmpty() }
    }

    private fun refusedName(name: String): String? =
        SuggestModel.refusal(name, server, now)?.takeIf { it.kind == RefusalKind.UNKNOWN_COMMAND.name }?.fix

    // ---- the command itself ----------------------------------------------------------------------------

    private fun names(): Collection<String> = lexicon.commands + outline.names()

    private fun nameFor(typed: String): String? {
        val pool = HashMap<String, Double>()
        names().forEach { pool[it] = 1.0 }
        lexicon.commands.forEach { pool[it] = DESCRIBED }
        SuggestModel.data.names.keys.forEach { if (known(it) && (it in pool || !elsewhere(it))) pool.merge(it, used(SuggestModel.nameCount(it, now)), Double::plus) }
        // The space is one more thing that can be left out: /warphub.
        if (typed.length >= RUN_TOGETHER) {
            lexicon.lines.values.forEach { if (it.count { c -> c == ' ' } == 1) pool[it] = 1.0 }
        }
        val candidates = pool.filterKeys { SuggestModel.refusal(it.lowercase(Locale.ROOT), server, now) == null }
            .map { (name, weight) -> Triple(name, name, weight) }
        return decide(typed, candidates, UNKNOWN_COMMAND)
    }

    /** Whether a command was only ever used on some other server. */
    private fun elsewhere(name: String): Boolean = SuggestModel.data.keys.none { (key, stat) ->
        (key == name || key.startsWith("$name ")) && !Ranker.foreign(key, stat, server)
    }

    // ---- what follows it -------------------------------------------------------------------------------

    /**
     * Checks the first argument, and returns what it is once corrected, or null when there is nothing more to say about
     * the line.
     */
    private fun argument(command: String, tokens: List<Token>, done: Int, writing: Boolean, edits: MutableList<Edit>): String? {
        val typed = tokens[1]
        val names = lexicon.takesNames(command)
        val slot = CommandParser.slotAt(command, typed.folded, 0)
        if (!names && (slot == SlotKind.PLAYER || slot == SlotKind.TEXT)) return typed.folded
        // Capitals, digits and underscores are what a name looks like and what a subcommand never does.
        if (names && (handsOff.isPlayer(typed.text) || typed.text.any { !it.isLowerCase() })) return typed.folded

        val known = lexicon.arguments(command)
        val choices = outline.choices(listOf(command))
        if (known.isEmpty() && choices == null) return typed.folded
        if (takes(command, typed.folded) || choices?.contains(typed.folded) == true) return typed.folded
        val line = "$command ${typed.folded}"
        if (SuggestModel.stat(line) != null && SuggestModel.refusal(line, server, now) == null) return typed.folded

        val candidates = known.map { Triple(it.form, it.target, weightOf(command, it.target)) } +
                choices.orEmpty().map { Triple(it, it, 1.0) } + learned(command)

        // A place under its full name takes up several words: /warp dungeon hub, /warp crystal hollows.
        if (lexicon.travels(command)) {
            for (count in minOf(done - 1, LONGEST_PLACE) downTo 2) {
                val whole = (1..count).joinToString(" ") { tokens[it].folded }
                val target = decide(whole, candidates, UNKNOWN_ARGUMENT) ?: continue
                edits += Edit(typed.start, tokens[count].end, target, Mistake.ARGUMENT)
                return null
            }
        }

        val exactly = known.firstOrNull { !it.right && it.form == typed.folded }?.target
        if (exactly == null && writing && tokens.size == 2 && candidates.any { it.first.startsWith(typed.folded) }) return null
        val target = exactly
            ?: decide(typed.folded, candidates, if (names) A_NAME else UNKNOWN_ARGUMENT, if (names) handsOff.players() else emptyList())
            ?: return typed.folded
        edits += Edit(typed.start, typed.end, target, Mistake.ARGUMENT)
        return target.lowercase(Locale.ROOT)
    }

    /** Follows a command whose every word is fixed, which the ones mods add mostly are: `/hexa sugest stats`. */
    private fun deeper(command: String, first: String, tokens: List<Token>, done: Int, writing: Boolean, edits: MutableList<Edit>) {
        val path = mutableListOf(command, first)
        for (i in 2 until done) {
            val choices = outline.choices(path) ?: return
            val typed = tokens[i]
            var word = typed.folded
            if (word !in choices) {
                if (writing && i == tokens.size - 1 && choices.any { it.startsWith(word) }) return
                word = decide(word, choices.map { Triple(it, it, 1.0) }, UNKNOWN_ARGUMENT) ?: return
                edits += Edit(typed.start, typed.end, word, Mistake.ARGUMENT)
            }
            path += word
        }
    }

    /** What the player has put after [command] before and was not told off for. */
    private fun learned(command: String): List<Triple<String, String, Double>> = SuggestModel.data.keys.mapNotNull { (key, stat) ->
        if (!key.startsWith("$command ") || key.count { it == ' ' } != 1 || People.nameIn(key) != null) return@mapNotNull null
        if (stat.uses < ESTABLISHED || Ranker.foreign(key, stat, server) || SuggestModel.refusal(key, server, now) != null) {
            return@mapNotNull null
        }
        val word = key.substringAfter(' ')
        Triple(word, word, used(SuggestModel.keyCount(key, now)))
    }

    private fun weightOf(command: String, target: String): Double {
        val key = "$command ${target.lowercase(Locale.ROOT)}"
        return 1.0 + PRIOR * lexicon.prior(key) + used(SuggestModel.keyCount(key, now))
    }

    /** What having been used is worth. Bounded, or a favourite would swallow everything that resembles it. */
    private fun used(count: Double): Double = count.coerceAtMost(MOST_USED)

    /**
     * What [typed] was meant to be, or null when that is not certain enough.
     *
     * @param pool every way of writing something, what to write instead, and how likely that is relative to the others.
     * @param names players [typed] might have been meant for instead. They are never the answer.
     */
    private fun decide(
        typed: String,
        pool: List<Triple<String, String, Double>>,
        commonness: Double,
        names: Collection<String> = emptyList(),
    ): String? {
        val limit = SlipTable.allowance(typed.length)
        if (limit <= 0.0) return null
        val total = pool.sumOf { it.third }
        val rivals = pool.mapNotNullTo(ArrayList()) { (form, target, weight) ->
            SlipTable.cost(typed, form, limit)?.let { Odds.Rival(target, it + ln(total / weight)) }
        }
        names.forEach { name -> SlipTable.cost(typed, name, limit)?.let { rivals += Odds.Rival(null, it + SOMEBODY) } }
        return Odds.decide(rivals, Odds.stranger(typed.length, commonness))?.takeIf { it.sure >= sure }?.target
    }

    private companion object {
        val NOTHING = Findings(emptyList(), null)
        val TOKEN = Regex("\\S+")

        /** How often a command nobody has heard of is a real one. Hypixel announces only some of its own. */
        const val UNKNOWN_COMMAND = 0.1

        /** The same for an argument, where the known ones are nearly all there are. */
        const val UNKNOWN_ARGUMENT = 0.05

        /** The same where it may also be a player who is not around. */
        const val A_NAME = 0.4

        /** What a player around is worth as an explanation: about as much as any one subcommand. */
        const val SOMEBODY = 3.0

        /** How much more likely a command the catalogue describes is than one that is only in a tree. */
        const val DESCRIBED = 4.0

        const val PRIOR = 4.0
        const val MOST_USED = 20.0

        /** How often a line has to have worked before it is worth being a slip of. */
        const val ESTABLISHED = 3

        /** Below this, any word at all can be split into two commands. */
        const val RUN_TOGETHER = 5

        /** The Farming Islands. */
        const val LONGEST_PLACE = 3
    }
}
