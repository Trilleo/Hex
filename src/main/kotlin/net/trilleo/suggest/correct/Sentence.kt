package net.trilleo.suggest.correct

import java.util.*

/**
 * One word of a message.
 *
 * @property text the word as typed, without the punctuation around it.
 * @property plain whether it is made of letters and nothing else. Everything that is not, `f7`, `x_Steve_x`,
 *   `play.hypixel.net`, `[item]`, is there to be stepped over.
 * @property follows whether only spaces lie between it and the word before.
 */
class Word(val text: String, val start: Int, val end: Int, val plain: Boolean, val follows: Boolean) {
    val folded: String = text.lowercase(Locale.ROOT).replace('’', '\'')

    /** Letters held down for effect, `yesss` and `noooo`, or laughter. Nobody wants those corrected. */
    val playful: Boolean get() = HELD.containsMatchIn(folded) || LAUGHTER.matches(folded)

    /** Capitals anywhere but at the front: an acronym, or a name with a style of its own. */
    val styled: Boolean get() = text.drop(1).any { it.isUpperCase() }

    private companion object {
        val HELD = Regex("(.)\\1\\1")
        val LAUGHTER = Regex("[bm]?w?[ha]{4,}|[he]{4,}|[ja]{4,}|[xd]{3,}|[lo]{4,}|(?:lma+o+)+")
    }
}

/** A message split into words that remember where they were. */
class Sentence(text: String, offset: Int = 0) {
    val words: List<Word>

    /** Whether it ends in a full stop or the like, so that whatever is typed next has nothing to do with it. */
    private val ended = text.trimEnd().lastOrNull()?.let { !it.isLetterOrDigit() } ?: false

    init {
        val found = ArrayList<Word>()
        var follows = false
        CHUNK.findAll(text).forEach { chunk ->
            val raw = chunk.value
            // Anything with one of these inside it is an address, a time, a path, an emote or a placeholder.
            val opaque = raw.any { it in INSIDES } || raw.dropLastWhile { it == '.' }.contains('.')
            if (opaque) {
                found += Word(raw, offset + chunk.range.first, offset + chunk.range.last + 1, plain = false, follows)
                follows = raw.last() !in STOPS
                return@forEach
            }
            var end = 0
            PIECE.findAll(raw).forEach { piece ->
                if (piece.range.first > end) follows = false
                val start = offset + chunk.range.first + piece.range.first
                val plain = piece.value.all { it.isAsciiLetter() || it == '\'' || it == '’' }
                found += Word(piece.value, start, start + piece.value.length, plain, follows)
                follows = true
                end = piece.range.last + 1
            }
            if (end < raw.length) follows = false
        }
        words = found
    }

    /** Word [i] in lower case, or nothing when there is none: before the first, after the last, across a comma. */
    fun at(i: Int, from: Int): String {
        if (i !in words.indices) return ""
        for (k in minOf(i, from) + 1..maxOf(i, from)) if (!words[k].follows) return ""
        return words[i].folded
    }

    /** Whether word [i], which may not be written yet, belongs to the same stretch of words as [from] before it. */
    fun reaches(i: Int, from: Int): Boolean {
        for (k in from + 1..minOf(i, words.lastIndex)) if (!words[k].follows) return false
        return i in words.indices || !ended
    }

    private companion object {
        val CHUNK = Regex("\\S+")

        /** Letters, digits and what may sit between them. The apostrophe only counts inside a word. */
        val PIECE = Regex("[\\p{L}\\p{N}]+(?:['’][\\p{L}\\p{N}]+)*")
        const val INSIDES = "_/\\@#:<>[]{}*=+$%&^~|"
        const val STOPS = ".,;!?)"

        fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'
    }
}
