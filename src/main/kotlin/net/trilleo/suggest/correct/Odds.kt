package net.trilleo.suggest.correct

import kotlin.math.exp
import kotlin.math.ln

/**
 * Decides whether a word is a mistake, and for what.
 *
 * This is the noisy-channel model spelling correctors are built on: a candidate is as good as it is common, times how
 * likely it is to have been mistyped in just this way. What makes it usable unasked is the rival that is always in the
 * race, **that nothing is wrong and the word is simply one Hex does not know**. A correction is offered only when it
 * beats that and every other candidate together by a wide margin, so three doubtful candidates are no candidate at all.
 *
 * Everything is a cost in nats, a negative logarithm of a probability, so that costs add up and smaller is likelier.
 */
internal object Odds {

    /** One thing that may have been meant. Several with the same [target] count together. A null one means hands off. */
    class Rival(val target: String?, val cost: Double)

    /** @property sure the probability that [target] is what was meant. */
    class Verdict(val target: String, val sure: Double)

    /**
     * The cost of a word nobody has heard of being right as it stands.
     *
     * Each further letter makes it less likely that a stranger happens to look like a word everyone knows, which is
     * why `dugneon` is certainly a slip and `dn` could be anything.
     */
    fun stranger(length: Int, commonness: Double): Double = -ln(commonness) + PER_LETTER * length

    /** The likeliest thing meant, or null when that is [asTyped] or something to be left alone. */
    fun decide(rivals: List<Rival>, asTyped: Double): Verdict? {
        if (rivals.isEmpty()) return null
        val base = minOf(asTyped, rivals.minOf { it.cost })
        var total = exp(base - asTyped)
        val shares = LinkedHashMap<String?, Double>()
        rivals.forEach {
            val share = exp(base - it.cost)
            total += share
            shares.merge(it.target, share, Double::plus)
        }
        val (target, share) = shares.entries.maxBy { it.value }
        return target?.let { Verdict(it, share / total) }
    }

    /** What each letter of an arbitrary word is worth, for words that can be pronounced. */
    private const val PER_LETTER = 2.1
}
