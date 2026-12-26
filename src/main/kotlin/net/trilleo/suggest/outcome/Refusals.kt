package net.trilleo.suggest.outcome

import net.trilleo.suggest.outcome.Refusals.GENERIC
import java.util.*

/**
 * What a server meant when it turned a command down.
 *
 * The distinction that matters is whether the *line* is wrong or only the *moment*. `/warp dugneon_hub` will never
 * work. `/party list` with no party is a perfectly good command that had nothing to say, and forgetting it for that
 * would be worse than learning a typo.
 *
 * @property hideMs how long a refusal keeps a line out of the suggestions. Zero for the kinds that are about the
 *   moment, which are never held against a line at all.
 * @property outweighs how many times a line has to have worked before one refusal is not enough to hide it.
 */
enum class RefusalKind(val hideMs: Long, val outweighs: Int = 3) {
    /**
     * The command itself does not exist, whatever follows it. Easily outweighed, because a lobby or a minigame that
     * lacks a command says exactly the same thing.
     */
    UNKNOWN_COMMAND(90 * DAY_MS),

    /** The command exists and what followed it does not. Definite enough to retire a destination that was removed. */
    BAD_ARGUMENT(90 * DAY_MS, outweighs = 15),

    /** Nobody by that name. */
    NO_PLAYER(30 * DAY_MS),

    /** A real destination this profile has not unlocked. Short, because unlocking things is the game. */
    LOCKED(7 * DAY_MS),

    /** Never refused, but it looks like a slip of something the player uses. See [net.trilleo.suggest.model.Typos]. */
    SUSPECT(90 * DAY_MS),

    /** Marked wrong by the player. */
    BY_HAND(3650 * DAY_MS),

    /** Right command, wrong moment: no party, nobody online, no permission. */
    SITUATION(0),

    /** Sent too fast, so it was never looked at. */
    THROTTLED(0);

    companion object {
        fun of(name: String?): RefusalKind? = entries.firstOrNull { it.name == name }
    }
}

private const val DAY_MS = 24L * 60 * 60 * 1000

/**
 * One reply read as a refusal.
 *
 * @property subject the word the server quoted back (`Can't find a player by the name of 'Foo'`), or null. When there
 *   is one, the refusal belongs to a command that contains it and to no other.
 * @property names the commands this wording can only be about, or null when it could be any.
 */
class Refusal(val kind: RefusalKind, val subject: String? = null, val names: Set<String>? = null)

/**
 * Reads a chat line as an answer to a command.
 *
 * **Every rule is anchored to the start of the line.** Hypixel sends player chat as ordinary system messages, so
 * "Unknown command" anywhere in a line proves nothing, but a player's line begins with their name.
 *
 * The exact wordings are Hypixel's own. Behind them is [GENERIC], which catches wordings nobody has listed yet, and it
 * asks for more: the line must also be red, which is how servers write errors and is not how they write news.
 */
object Refusals {

    /** One known wording. [names] narrows it to the commands that can produce it. */
    class Rule(val kind: RefusalKind, val starts: String, val names: Set<String>? = null)

    private val WARPS = setOf("warp")

    private val KNOWN: List<Rule> = listOf(
        Rule(RefusalKind.THROTTLED, "you are sending commands too fast"),
        Rule(RefusalKind.THROTTLED, "you tried to rejoin too fast"),
        Rule(RefusalKind.THROTTLED, "woah there, slow down"),
        Rule(RefusalKind.UNKNOWN_COMMAND, "unknown command"),
        Rule(RefusalKind.UNKNOWN_COMMAND, "unknown or incomplete command"),
        Rule(RefusalKind.BAD_ARGUMENT, "unknown destination", WARPS),
        Rule(RefusalKind.BAD_ARGUMENT, "invalid usage"),
        Rule(RefusalKind.BAD_ARGUMENT, "incorrect argument for command"),
        Rule(RefusalKind.BAD_ARGUMENT, "usage: /"),
        Rule(RefusalKind.LOCKED, "you haven't unlocked this fast travel destination", WARPS),
        Rule(RefusalKind.LOCKED, "you need to have visited this island at least once", WARPS),
        Rule(RefusalKind.LOCKED, "you don't have the requirements to use this warp", WARPS),
        Rule(RefusalKind.NO_PLAYER, "can't find a player by the name of"),
        Rule(RefusalKind.NO_PLAYER, "couldn't find a player with that name"),
        Rule(RefusalKind.SITUATION, "couldn't warp you"),
        Rule(RefusalKind.SITUATION, "cannot join skyblock"),
        Rule(RefusalKind.SITUATION, "oops! you are not on skyblock"),
        Rule(RefusalKind.SITUATION, "you were kicked while joining"),
        Rule(RefusalKind.SITUATION, "that player is not online"),
        Rule(RefusalKind.SITUATION, "i couldn't find a rank by the name of"),
        Rule(RefusalKind.SITUATION, "you cannot invite that player"),
        Rule(RefusalKind.SITUATION, "you are not currently in a party"),
        Rule(RefusalKind.SITUATION, "you do not have permission to use this command"),
    )

