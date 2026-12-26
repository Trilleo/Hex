package net.trilleo.suggest.correct

/** What sort of mistake an [Edit] puts right, for the word shown beside it. */
enum class Mistake {
    SPELLING,
    GRAMMAR,

    /** The command does not exist. */
    COMMAND,

    /** The command exists and what follows it does not. */
    ARGUMENT,

    /** The slash is missing, or is not a slash. */
    SLASH;

    val labelKey: String get() = "hex.suggest.fix.kind.${name.lowercase()}"
}

/**
 * One change to a line: the letters from [start] up to [end] become [text].
 *
 * @property proven whether the server has already turned the line down, so that sending it anyway settles nothing.
 */
class Edit(val start: Int, val end: Int, val text: String, val mistake: Mistake, val proven: Boolean = false)

/**
 * Every change a line needs, and what it comes to.
 *
 * @property line the line as typed. A correction is only any use for exactly this line.
 * @property edits in order, and never overlapping.
 */
class Correction private constructor(val line: String, val edits: List<Edit>) {

    /** The line with every change made. */
    val fixed: String = buildString {
        var at = 0
        edits.forEach { edit ->
            append(line, at, edit.start).append(edit.text)
            at = edit.end
        }
        append(line, at, line.length)
    }

    /** Where in [fixed] a cursor at [position] of [line] belongs, so that fixing a word does not move the player. */
    fun moved(position: Int): Int {
        var shift = 0
        for (edit in edits) {
            if (position <= edit.start && position < edit.end) break
            if (position < edit.end) return edit.start + shift + edit.text.length
            shift += edit.text.length - (edit.end - edit.start)
        }
        return (position + shift).coerceIn(0, fixed.length)
    }

    companion object {
        /** Puts [edits] in order, dropping any that would change nothing or that run into an earlier one. */
        fun of(line: String, edits: List<Edit>): Correction? {
            val kept = ArrayList<Edit>()
            edits.sortedBy { it.start }.forEach { edit ->
                if (line.substring(edit.start, edit.end) == edit.text) return@forEach
                if (kept.isEmpty() || edit.start >= kept.last().end) kept += edit
            }
            return if (kept.isEmpty()) null else Correction(line, kept)
        }
    }
}
