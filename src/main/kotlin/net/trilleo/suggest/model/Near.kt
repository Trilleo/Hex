package net.trilleo.suggest.model

/**
 * How far apart two command lines are, in slips of the finger.
 *
 * Two parts of the feature need the same answer: a refused `/warp dugneon_hub` should be answered with
 * `/warp dungeon_hub`, and a line that looks like a mistyped version of an established one should not be suggested
 * on the strength of having been typed once.
 *
 * **Compared word by word, never as one string.** `/warp end` and `/warp nest` are close as strings and have
 * nothing to do with each other. Each word gets a budget by its own length, and a word too short to carry a
 * recognisable slip gets none.
 *
 * The distance is optimal string alignment: insert, delete, replace, or swap two neighbours. The swap counts as one
 * because it is the commonest slip there is, and plain Levenshtein charges two for it.
 */
object Near {

    /**
     * The distance between [a] and [b], or null when it is more than [max].
     *
     * Case-insensitive. Gives up as soon as a whole row is past [max], which is what makes this affordable
     * against every known line on a keystroke.
     */
    fun distance(a: String, b: String, max: Int): Int? {
        if (kotlin.math.abs(a.length - b.length) > max) return null
        if (a.equals(b, ignoreCase = true)) return 0
        if (max <= 0) return null

        var beforeLast = IntArray(b.length + 1)
        var last = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val row = IntArray(b.length + 1)
            row[0] = i
            var best = i
            for (j in 1..b.length) {
                val same = a[i - 1].equals(b[j - 1], ignoreCase = true)
                var cost = minOf(last[j] + 1, row[j - 1] + 1, last[j - 1] + if (same) 0 else 1)
                if (i > 1 && j > 1 &&
                    a[i - 1].equals(b[j - 2], ignoreCase = true) && a[i - 2].equals(b[j - 1], ignoreCase = true)
                ) {
                    cost = minOf(cost, beforeLast[j - 2] + 1)
                }
                row[j] = cost
                if (cost < best) best = cost
            }
            if (best > max) return null
            beforeLast = last
            last = row
        }
        return last[b.length].takeIf { it <= max }
    }

    /** How many slips a word of this length may hold and still be recognisably the same word. */
    fun budget(length: Int): Int = when {
        length < 3 -> 0
        length < 8 -> 1
        else -> 2
    }

    /**
     * The total distance between two lines with the same number of words, or null when any word differs by more
     * than its budget.
     *
     * [shortest] is the shortest word allowed to differ. Answering a refusal can afford to guess about a
     * three-letter word, because the line is known to be wrong. Calling something a typo unprompted cannot.
     */
    fun lines(a: String, b: String, shortest: Int = 3): Int? {
        val left = a.split(' ')
        val right = b.split(' ')
        if (left.size != right.size) return null
        var total = 0
        for (i in left.indices) {
            if (left[i].equals(right[i], ignoreCase = true)) continue
            val length = minOf(left[i].length, right[i].length)
            if (length < shortest) return null
            total += distance(left[i], right[i], budget(length)) ?: return null
        }
        return total
    }

    /**
     * The line in [pool] that [line] was most likely meant to be, or null when nothing is close.
     *
     * Closest first, then whichever [weight] says matters more, so of two equally near answers the one the player
     * actually uses wins.
     */
    fun best(line: String, pool: Iterable<String>, shortest: Int = 3, weight: (String) -> Double): String? {
        var best: String? = null
        var bestDistance = Int.MAX_VALUE
        var bestWeight = 0.0
        for (candidate in pool) {
            if (candidate.equals(line, ignoreCase = true)) continue
            val distance = lines(line, candidate, shortest) ?: continue
            if (distance == 0 || distance > bestDistance) continue
            val value = weight(candidate)
            if (distance < bestDistance || value > bestWeight) {
                best = candidate
                bestDistance = distance
                bestWeight = value
            }
        }
        return best
    }
}