    /** Wordings from the catalogue, ahead of [KNOWN]. */
    @Volatile
    private var extra: List<Rule> = emptyList()

    fun install(rules: List<Rule>) {
        extra = rules
    }

    /** Openings that mean the line was wrong, on a server whose wording is not listed. Red lines only. */
    private val GENERIC = Regex(
        "^(unknown|invalid|incorrect|no such|can't find|cannot find|couldn't find|could not find|there is no) ",
    )

    /** Openings that mean the moment was wrong. Red lines only. */
    private val GENERIC_SITUATION = Regex(
        "^(you (can't|cannot|must|need|don't|do not|haven't|are not|aren't|are already|have to|already)|this (player|command) (is|can)|please wait) ?",
    )

    /** Openings that say a command is being carried out. */
    private val CONFIRMATIONS = listOf("warping...", "warping you to", "sending you to", "sending to server")

    /** What the server put in quotes, or named at the end of the sentence. */
    private val QUOTED = Regex("['\"]/?([^'\"\\s]{1,40})['\"]")

    /**
     * Reads one reply.
     *
     * @param text the reply with formatting stripped. May still hold several lines, since Hypixel frames some errors
     *   between two rules of dashes and sends the whole thing at once.
     * @param red whether the reply is written in red.
     * @param translation the vanilla translation key behind the text, if that is what it is. A vanilla server's
     *   errors arrive in the player's own language, so their text cannot be matched at all.
     */
    fun read(text: String, red: Boolean, translation: String? = null): Refusal? {
        translation?.let { key -> fromVanilla(key)?.let { return Refusal(it) } }
        return text.lineSequence().firstNotNullOfOrNull { readLine(it, red) }
    }

    private fun readLine(raw: String, red: Boolean): Refusal? {
        val line = raw.trim().trimStart('-', '▬', ' ')
        if (line.isEmpty() || line.length > MAX_LINE) return null
        val folded = line.replace('’', '\'').lowercase(Locale.ROOT)

        val rule = extra.firstOrNull { folded.startsWith(it.starts) }
            ?: KNOWN.firstOrNull { folded.startsWith(it.starts) }
        if (rule != null) return Refusal(rule.kind, subject(rule.kind, folded, rule.starts), rule.names)

        if (!red) return null
        if (GENERIC_SITUATION.containsMatchIn(folded)) return Refusal(RefusalKind.SITUATION)
        if (GENERIC.containsMatchIn(folded)) {
            val kind = if (folded.contains("player")) RefusalKind.NO_PLAYER else RefusalKind.BAD_ARGUMENT
            return Refusal(kind, QUOTED.find(folded)?.groupValues?.get(1))
        }
        return null
    }

    /**
     * The quoted word, looked for only after the matched wording and only for the kinds that name what was wrong.
     *
     * `Unknown command. Type "/help" for help.` quotes something the player did not type, so `help` is never a
     * subject.
     */
    private fun subject(kind: RefusalKind, folded: String, starts: String): String? {
        if (kind != RefusalKind.UNKNOWN_COMMAND && kind != RefusalKind.NO_PLAYER) return null
        return QUOTED.findAll(folded, starts.length).map { it.groupValues[1] }.firstOrNull { it != "help" }
    }

    /** Whether the reply says a command went through. */
    fun confirms(text: String): Boolean {
        val folded = text.trim().lowercase(Locale.ROOT)
        return CONFIRMATIONS.any { folded.startsWith(it) }
    }

    private fun fromVanilla(key: String): RefusalKind? = when {
        key == "command.unknown.command" -> RefusalKind.UNKNOWN_COMMAND
        key == "argument.entity.notfound.player" || key == "argument.player.unknown" -> RefusalKind.NO_PLAYER
        key == "command.unknown.argument" || key == "command.context.parse_error" -> RefusalKind.BAD_ARGUMENT
        key.startsWith("argument.") || key.startsWith("parsing.") -> RefusalKind.BAD_ARGUMENT
        key.startsWith("command.expected") -> RefusalKind.BAD_ARGUMENT
        else -> null
    }

    /** An error is a sentence. Anything longer is something else that happens to start the same way. */
    private const val MAX_LINE = 200
}
