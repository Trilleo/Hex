package net.trilleo.suggest.correct

/**
 * The English dictionary, sorted, with how common each word is.
 *
 * Looking for near words means comparing with all of them, and there are over a hundred thousand. Sorted, each word
 * shares most of its beginning with the one before, so [near] keeps the part of the [SlipTable] they have in common and
 * skips every word that begins with letters already known to be hopeless. What is left takes about a millisecond, with
 * no index to build or to hold in memory.
 */
class WordList(entries: Map<String, Int>) {
    private val words: Array<String> =
        entries.keys.filter { it.length <= SlipTable.LONGEST }.sorted().toTypedArray()
    private val levels = ByteArray(words.size) { entries.getValue(words[it]).toByte() }

    /** How many letters each word shares with the one before it. */
    private val shared = ByteArray(words.size) { i ->
        if (i == 0) 0 else words[i].commonPrefixWith(words[i - 1]).length.toByte()
    }

    val size: Int get() = words.size

    /** How common [word] is, 1 being the commonest, or null when it is not a word. Expects lower case. */
    fun level(word: String): Int? = words.binarySearch(word).takeIf { it >= 0 }?.let { levels[it].toInt() }

    /** Whether a fairly common word goes on from [beginning], so that somebody still typing may well be typing that. */
    fun begins(beginning: String): Boolean {
        var i = words.binarySearch(beginning).let { if (it < 0) -it - 1 else it }
        while (i < words.size && words[i].startsWith(beginning)) if (levels[i++] <= FAIRLY_COMMON) return true
        return false
    }

    /** Hands every word that could have come out as [typed], for no more than [limit], to [found]. */
    internal fun near(typed: String, limit: Double, found: (word: String, level: Int, cost: Double) -> Unit) {
        if (typed.isEmpty() || typed.length > SlipTable.LONGEST) return
        val table = SlipTable(typed)
        var filled = 0
        var hopeless = Int.MAX_VALUE
        for (i in words.indices) {
            val same = shared[i].toInt()
            if (same >= hopeless) continue
            hopeless = Int.MAX_VALUE
            val word = words[i]
            var depth = minOf(same, filled)
            while (depth < word.length) {
                table.extend(depth + 1, word[depth])
                depth++
                if (table.hopeless(depth, limit)) {
                    hopeless = depth
                    break
                }
            }
            filled = depth
            if (hopeless != Int.MAX_VALUE) continue
            val cost = table.cost(depth)
            if (cost <= limit) found(word, levels[i].toInt(), cost)
        }
    }

    companion object {
        /** The grade of words that are recognised and never offered. */
        const val NEVER_OFFERED = 99

        private const val FAIRLY_COMMON = 35

        /** Reads the bundled format: `#20` begins the words of grade 20, and `//` is a remark. */
        fun parse(lines: Sequence<String>): WordList {
            val entries = HashMap<String, Int>(1 shl 18)
            var level = NEVER_OFFERED
            lines.forEach { line ->
                when {
                    line.startsWith("#") -> level = line.substring(1).trim().toInt()
                    line.isEmpty() || line.startsWith("//") -> Unit
                    else -> entries[line] = level
                }
            }
            return WordList(entries)
        }
    }
}
