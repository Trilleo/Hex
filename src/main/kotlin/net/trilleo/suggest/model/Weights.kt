package net.trilleo.suggest.model

import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.model.Weights.LAMBDA
import net.trilleo.suggest.model.Weights.LEARNABLE
import net.trilleo.suggest.model.Weights.w
import kotlin.math.exp

/**
 * How much each signal is worth, learned from what the player actually picks.
 *
 * This is the discriminative half of the feature, and the reason it is not just a pile of counters. The
 * counting models ([NaiveBayes], [MarkovChain], the raw frequencies) each answer a different question about a
 * candidate, and how much any of them deserves to be trusted is a property of the *player*, not of the
 * algorithm. Someone who plays one island for months wants habit to dominate; someone hopping between
 * activities wants the recent routine to. Hard-coding that trade-off means being wrong for most people; this
 * learns it, per install, from the ordinary act of choosing a suggestion.
 *
 * **Softmax cross-entropy over the shown list.** Every time a list is shown and something is taken from it,
 * that is one labelled example: these were the options, that was the answer. One gradient step on
 * `p = softmax(w·x)` moves the weights so the accepted candidate would have scored higher relative to the
 * ones that were shown next to it and passed over. Crucially the loss is over the *shown set* rather than the
 * whole model — the player only rejected what they could see, and treating the other two thousand keys as
 * negatives would be inventing evidence.
 *
 * **A weight for each signal, and that is the design.** A model this small converges on tens of examples rather than
 * thousands, cannot meaningfully overfit, costs a handful of multiplies per candidate, and — the part that matters
 * most for a feature the player is supposed to trust — is completely legible: every number in it has a name,
 * and the dashboard can print the arithmetic that produced any suggestion.
 *
 * Two things keep it from running away on a strange week. [LAMBDA] pulls every weight back towards
 * [DEFAULTS], so the shipped behaviour is an attractor rather than merely a starting point, and the range
 * clamp bounds the damage from any single pathological session.
 */
object Weights {

    /** Decayed frequency of this exact line — plain habit. */
    const val HABIT: Int = 0

    /** [NaiveBayes] over [ContextSnapshot.PLACE]: the island and the patch of ground. */
    const val PLACE: Int = 1

    /** The same over [ContextSnapshot.GEAR]: held item, loadout, how full the inventory is. */
    const val GEAR: Int = 2

    /** The same over [ContextSnapshot.MOMENT]: both clocks, the season, the running event. */
    const val MOMENT: Int = 3

    /** The same over [ContextSnapshot.ROUTINE]: the commands just before this one. */
    const val ROUTINE: Int = 4

    /** The same over [ContextSnapshot.CHAT]: what chat has just said. */
    const val CHAT: Int = 5

    /** [MarkovChain]: what usually follows the last two commands *as a pair*. */
    const val MARKOV: Int = 6

    /** [Fuzzy]: how well it matches what has been typed so far. */
    const val MATCH: Int = 7

    /** Decayed frequency of the command *name*, across every argument and every alias. */
    const val FAMILY: Int = 8

    /** The bundled catalogue's weak prior — the only thing keeping day one from being blank. */
    const val CATALOGUE: Int = 9

    /** How recently this exact line was last used, which is a different claim from how often. */
    const val RECENCY: Int = 10

    /** How much it has been used in the last hour: the current grind. */
    const val BURST: Int = 11

    /** [Cadence]: whether it is about time for this one again. */
    const val DUE: Int = 12

    /** Chat has just offered this very command, as a clickable message or as something it answers. */
    const val OFFER: Int = 13

    /** It leads to the island the player is already on. */
    const val ARRIVED: Int = 14

    /** [People]: how much the player named in it matters to this player. */
    const val PERSON: Int = 15

    /** Pinned from the dashboard. Not learned — see [LEARNABLE]. */
    const val PINNED: Int = 16

    const val COUNT: Int = 17

    /**
     * What each weight is called in the model file and in the language files.
     *
     * Saved by name rather than by position, so a signal can be added, dropped or moved without the rest of a
     * player's training being read back into the wrong slots or thrown away.
     */
    val IDS: List<String> = listOf(
        "habit", "place", "gear", "moment", "routine", "chat", "sequence", "match", "family",
        "catalogue", "recency", "burst", "due", "offer", "arrived", "person", "pinned",
    )

    fun labelKey(index: Int): String = "hex.suggest.signal.${IDS[index]}"

    /**
     * The shipped starting point, and the anchor [LAMBDA] pulls back towards.
     *
     * [MATCH] dominates on purpose. Everything else describes what the player usually does; that one
     * describes what they are doing right now, and a suggester that lets a strong habit outrank the letters
     * on screen is not a suggester, it is an argument. [PINNED] is larger still because a pin is an
     * instruction rather than a signal.
     */
    val DEFAULTS: DoubleArray = doubleArrayOf(
        1.0,  // HABIT
        0.6,  // PLACE
        0.3,  // GEAR
        0.4,  // MOMENT
        0.5,  // ROUTINE
        0.8,  // CHAT
        0.6,  // MARKOV
        5.0,  // MATCH
        0.35, // FAMILY
        1.2,  // CATALOGUE
        0.5,  // RECENCY
        0.4,  // BURST
        0.6,  // DUE
        7.0,  // OFFER
        -1.0, // ARRIVED
        0.5,  // PERSON
        8.0,  // PINNED
    )

