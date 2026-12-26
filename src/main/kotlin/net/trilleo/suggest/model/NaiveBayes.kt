package net.trilleo.suggest.model

import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.model.NaiveBayes.EVIDENCE
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * How much more often a command is run *here* than it would be if here made no difference.
 *
 * Counting is the right tool for this, for a reason specific to the problem: the model has to be useful after twenty
 * commands, not after twenty thousand. Anything with parameters to fit spends its first several hundred observations
 * being worse than counting, and several hundred commands is most of a week's play.
 *
 * **Each feature compares what happened with what chance would have done.** If a tenth of everything the player runs
 * happens in the Dwarven Mines, a command run twenty times should have been run there twice. Eighteen times instead is
 * the signal. Both sides get [EVIDENCE] added before they are divided:
 *
 *  - a command seen once has an expected count near zero, so one coincidence moves the ratio very little;
 *  - an area nobody has been to before expects nothing and finds nothing, so it says nothing, rather than counting
 *    against every habit the player has;
 *  - a command used often and never once in a place the player goes all the time really is unlikely there, and only
 *    then is that said.
 *
 * **The features are summed in groups, and each sum is divided by the root of how many spoke.** Island and area are
 * nearly one fact stated twice, and so are hotbar and armour. Adding them up as though they were independent makes the
 * answer too confident exactly where the evidence is most repetitive.
 */
object NaiveBayes {

    /** The log-odds [group] contributes to [key]. Zero means it has nothing to say either way. */
    fun logOdds(key: String, group: List<String>, ctx: ContextSnapshot, now: Long): Double {
        var sum = 0.0
        var spoke = 0
        for (feature in group) {
            val term = term(key, feature, ctx[feature], now)
            if (abs(term) <= NEGLIGIBLE) continue
            sum += term
            spoke++
        }
        if (spoke == 0) return 0.0
        return (sum / sqrt(spoke.toDouble())).coerceIn(-MAX_TERM, MAX_TERM)
    }

    /** Every feature's own log-odds, largest first, for the "why was this suggested" view. */
    fun contributions(key: String, ctx: ContextSnapshot, now: Long): List<Pair<String, Double>> =
        SCORED
            .map { feature -> feature to term(key, feature, ctx[feature], now) }
            .filter { abs(it.second) > NEGLIGIBLE }
            .sortedByDescending { abs(it.second) }

    private fun term(key: String, feature: String, value: String, now: Long): Double {
        // Not being able to tell is not a place. It used to be counted as one, which taught the model that commands
        // run in the seconds before the scoreboard loads belong together.
        if (value == ContextSnapshot.UNKNOWN) return 0.0
        val count = SuggestModel.keyCount(key, now)
        val total = SuggestModel.total(now)
        if (count <= 0.0 || total <= 0.0) return 0.0
        val share = (SuggestModel.marginalCount(feature, value, now) / total).coerceAtMost(1.0)
        return logRatio(SuggestModel.jointCount(key, feature, value, now), count * share)
    }

    /** `ln(observed / expected)`, with [EVIDENCE] on both sides and a ceiling on what any one signal may claim. */
    fun logRatio(observed: Double, expected: Double): Double {
        val ratio = ln((observed + EVIDENCE) / (expected + EVIDENCE))
        return if (ratio.isFinite()) ratio.coerceIn(-MAX_TERM, MAX_TERM) else 0.0
    }

    private val SCORED: List<String> = ContextSnapshot.PLACE + ContextSnapshot.GEAR + ContextSnapshot.MOMENT +
            ContextSnapshot.ROUTINE + ContextSnapshot.CHAT

    /** How much evidence it takes to be believed, in observations. */
    private const val EVIDENCE = 1.0

    /** About a 20:1 odds ratio — generous for real evidence, a hard ceiling on a coincidence. */
    private const val MAX_TERM = 3.0

    private const val NEGLIGIBLE = 0.01
}
