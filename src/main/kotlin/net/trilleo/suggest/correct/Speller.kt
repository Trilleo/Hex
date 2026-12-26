package net.trilleo.suggest.correct

import java.util.*

/**
 * Tells a misspelled word from one that is merely unusual.
 *
 * @param typos misspellings with one obvious meaning. These settle the short words, where distance alone cannot: `teh`
 *   is as near to *tea* as it is to *the*, and everyone knows which it is.
 */
class Speller(private val words: WordList, private val typos: Map<String, String>, private val handsOff: HandsOff) {

    private class Answer(val verdict: Odds.Verdict?)

    /** What was decided about recent words. A message is looked at again on every letter added to it. */
    private val recent = object : LinkedHashMap<String, Answer>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Answer>?): Boolean = size > REMEMBERED
    }
    private var decidedAt = -1

    /** Forgets what was decided, for when who is around has changed. */
    fun forget() = recent.clear()

    /** Whether [word] is right as it stands: in the dictionary, or not ours to judge. */
    fun knows(word: String): Boolean {
        val folded = word.lowercase(Locale.ROOT)
        if (folded in typos) return false
        return words.level(folded) != null || words.level(folded.removeSuffix("'s")) != null || handsOff.covers(folded) ||
                built(folded.removeSuffix("'s"))
    }

    /**
     * Whether [word] is put together from words the way English does it: `unfiled`, `playhead`, `globals`.
     *
     * No dictionary holds all of these, and each is one slip from something it holds. Both halves have to be common,
     * or a compound could be found in nearly anything.
     */
    private fun built(word: String): Boolean {
        fun common(part: String) = part.length >= PART && (words.level(part) ?: WordList.NEVER_OFFERED) <= COMMON
        if (word.endsWith("s") && common(word.dropLast(1))) return true
        if (ENDINGS.any { word.endsWith(it) && common(word.removeSuffix(it)) }) return true
        if (BEGINNINGS.any { word.startsWith(it) && word.length >= it.length + 4 && common(word.removePrefix(it)) }) return true
        return (PART..word.length - PART).any { common(word.substring(0, it)) && common(word.substring(it)) }
    }

    /** How common [word] is, or null when it is not in the dictionary. */
    fun level(word: String): Int? = words.level(word.lowercase(Locale.ROOT))

    fun isTypo(word: String): Boolean = word.lowercase(Locale.ROOT) in typos

    /** Whether [word] may be the beginning of a longer one the player has not finished. */
    fun unfinished(word: String): Boolean {
        val folded = word.lowercase(Locale.ROOT)
        return folded !in typos && words.begins(folded)
    }

    /**
     * What [word] was meant to be, spelled with its capitals, or null when it is right or could be anything.
     *
     * @param namelike whether it is written the way a name is, which makes an unknown word much less surprising.
     */
    internal fun judge(word: String, namelike: Boolean): Odds.Verdict? {
        val folded = word.lowercase(Locale.ROOT)
        if (handsOff.covers(folded)) return null
        typos[folded]?.let { return Odds.Verdict(capitals(word, it), LISTED) }
        if (folded.length < SHORTEST || knows(folded)) return null

        if (decidedAt != handsOff.revision) recent.clear()
        decidedAt = handsOff.revision
        val verdict = recent.getOrPut(if (namelike) "$folded^" else folded) { Answer(decide(folded, namelike)) }.verdict
        return verdict?.let { Odds.Verdict(capitals(word, it.target), it.sure) }
    }

    private fun decide(word: String, namelike: Boolean): Odds.Verdict? {
        val limit = SlipTable.allowance(word.length)
        val rivals = ArrayList<Odds.Rival>()
        words.near(word, limit) { near, level, cost ->
            // A word that is not to be offered is still a reason not to offer its neighbour.
            rivals += Odds.Rival(near.takeIf { level < WordList.NEVER_OFFERED }, cost + rarity(level))
        }
        if (rivals.none { it.target != null }) return null
        handsOff.all().forEach { special ->
            SlipTable.cost(word, special, limit)?.let { rivals += Odds.Rival(null, it + SPECIAL) }
        }
        return Odds.decide(rivals, Odds.stranger(word.length, if (namelike) NAMES else UNKNOWN))
    }

    companion object {
        /** Gives [fixed] the capitals [typed] had: all of them, the first one, or none. */
        fun capitals(typed: String, fixed: String): String = when {
            typed.length > 1 && typed.none { it.isLowerCase() } -> fixed.uppercase(Locale.ROOT)
            typed.first().isUpperCase() -> fixed.replaceFirstChar { it.uppercaseChar() }
            else -> fixed
        }

        /** The cost of a word of each grade turning up. See `tools/build_words.py` for the grades. */
        private fun rarity(level: Int): Double = when {
            level <= 1 -> 6.0
            level <= 10 -> 8.0
            level <= 20 -> 9.2
            level <= 35 -> 11.0
            level <= 40 -> 12.0
            else -> 13.0
        }

        /** A Skyblock word or a name is about as likely as a common word, and a tie with one is a reason to be quiet. */
        private const val SPECIAL = 8.0

        /** How often a word in chat is one no list has. */
        private const val UNKNOWN = 0.05

        /** The same for a word with a capital in the middle of a sentence. */
        private const val NAMES = 0.9

        /** Not a guess, but not to be put above every threshold either. */
        private const val LISTED = 0.995

        /** Any three letters are one slip from a dozen words. */
        private const val SHORTEST = 4

        /** The shortest half of a compound, and how common both halves have to be. */
        private const val PART = 3
        private const val COMMON = 35

        private val ENDINGS = listOf("ly", "ness", "less", "like")
        private val BEGINNINGS = listOf("un", "re", "de", "sub", "pre", "non", "mis", "out", "over", "anti", "multi", "semi", "super")

        private const val REMEMBERED = 256
    }
}
