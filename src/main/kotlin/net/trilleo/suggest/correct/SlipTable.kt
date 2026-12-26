package net.trilleo.suggest.correct

/**
 * How unlikely one word is to have come out as another, by the ways fingers actually go wrong.
 *
 * [net.trilleo.suggest.model.Near] counts slips, which is enough to answer a line already known to be wrong. Speaking
 * up unasked takes more: `hte` and `hue` are both one slip from something, and only one of them is a slip anybody
 * makes. So every kind of slip has a price here, in nats, the unit [Odds] works in. Swapping two neighbours is cheap,
 * hitting the key next door is a little dearer, and replacing a letter with one from across the keyboard is dear.
 *
 * The table is filled one letter of the intended word at a time, and every row stays readable. That is what lets
 * [WordList.near] walk a sorted dictionary and redo only the letters that differ from the word before.
 */
internal class SlipTable(typed: String) {
    private val typed = typed.lowercase()
    private val rows = Array(LONGEST + 1) { DoubleArray(typed.length + 1) }
    private val lowest = DoubleArray(LONGEST + 1)
    private val meant = CharArray(LONGEST)

    init {
        for (j in 1..typed.length) rows[0][j] = rows[0][j - 1] + extra(j - 1)
    }

    /** Sets letter number [depth] of the intended word, counting from 1. Those before it must already be set. */
    fun extend(depth: Int, letter: Char) {
        val c = letter.lowercaseChar()
        meant[depth - 1] = c
        val row = rows[depth]
        val above = rows[depth - 1]
        row[0] = above[0] + missing(depth - 1)
        var low = row[0]
        for (j in 1..typed.length) {
            val t = typed[j - 1]
            var cost = minOf(
                above[j - 1] + replaced(c, t, first = depth == 1 && j == 1),
                above[j] + missing(depth - 1),
                row[j - 1] + extra(j - 1),
            )
            if (depth > 1 && j > 1 && c != t && c == typed[j - 2] && meant[depth - 2] == t) {
                cost = minOf(cost, rows[depth - 2][j - 2] + SWAPPED)
            }
            row[j] = cost
            if (cost < low) low = cost
        }
        lowest[depth] = low
    }

    /** The price of the whole of what was typed, had the first [depth] letters been the whole of what was meant. */
    fun cost(depth: Int): Double = rows[depth][typed.length]

    /** Whether nothing that begins with the first [depth] letters can come in under [limit]. A swap reaches back two rows. */
    fun hopeless(depth: Int, limit: Double): Boolean = lowest[depth] > limit && lowest[depth - 1] > limit

    /** A letter typed that was not meant. */
    private fun extra(at: Int): Double {
        val c = typed[at]
        return when {
            c in SEPARATORS -> SEPARATOR_EXTRA
            c == '\'' -> APOSTROPHE
            c.isDigit() -> DIGIT
            at > 0 && c == typed[at - 1] -> DOUBLED
            at > 0 && beside(c, typed[at - 1]) || at + 1 < typed.length && beside(c, typed[at + 1]) -> NEIGHBOUR_EXTRA
            else -> EXTRA
        } + if (at == 0) FIRST else 0.0
    }

    /** A letter meant that was not typed. */
    private fun missing(at: Int): Double {
        val c = meant[at]
        return when {
            c in SEPARATORS -> SEPARATOR_MISSING
            c == '\'' -> APOSTROPHE
            c.isDigit() -> DIGIT
            at > 0 && c == meant[at - 1] -> DOUBLED
            else -> MISSING
        } + if (at == 0) FIRST else 0.0
    }

    private fun replaced(meant: Char, typed: Char, first: Boolean): Double {
        if (meant == typed) return 0.0
        return when {
            meant in SEPARATORS && typed in SEPARATORS -> SEPARATOR_SWAPPED
            meant.isDigit() || typed.isDigit() -> DIGIT
            meant in VOWELS && typed in VOWELS -> SOUNDS_ALIKE
            ALIKE.any { meant in it && typed in it } -> SOUNDS_ALIKE
            beside(meant, typed) -> NEIGHBOUR
            else -> REPLACED
        } + if (first) FIRST else 0.0
    }

    companion object {
        /** Longer than any word or command worth comparing. */
        const val LONGEST = 48

        /** The price of [typed] standing for [meant], or null when it is over [limit]. */
        fun cost(typed: String, meant: String, limit: Double): Double? {
            if (typed.isEmpty() || typed.length > LONGEST || meant.length > LONGEST) return null
            val table = SlipTable(typed)
            for (i in meant.indices) {
                table.extend(i + 1, meant[i])
                if (table.hopeless(i + 1, limit)) return null
            }
            return table.cost(meant.length).takeIf { it <= limit }
        }

        /**
         * The most a word of this length may cost and still be recognisably another: one slip in a short word, two in a
         * long one, three in a very long one. Without it, length alone would excuse any number of them.
         */
        fun allowance(length: Int): Double = when {
            length < 3 -> 0.0
            length < 5 -> 4.7
            length < 8 -> 5.9
            length < 12 -> 8.6
            else -> 11.0
        }

        private fun beside(a: Char, b: Char): Boolean = NEIGHBOURS[a]?.contains(b) == true

        private const val SWAPPED = 2.8
        private const val DOUBLED = 2.6
        private const val SOUNDS_ALIKE = 3.2
        private const val NEIGHBOUR = 3.4
        private const val NEIGHBOUR_EXTRA = 3.7
        private const val MISSING = 3.7
        private const val EXTRA = 4.6
        private const val REPLACED = 5.0
        private const val DIGIT = 7.0
        private const val APOSTROPHE = 1.0
        private const val SEPARATOR_SWAPPED = 0.6
        private const val SEPARATOR_MISSING = 1.2
        private const val SEPARATOR_EXTRA = 1.6

        /** People look at the first letter they press. */
        private const val FIRST = 1.5

        /** What `dungeon hub`, `dungeon_hub` and `dungeon-hub` disagree about. */
        private const val SEPARATORS = " _-"
        private const val VOWELS = "aeiouy"
        private val ALIKE = listOf("ck", "cs", "sz", "gj", "mn", "kq")

        private val KEYS = listOf("qwertyuiop" to 0.0, "asdfghjkl" to 0.25, "zxcvbnm" to 0.75)

        /** The keys within reach of each key, on the layout Minecraft assumes as well. */
        private val NEIGHBOURS: Map<Char, String> = buildMap {
            val places = KEYS.flatMapIndexed { row, (keys, shift) -> keys.mapIndexed { i, c -> Triple(c, row, i + shift) } }
            places.forEach { (c, row, x) ->
                put(c, places.filter { (other, r, at) ->
                    other != c && kotlin.math.abs(r - row) <= 1 && kotlin.math.abs(at - x) <= 1.0
                }.joinToString("") { it.first.toString() })
            }
        }
    }
}
