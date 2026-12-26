package net.trilleo.suggest.model

import net.trilleo.suggest.context.ContextSnapshot

/**
 * One way of writing what follows a command.
 *
 * @property form as someone might type it, lower-cased. May hold spaces: `crystal hollows`.
 * @property target how the command wants it: `crystals`.
 * @property right whether the command takes [form] as it stands.
 */
class Argument(val form: String, val target: String, val right: Boolean)

/**
 * What is known about a server's commands before the player has typed any.
 *
 * An interface so that the ranking can be tested, and can run, without the bundled catalogue. [CommandCatalog] is the
 * real one.
 */
interface Lexicon {
    /** Every line worth offering, lower-cased, mapped to how it should be spelled. */
    val lines: Map<String, String>

    /** The name of every command described, aliases included. */
    val commands: Set<String>

    /** How strongly to suggest a line before the player has used it, from 0 to 1. */
    fun prior(key: String): Double

    /** The one spelling every equivalent line shares: `bz` and `bazaar`, `is` and `warp home`. */
    fun canonical(key: String): String

    /** [name] and every other name for the same command. */
    fun family(name: String): Collection<String>

    /** Whether a line is the way onto [island], which makes it pointless to anyone already there. */
    fun leadsTo(key: String, island: String): Boolean

    /** Whether the line is only the start of something, so taking it should leave room to go on typing. */
    fun open(key: String): Boolean

    /** Whether any of this applies where the player is. Skyblock commands are no use in singleplayer. */
    fun appliesTo(context: ContextSnapshot): Boolean

    /** Lines that answer what chat has just said, for a chat cue's tag. */
    fun answers(cue: String): Collection<String>

    /** Everything known to come straight after a command's name, and the ways people get it wrong. */
    fun arguments(name: String): Collection<Argument> = emptyList()

    /** Further lines that fit [typed] so far, out of lists too long to have in [lines]: every item, say. */
    fun completions(typed: String): Collection<String> = emptyList()

    /** Whether the command goes somewhere, so that everything after its name is the name of one place. */
    fun travels(name: String): Boolean = false

    /** Whether a player's name may stand where [name]'s subcommand would: `/party Notch`. */
    fun takesNames(name: String): Boolean = false

    fun knows(key: String): Boolean = key in lines

    object Empty : Lexicon {
        override val lines: Map<String, String> = emptyMap()
        override val commands: Set<String> = emptySet()
        override fun prior(key: String): Double = 0.0
        override fun canonical(key: String): String = key
        override fun family(name: String): Collection<String> = listOf(name)
        override fun leadsTo(key: String, island: String): Boolean = false
        override fun open(key: String): Boolean = false
        override fun appliesTo(context: ContextSnapshot): Boolean = false
        override fun answers(cue: String): Collection<String> = emptyList()
    }
}
