package net.trilleo.suggest.correct

/** How far to go with a message. Each level does what the one before it does and more. */
enum class ChatFixes {
    OFF,

    /** Misspelled words. */
    SPELLING,

    /** And words that are the wrong ones: see [Phrasing]. */
    MISTAKES,

    /** And the apostrophes and capitals people leave out on purpose. */
    EVERYTHING,
}

/** Reads a message the way someone reading over the player's shoulder would, and says as little as they would. */
class ChatCorrector(private val speller: Speller, private val handsOff: HandsOff) {

    /**
     * What is wrong with [text], which begins at [offset] of the line it is part of.
     *
     * @param sure how certain a spelling correction has to be, from 0 to 1.
     * @param settled whether the player has stopped typing, and with it finished the last word.
     */
    fun check(text: String, offset: Int, level: ChatFixes, sure: Double, settled: Boolean): List<Edit> {
        if (level == ChatFixes.OFF) return emptyList()
        val sentence = Sentence(text, offset)
        val words = sentence.words
        if (words.isEmpty()) return emptyList()
        val writing = !text.last().isWhitespace() && words.last().end == offset + text.length
        val finished = if (writing && !settled) words.size - 1 else words.size

        val english = english(words)
        val edits = ArrayList<Edit>()
        for (i in 0 until finished) {
            val word = words[i]
            if (!word.plain || word.playful) continue
            // Pausing in the middle of a long word is not finishing it.
            if (writing && i == words.size - 1 && speller.unfinished(word.text)) continue
            val typo = speller.isTypo(word.text)
            if (!typo && (word.styled || !english)) continue
            val namelike = word.text[0].isUpperCase() && sentence.at(i - 1, i).isNotEmpty()
            val verdict = speller.judge(word.text.replace('’', '\''), namelike)
            if (verdict == null || verdict.sure < sure) continue
            edits += Edit(word.start, word.end, verdict.target, Mistake.SPELLING)
        }
        if (level >= ChatFixes.MISTAKES) {
            Phrasing.check(sentence, speller, level == ChatFixes.EVERYTHING, finished, settled)
                .filterTo(edits) { edit -> words.none { it.start == edit.start && handsOff.isPlayer(it.text) } }
        }
        return edits
    }

    /**
     * Whether the message is in English at all, going by whether most of it is.
     *
     * Hypixel is full of people speaking something else, and to an English dictionary every one of their words is a
     * mistake. A message of nothing but unknown words is left alone for the same reason.
     */
    private fun english(words: List<Word>): Boolean {
        val plain = words.filter { it.plain && !it.playful }
        val known = plain.count { speller.knows(it.folded) || speller.isTypo(it.folded) }
        return known * 2 > plain.size || known > 0 && plain.size == 2
    }
}
