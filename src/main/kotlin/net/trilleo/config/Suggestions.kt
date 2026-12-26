package net.trilleo.config

import java.util.*

/**
 * Ranks a field's possible values against what has been typed so far, for the completion popup
 * [net.trilleo.config.gui.ConfigEntryList] draws on a [TextEntry] that offers one.
 *
 * Deliberately free of any GUI type, like the rest of this package: it says which candidates are worth
 * offering and in what order, not how they are drawn.
 *
 * **Four tiers, in the order a player expects to see them.** The values this is built for are namespaced ids
 * such as `minecraft:zombie`, and nobody types the namespace — they type `zomb`. So a match on the part after
 * the colon comes first and a match on the whole id second. After those come matches further in: at the start of
 * a word, which is how `cave_spider` is found by typing `spider` and `Lord Jawbus` by typing `jaw`, and last of
 * all in the middle of one, as in `Banker Broadjaw`.
 */
object Suggestions {

    /**
     * How many candidates are ever returned.
     *
     * The popup shows a handful at a time and the rest are reached with the arrow keys, so this is about how
     * far walking the list is worth going, not about what fits on screen. An empty field offers the first
     * [LIMIT] of everything, which is what makes the vocabulary browsable before you know what is in it.
     */
    const val LIMIT: Int = 64

    /** [candidates] worth offering for [typed], best first, at most [limit] of them. */
    fun rank(candidates: List<String>, typed: String, limit: Int = LIMIT): List<String> {
        if (candidates.isEmpty()) return emptyList()

        val needle = typed.trim().lowercase(Locale.ROOT)
        if (needle.isEmpty()) return candidates.take(limit)

        val pathPrefix = ArrayList<String>()
        val idPrefix = ArrayList<String>()
        val wordStart = ArrayList<String>()
        val anywhere = ArrayList<String>()

        candidates.forEach { candidate ->
            // A candidate lands in exactly one tier — the first that accepts it — so the concatenation below
            // cannot repeat one.
            when {
                candidate.startsWith(needle, candidate.indexOf(':') + 1, ignoreCase = true) -> pathPrefix
                candidate.startsWith(needle, ignoreCase = true) -> idPrefix
                startsWord(candidate, needle) -> wordStart
                candidate.contains(needle, ignoreCase = true) -> anywhere
                else -> null
            }?.add(candidate)
        }

        return (pathPrefix + idPrefix + wordStart + anywhere).take(limit)
    }

    private fun startsWord(candidate: String, needle: String): Boolean {
        var at = candidate.indexOf(needle, ignoreCase = true)
        while (at > 0 && candidate[at - 1].isLetterOrDigit()) at = candidate.indexOf(needle, at + 1, ignoreCase = true)
        return at >= 0
    }

    /** The same for a field holding several values with commas between them, for the one being typed. */
    fun rankInList(candidates: List<String>, typed: String, limit: Int = LIMIT): List<String> {
        val before = typed.substringBeforeLast(SEPARATOR, "").split(SEPARATOR).map { it.trim().lowercase(Locale.ROOT) }
        val left = if (before.all { it.isEmpty() }) candidates else candidates.filter { it.lowercase(Locale.ROOT) !in before }
        return rank(left, typed.substringAfterLast(SEPARATOR), limit)
    }

    /** What such a field holds once [pick] has been taken for the value being typed. */
    fun pickInList(typed: String, pick: String): String {
        val before = typed.substringBeforeLast(SEPARATOR, "").trimEnd()
        return if (before.isEmpty()) pick else "$before$SEPARATOR $pick"
    }

    private const val SEPARATOR = ','
}
