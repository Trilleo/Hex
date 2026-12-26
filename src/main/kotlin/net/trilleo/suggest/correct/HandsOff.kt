package net.trilleo.suggest.correct

import java.util.*

/**
 * The words that are nobody's to correct: players' names, and the made-up words Skyblock is full of.
 *
 * Being on this list does two things. The word itself is never touched. And it stands in the way of its neighbours: a
 * word that looks most like a name on this list is taken for a slip of that name and left as it is, because turning
 * `Stvee` into `sieve` is worse than saying nothing, and so is guessing which player was meant.
 *
 * Everything beyond the built-in words is collected while playing and only ever kept in memory.
 */
class HandsOff(builtIn: Collection<String> = emptyList()) {
    private val fixed: Set<String> = builtIn.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }

    /** Newest last, so that a long session forgets what it saw first. */
    private val seen = LinkedHashSet<String>()

    /** What Skyblock's items, mobs and places are called, lower-cased, as far as the live repositories know. */
    private var names: Set<String> = emptySet()

    /** The players who are around or known, lower-cased. */
    private var people: Set<String> = emptySet()

    /** Bumped whenever a word is added, so that whatever was decided without it can be decided again. */
    var revision: Int = 0
        private set

    /** Replaces the players' names, since who is around changes by the minute. */
    fun meet(names: Collection<String>) {
        val folded = names.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        if (folded == people) return
        people = folded
        revision++
    }

    /** Replaces the words Skyblock's own names are made of. See [Corrector.unusual]. */
    fun know(words: Set<String>) {
        if (words == names) return
        names = words
        revision++
    }

    /** Whether there is a player called [word] around, or one the player deals with. */
    fun isPlayer(word: String): Boolean = word.lowercase(Locale.ROOT) in people

    /**
     * Takes in every word of [text], which has to be something the game wrote rather than something a player typed:
     * an item's name or its lore, the scoreboard, an announcement. Words the [dictionary] has are left out, since they
     * are spelled right already and are perfectly good answers.
     */
    internal fun learn(text: String, dictionary: WordList) {
        unusual(text, dictionary).filter { it !in fixed && it !in names }.forEach { if (seen.add(it)) revision++ }
        while (seen.size > MOST) seen.remove(seen.first())
    }

    /** Whether [word] is one of these, whatever its capitals and with or without a plural or possessive ending. */
    fun covers(word: String): Boolean {
        val folded = word.lowercase(Locale.ROOT)
        return listed(folded) || listed(folded.removeSuffix("'s")) || folded.length > SHORTEST && listed(folded.removeSuffix("s"))
    }

    private fun listed(word: String): Boolean = word in fixed || word in seen || word in names || word in people

    /** Everything on the list, lower-cased. */
    fun all(): Sequence<String> = fixed.asSequence() + seen.asSequence() + names.asSequence() + people.asSequence()

    /** The players' names alone, lower-cased. */
    fun players(): Collection<String> = people

    internal companion object {
        private val WORD = Regex("[A-Za-z][A-Za-z']*")

        /** Lore is full of roman numerals and units, which would stand in the way of half the short words there are. */
        private const val SHORTEST = 4

        private const val MOST = 4000

        /** The words of [text] that the [dictionary] does not have, lower-cased. */
        fun unusual(text: String, dictionary: WordList): Sequence<String> = WORD.findAll(text)
            .map { it.value.lowercase(Locale.ROOT).trim('\'').removeSuffix("'s") }
            .filter { it.length >= SHORTEST && dictionary.level(it) == null }
    }
}
