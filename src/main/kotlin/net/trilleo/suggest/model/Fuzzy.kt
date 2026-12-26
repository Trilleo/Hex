package net.trilleo.suggest.model

/**
 * How well what the player has typed matches a candidate line.
 *
 * The one signal here that is **not** learned, and that is the point: it is the only thing in the ranker that
 * expresses what the player has said out loud rather than what they have done in the past. Habit is allowed to
 * reorder the things that match; it is never allowed to promote something that does not.
 *
 * Scoring is by tier rather than by one similarity number. Tiers are cheap, they are stable (a candidate cannot
 * drift between ranks because one character changed somewhere else) and they are *explicable*. The gaps between
 * them are what the ranker's learned weight scales, so how much a better match is worth against a stronger habit
 * remains something the player teaches it.
 */
object Fuzzy {

    /** Exactly what was typed. */
    private const val EXACT = 1.0

    /** The candidate begins with what was typed: the ordinary completion case. */
    private const val PREFIX = 0.95

    /** Some later word of the candidate begins with it: `dun` finding `warp dungeon_hub`. */
    private const val WORD_PREFIX = 0.6

    /** Each typed word matches the candidate's word in the same place: `w dun`, or `warp dh`. */
    private const val WORDS = 0.7

    /** It appears somewhere inside, not at a word boundary. */
    private const val CONTAINS = 0.4

    /** The characters appear in order but not together. Scaled by how tightly packed they are. */
    private const val SUBSEQUENCE_BASE = 0.1
    private const val SUBSEQUENCE_SPAN = 0.2

    // How good one word's match is, as a share of WORDS.
    private const val WORD_BEGINS = 0.95
    private const val WORD_INITIALS = 0.8
    private const val WORD_SLIP = 0.55

    /** Characters that begin a new word in a command line. */
    private val WORD_BREAKS = charArrayOf(' ', '_', '-', '.', ':')

    /**
     * How well [candidate] matches [typed], from 0 (not at all) to 1 (exactly).
     *
     * A zero is a veto, not a low score: [Ranker] drops those candidates before scoring rather than letting a
     * strong enough habit outweigh them. Blank input matches everything equally, which is what makes the
     * empty-chat-box surface rank on context alone.
     *
     * Case-insensitive throughout, with the `ignoreCase` overloads rather than by folding the strings: this runs
     * against every candidate on every keystroke. The word-by-word tier splits both sides, so it comes last and
     * only for what nothing cheaper matched.
     */
    fun score(typed: String, candidate: String): Double {
        if (typed.isEmpty()) return EXACT
        if (candidate.equals(typed, ignoreCase = true)) return EXACT
        if (candidate.startsWith(typed, ignoreCase = true)) return PREFIX

        val at = candidate.indexOf(typed, ignoreCase = true)
        val inside = when {
            at <= 0 -> 0.0
            candidate[at - 1] in WORD_BREAKS -> WORD_PREFIX
            else -> CONTAINS
        }
        if (inside == WORD_PREFIX) return inside
        return maxOf(inside, words(typed, candidate), subsequence(typed, candidate))
    }

    /**
     * Matches word against word, which is what lets a slip or a set of initials through: `wrap dungeon_hub`
     * against `warp dungeon_hub`, `warp dh` against the same.
     *
     * A single typed word may match any word of the candidate, since `dh` on its own is a perfectly clear way to
     * ask for the Dungeon Hub. Several words have to line up from the start, because by then the player is spelling
     * out a line. Every word has to match something, so one good word cannot carry a wrong one.
     */
    private fun words(typed: String, candidate: String): Double {
        val wanted = typed.trimEnd().split(' ')
        val offered = candidate.split(' ')
        // A trailing space says the word before it is finished.
        val finished = typed.endsWith(' ')

        if (wanted.size == 1 && !finished) {
            val best = offered.maxOf { word(wanted[0], it, whole = false) }
            return best * WORDS
        }
        if (wanted.size > offered.size) return 0.0
        var sum = 0.0
        for (i in wanted.indices) {
            val whole = finished || i < wanted.size - 1
            val quality = word(wanted[i], offered[i], whole)
            if (quality <= 0.0) return 0.0
            sum += quality
        }
        return sum / wanted.size * WORDS
    }

    /**
     * How well one typed word matches one candidate word. [whole] says the player has finished typing it, so it is
     * compared against the whole of [offered] rather than against as much of it as has been typed.
     */
    private fun word(wanted: String, offered: String, whole: Boolean): Double {
        if (wanted.isEmpty()) return 0.0
        if (offered.equals(wanted, ignoreCase = true)) return 1.0
        if (offered.startsWith(wanted, ignoreCase = true)) return WORD_BEGINS
        if (initials(wanted, offered)) return WORD_INITIALS
        if (wanted.length < SHORTEST_SLIP) return 0.0

        val budget = Near.budget(wanted.length)
        val against = if (whole || offered.length <= wanted.length) offered else offered.substring(0, wanted.length)
        return if (Near.distance(wanted, against, budget) != null) WORD_SLIP else 0.0
    }

    /** Whether [wanted] is the first letters of [offered]'s parts: `dh` for `dungeon_hub`. */
    private fun initials(wanted: String, offered: String): Boolean {
        if (wanted.length < 2 || offered.length <= wanted.length) return false
        var matched = 0
        for (i in offered.indices) {
            if (i > 0 && offered[i - 1] !in WORD_BREAKS) continue
            if (matched >= wanted.length || !offered[i].equals(wanted[matched], ignoreCase = true)) return false
            matched++
        }
        return matched == wanted.length
    }

    /**
     * The score for [typed]'s characters appearing in [candidate] in order but apart, or 0 if they do not.
     *
     * The first character has to start a word. Without that this tier matches almost anything against almost
     * anything, and the list fills with lines the player cannot see the reason for. After that it is weighted by
     * how much of the candidate the match had to span.
     */
    private fun subsequence(typed: String, candidate: String): Double {
        if (candidate.length < typed.length) return 0.0
        var best = 0.0
        for (start in candidate.indices) {
            if (start > 0 && candidate[start - 1] !in WORD_BREAKS) continue
            if (!candidate[start].equals(typed[0], ignoreCase = true)) continue
            var t = 0
            var last = start
            for (c in start until candidate.length) {
                if (!candidate[c].equals(typed[t], ignoreCase = true)) continue
                last = c
                if (++t == typed.length) break
            }
            if (t < typed.length) break
            val density = typed.length.toDouble() / (last - start + 1).toDouble()
            best = maxOf(best, SUBSEQUENCE_BASE + SUBSEQUENCE_SPAN * density)
        }
        return best
    }

    /**
     * The part of [candidate] that would be appended to complete [typed], or null when it is not a prefix.
     *
     * The inline ghost text can only ever show a *suffix*: it is drawn after the cursor, so a candidate that
     * does not literally continue what was typed cannot be rendered that way, however well it scores. This is
     * the test for that, kept next to the scoring it has to agree with.
     */
    fun completionOf(typed: String, candidate: String): String? {
        if (!candidate.startsWith(typed, ignoreCase = true) || candidate.length <= typed.length) return null
        return candidate.substring(typed.length)
    }

    /** Below this a word says too little for one wrong letter in it to be recognisable. */
    private const val SHORTEST_SLIP = 3
}
