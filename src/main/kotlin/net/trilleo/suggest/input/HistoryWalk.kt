package net.trilleo.suggest.input

/**
 * A walk back through sent lines that begin the way the player's does.
 *
 * Vanilla's own history ignores what is in the box. With `/warp ` typed, what ↑ should reach is the last `/warp`, not
 * whatever was sent last, which is how a shell has done it for decades.
 *
 * Separate from vanilla's walk and never mixed with it: this keeps its own place and its own copy of the draft.
 *
 * @param sent every sent line, oldest first, as the chat box holds them.
 */
class HistoryWalk private constructor(private val draft: String, private val matches: List<String>) {

    /** Where the walk is: 0 is the newest match, and -1 is back at the draft. */
    private var at: Int = -1

    val atDraft: Boolean get() = at < 0

    /** One step further back. Stays on the oldest match rather than wrapping. */
    fun older(): String {
        if (at < matches.size - 1) at++
        return matches[at]
    }

    /** One step forward, ending on the draft. */
    fun newer(): String {
        if (at >= 0) at--
        return if (at < 0) draft else matches[at]
    }

    companion object {
        /** Starts a walk from [draft], or returns null when no sent line continues it. */
        fun from(draft: String, sent: List<String>): HistoryWalk? {
            if (!searches(draft)) return null
            val matches = LinkedHashSet<String>()
            for (i in sent.indices.reversed()) {
                val line = sent[i]
                if (line.length > draft.length && line.startsWith(draft, ignoreCase = true)) matches += line
            }
            return if (matches.isEmpty()) null else HistoryWalk(draft, matches.toList())
        }

        /** Whether there is enough of a command here to search for. A bare slash is not, and chat never is. */
        fun searches(draft: String): Boolean = draft.startsWith("/") && draft.length > 1 && !draft[1].isWhitespace()
    }
}