    /**
     * [PINNED] is excluded from learning, and it is the only one.
     *
     * A pin is a promise the player made to themselves through the dashboard, and a weight the ranker is free
     * to move is a promise it can quietly withdraw — which it would, since a pinned entry appearing at the top
     * and then *not* being chosen is exactly the pattern that trains a weight downwards. Everything that is a
     * genuine signal is learnable; the one control that is an instruction is not.
     */
    private val LEARNABLE: BooleanArray = BooleanArray(COUNT) { it != PINNED }

    /** The live weights. Kept as an array because it is read once per candidate per keystroke. */
    private var w: DoubleArray = DEFAULTS.copyOf()

    /**
     * The [ModelData] instance [w] was last read out of.
     *
     * Identity, not equality: [SuggestModel] replaces the whole object on load and on wipe, so comparing
     * references is a complete and self-healing test for "these weights belong to a model that no longer
     * exists" — no coordination, no invalidation call anybody can forget to make.
     */
    private var boundTo: ModelData? = null

    /** A copy of the live weights, for display. */
    fun current(): DoubleArray {
        sync()
        return w.copyOf()
    }

    /** `w · x` — the candidate's score, and the only thing the ordering depends on. */
    fun score(features: DoubleArray): Double {
        sync()
        var sum = 0.0
        for (i in 0 until COUNT) sum += w[i] * features[i]
        return sum
    }

    /** Each feature's signed contribution to a candidate's score, for the "why" view. */
    fun contributions(features: DoubleArray): DoubleArray {
        sync()
        return DoubleArray(COUNT) { w[it] * features[it] }
    }

    /**
     * One learning step: [accepted] was chosen out of [shown].
     *
     * Does nothing when there was no real choice to observe. A list of one teaches nothing — the gradient of
     * a softmax over a single option is exactly zero — and spending a step on it would only decay the weights
     * towards their defaults for no reason.
     */
    fun train(shown: List<Candidate>, accepted: Candidate) {
        if (shown.size < 2) return
        val index = shown.indexOfFirst { it.key == accepted.key }
        if (index < 0) return

        sync()
        val probabilities = softmax(DoubleArray(shown.size) { shown[it].score })

        for (k in 0 until COUNT) {
            if (!LEARNABLE[k]) continue
            var expected = 0.0
            for (j in shown.indices) expected += probabilities[j] * shown[j].features[k]

            val gradient = shown[index].features[k] - expected
            var next = w[k] + ETA * gradient
            next -= LAMBDA * (next - DEFAULTS[k])
            w[k] = next.coerceIn(MIN_WEIGHT, MAX_WEIGHT)
        }

        SuggestModel.withLock { it.trainingSteps++ }
        persist()
    }

    /** Restores the shipped weights, leaving the counts alone. */
    fun reset() {
        sync()
        w = DEFAULTS.copyOf()
        SuggestModel.withLock { it.trainingSteps = 0 }
        persist()
    }

    /** Numerically stable softmax — the shift by the maximum is what keeps `exp` off infinity. */
    fun softmax(scores: DoubleArray): DoubleArray {
        if (scores.isEmpty()) return scores
        val peak = scores.max()
        val out = DoubleArray(scores.size) { exp(scores[it] - peak) }
        val sum = out.sum()
        if (sum <= 0.0 || !sum.isFinite()) return DoubleArray(scores.size) { 1.0 / scores.size }
        for (i in out.indices) out[i] /= sum
        return out
    }

    /** Re-reads the weights whenever the model object underneath them has been replaced. */
    private fun sync() {
        val data = SuggestModel.data
        if (boundTo === data) return
        boundTo = data
        w = DoubleArray(COUNT) { i ->
            val stored = data.blend[IDS[i]]
            if (stored != null && stored.isFinite()) stored.coerceIn(MIN_WEIGHT, MAX_WEIGHT) else DEFAULTS[i]
        }
        persist()
    }

    /**
     * Writes the live weights back into the model, so the next save carries them.
     *
     * Under the model lock, because the background writer walks this map while serialising it.
     */
    private fun persist() {
        SuggestModel.withLock { model -> IDS.forEachIndexed { i, id -> model.blend[id] = w[i] } }
    }

    /**
     * The step size.
     *
     * Small because the features are unnormalised log-odds that reach single digits, so a step of one is a
     * violent move; at this rate a consistently-chosen signal takes a few dozen picks to gain a point of
     * weight, which is about how long it takes a player to establish that they meant it.
     */
    private const val ETA = 0.02

    /**
     * The pull back towards [DEFAULTS], per step. Its reciprocal is the memory: roughly five hundred picks,
     * so a fortnight of unusual play bends the weights and a single odd evening does not.
     */
    private const val LAMBDA = 0.002

    private const val MIN_WEIGHT = -6.0
    private const val MAX_WEIGHT = 12.0
}
