package net.trilleo.suggest.model

import net.trilleo.suggest.SuggestConfig
import net.trilleo.suggest.context.ChatOffers
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.model.Ranker.SHORTLIST
import net.trilleo.suggest.outcome.RefusalKind
import java.util.*
import kotlin.math.ln

/**
 * One scored suggestion.
 *
 * [features] is kept rather than discarded after scoring because it is needed twice more: once by
 * [Weights.train] if this candidate is the one taken, and once by the "why" view if the player asks.
 *
 * @property key the line as the model knows it, lower-cased and without its slash.
 * @property text the line as it should be typed. This is what goes in the box.
 * @property correction whether it is here because what was typed is known to be wrong and this is what was meant.
 */
class Candidate(
    val key: String,
    val text: String,
    val features: DoubleArray,
    val score: Double,
    val correction: Boolean = false,
) {
    val pinned: Boolean get() = features[Weights.PINNED] > 0.0
}

/** One signal's part in a score. [signal] indexes [Weights.IDS]. */
class Term(val signal: Int, val value: Double, val weight: Double, val contribution: Double)

/** The full arithmetic behind one suggestion. */
class Explanation(
    val key: String,
    val score: Double,
    val probability: Double,
    val terms: List<Term>,
    /** Which context features pulled which way, from [NaiveBayes.contributions]. */
    val context: List<Pair<String, Double>>,
    /** The two commands this one tends to follow, or null when that had nothing to say. */
    val routine: Pair<String, String>?,
    /** Why it is being kept out of the list, or null when it is not. */
    val refusal: Refused?,
)

/**
 * Turns what has been typed plus where the player is into a ranked list.
 *
 * **Retrieve, then rank.** Scoring a candidate fully means a pass over sixteen context features, several map lookups
 * each — perfectly cheap for one candidate and about a millisecond for two thousand
 * of them, on a path that runs on every keystroke. So this does what every search system does: a cheap pass
 * over everything to find the plausible few dozen, then the expensive pass over only those.
 *
 * The candidate pool is the union of sources with quite different characters: what the player has actually typed
 * before, what the bundled catalogue knows Skyblock offers, what chat has just offered, the players they deal with, and
 * whatever the *server* has suggested through vanilla's own completion. That last one is why this re-ranks rather than
 * replaces — Hypixel's command tree is the only source that knows about a command added last Tuesday.
 *
 * **What is known to be wrong never gets in,** whichever source it came from. A line the server refused is dropped
 * here rather than scored down, because no amount of habit makes a typo worth suggesting.
 */
object Ranker {

    /** What is known about the server's commands. Installed by [CommandCatalog] once it has loaded. */
    @Volatile
    var lexicon: Lexicon = Lexicon.Empty

    /**
     * Whether the server the player is on, or another mod, says it has a command by this name.
     *
     * Asked only about lines learned somewhere else, to tell a command that works everywhere from one that belongs to
     * another server.
     */
    @Volatile
    var available: (name: String) -> Boolean = { false }

    /** Everything about one ranking that does not change from candidate to candidate. */
    private class Query(val typed: String, val context: ContextSnapshot, val now: Long, val asking: Boolean = false) {
        val server: String = context[ContextSnapshot.SERVER]
        val catalogued: Boolean = SuggestConfig.cataloguePriors && lexicon.appliesTo(context)
        val offers: Map<String, Pair<String, Double>> = ChatOffers.current(now)
        val answers: Set<String> =
            if (lexicon.appliesTo(context)) lexicon.answers(context[ContextSnapshot.CUE]).toHashSet() else emptySet()
        val people: Map<String, People.Person> = People.all(now)

        /** Who is here, lower-cased. Only asked about a name that once belonged to nobody, so rarely at all. */
        val here: Set<String> by lazy {
            runCatching(People.online).getOrDefault(emptyList()).mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
        }

        /** What the player meant, when what they typed is known to be wrong. */
        val meant: String? = typed.trim().lowercase(Locale.ROOT).takeIf { it.isNotEmpty() }
            ?.let { SuggestModel.meant(it, server, now) }
    }

    /**
     * The best [limit] candidates for [typed], best first.
     *
     * @param typed the command line so far, without its leading slash. Blank means an empty chat box, which
     *   is the "what would I want next" surface rather than a completion.
     * @param extra candidate lines from outside the model — vanilla's own suggestions, folded in so the
     *   server's command tree is re-ranked rather than replaced.
     * @param window how many of them are on screen at once, for keeping one kind from filling the first screen.
     * @param asking whether the player has asked for names where none would be offered unasked.
     */
    fun rank(
        typed: String,
        context: ContextSnapshot,
        extra: Collection<String> = emptyList(),
        limit: Int,
        now: Long = System.currentTimeMillis(),
        window: Int = limit,
        asking: Boolean = false,
    ): List<Candidate> {
        if (limit <= 0) return emptyList()
        val query = Query(typed, context, now, asking)

        // Two names for one command are one suggestion. The better-ranked name is the one the player uses.
        val seen = HashSet<String>()
        val ranked = retrieve(query, extra)
            .map { (key, text) -> score(key, text, query) }
            // By name between equals, so a server's whole command list comes out in an order that can be read.
            .sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.key })
            .filter { seen.add(lexicon.canonical(it.key)) }
        return shareWindow(ranked, typed, window).take(limit)
    }

    /**
     * Keeps names in sight where a word could be a subcommand or a player.
     *
     * `/party ` can go either way, and its subcommands always win: they are known, and the players around are strangers.
     * They would fill the first screen by themselves, and a player looking for a name would conclude there are none. So
     * the last places of it are kept for the best names. Everything stays in its order otherwise.
     */
    private fun shareWindow(ranked: List<Candidate>, typed: String, window: Int): List<Candidate> {
        if (window < SHARED_FROM || ranked.size <= window || ' ' !in typed) return ranked
        val names = ranked.filter { People.answers(typed, it.key) }
        val wanted = minOf(names.size, window / 2)
        if (wanted == ranked.size || ranked.take(window).count { it in names } >= wanted) return ranked

        val kept = names.take(wanted).toHashSet()
        val lead = ranked.filter { it !in names }.take(window - wanted).toHashSet() + kept
        return ranked.filter { it in lead } + ranked.filter { it !in lead }
    }

    /**
     * The cheap first pass: everything that matches at all, cut to [SHORTLIST] by match quality, habit and the few
     * context signals strong enough to settle it on their own.
     *
     * The blend is deliberately crude — this decides only what gets *considered*. Weighting the match heavily here
     * matters more than it looks: it is what stops a player's twenty favourite commands from crowding out the one
     * command they are actually spelling out. The context signals are here for the opposite case, a bare slash, where
     * everything matches and habit alone would drop the one line the moment calls for.
     */
    private fun retrieve(query: Query, extra: Collection<String>): Map<String, String> {
        val scored = HashMap<String, Pair<String, Double>>(SHORTLIST * 4)

        fun consider(line: String, seed: Double) {
            val key = line.lowercase(Locale.ROOT)
            if (key.isEmpty() || key in scored) return
            val stat = SuggestModel.stat(key)
            if (stat?.blocked == true) return
            val match = match(key, query)
            if (match <= 0.0) return
            if (refused(key, query)) return
            if (stat != null && foreign(key, stat, query.server)) return

            var worth = match * MATCH_SHORTLIST_WEIGHT + seed
            if (stat != null) {
                worth += ln(1.0 + stat.count.value(query.now, SuggestConfig.halfLifeMs))
                worth += ln(1.0 + stat.hot.value(query.now, SuggestModel.HOT_HALF_LIFE_MS))
                TELLING.forEach { feature ->
                    if (!query.context.known(feature)) return@forEach
                    worth += ln(1.0 + SuggestModel.jointCount(key, feature, query.context[feature], query.now))
                }
                if (stat.pinned) worth += CERTAIN
            }
            if (key in query.offers || key in query.answers || key == query.meant) worth += CERTAIN
            scored[key] = (stat?.text ?: line) to worth
        }

        SuggestModel.data.keys.keys.forEach { consider(it, 0.0) }
        query.offers.values.forEach { consider(it.first, 0.0) }
        query.answers.forEach { consider(it, 0.0) }
        // Only a line known from somewhere else. A corrected command name with the rest of the line as typed is a way of
        // searching, not something to suggest.
        query.meant?.takeIf { it in lexicon.lines }?.let { consider(it, 0.0) }
        People.completions(query.typed, query.now, query.asking).forEach { consider(it, 0.0) }
        if (query.catalogued) {
            lexicon.lines.values.forEach { consider(it, CATALOGUE_SHORTLIST_SEED) }
            lexicon.completions(query.typed).forEach { consider(it, CATALOGUE_SHORTLIST_SEED) }
        }
        extra.forEach { consider(it, 0.0) }

        if (scored.size <= SHORTLIST) return scored.mapValues { it.value.first }
        return scored.entries.asSequence()
            .sortedWith(compareByDescending<Map.Entry<String, Pair<String, Double>>> { it.value.second }.thenBy { it.key })
            .take(SHORTLIST)
            .associate { it.key to it.value.first }
    }

    /**
     * Whether [key] is known to be wrong here.
     *
     * The server saying there is no such player is a statement about that moment, and seeing them disproves it.
     */
    private fun refused(key: String, query: Query): Boolean {
        val refusal = SuggestModel.refusal(key, query.server, query.now) ?: return false
        return refusal.kind != RefusalKind.NO_PLAYER.name || People.nameIn(key)?.lowercase(Locale.ROOT) !in query.here
    }

    /** How well [key] matches, counting what the player is known to have meant as nearly as good as what they typed. */
    private fun match(key: String, query: Query): Double {
        val typed = Fuzzy.score(query.typed, key)
        val meant = query.meant ?: return typed
        return maxOf(typed, MEANT * Fuzzy.score(meant, key))
    }

    /**
     * Whether a line was only ever used on some other server.
     *
     * `/warp dungeon_hub` is no use in singleplayer. A line with no server on record, from a moment when Hex could not
     * tell, is given the benefit of the doubt.
     */
    internal fun foreign(key: String, stat: KeyStat, server: String): Boolean {
        if (server == ContextSnapshot.UNKNOWN || stat.pinned) return false
        val servers = stat.ctx[ContextSnapshot.SERVER] ?: return false
        if (servers.isEmpty() || server in servers || ContextSnapshot.UNKNOWN in servers) return false
        return !available(key.substringBefore(' '))
    }

    /** The full feature vector for one candidate, and its score. */
    private fun score(key: String, text: String, query: Query): Candidate {
        val features = features(key, query)
        val corrected = query.meant != null && features[Weights.MATCH] > Fuzzy.score(query.typed, key)
        return Candidate(key, text, features, Weights.score(features), corrected)
    }

    private fun features(key: String, query: Query): DoubleArray {
        val now = query.now
        val context = query.context
        val stat = SuggestModel.stat(key)
        val features = DoubleArray(Weights.COUNT)

        features[Weights.HABIT] = ln(1.0 + SuggestModel.keyCount(key, now))
        features[Weights.PLACE] = NaiveBayes.logOdds(key, ContextSnapshot.PLACE, context, now)
        features[Weights.GEAR] = NaiveBayes.logOdds(key, ContextSnapshot.GEAR, context, now)
        features[Weights.MOMENT] = NaiveBayes.logOdds(key, ContextSnapshot.MOMENT, context, now)
        features[Weights.ROUTINE] = NaiveBayes.logOdds(key, ContextSnapshot.ROUTINE, context, now)
        features[Weights.CHAT] = NaiveBayes.logOdds(key, ContextSnapshot.CHAT, context, now)
        features[Weights.MARKOV] = MarkovChain.logOdds(key, context, now)
        features[Weights.MATCH] = match(key, query)
        features[Weights.FAMILY] =
            ln(1.0 + lexicon.family(key.substringBefore(' ')).sumOf { SuggestModel.nameCount(it, now) })
        features[Weights.CATALOGUE] = if (query.catalogued) lexicon.prior(key).coerceIn(0.0, 1.0) else 0.0
        features[Weights.RECENCY] = recency(stat?.last ?: 0L, now)
        features[Weights.BURST] = ln(1.0 + SuggestModel.hotCount(key, now))
        features[Weights.DUE] = stat?.let { Cadence.due(it.gap, it.last, now) } ?: 0.0
        features[Weights.OFFER] = query.offers[key]?.second ?: if (key in query.answers) ANSWER else 0.0
        features[Weights.ARRIVED] = if (lexicon.leadsTo(key, context[ContextSnapshot.ISLAND])) 1.0 else 0.0
        features[Weights.PERSON] = person(key, query)
        features[Weights.PINNED] = if (stat?.pinned == true) 1.0 else 0.0

        return features
    }

    /** How much the player a line names matters, or 0 for a line that names nobody. */
    private fun person(key: String, query: Query): Double {
        if (query.people.isEmpty() || ' ' !in key) return 0.0
        return People.nameIn(key)?.let { query.people[it.lowercase(Locale.ROOT)]?.weight } ?: 0.0
    }

    /**
     * How recently this line was used, on a 0-to-1 scale.
     *
     * Hyperbolic rather than exponential, because the shape wanted here is "very sharp at first, then a long
     * tail": something used a minute ago is overwhelmingly likely to be wanted again, something used an hour
     * ago is mildly interesting, and beyond a day it stops mattering — at which point the decayed frequency
     * is the better description anyway. An exponential would fall off a cliff and take the middle ground with
     * it. Half at one hour, a twentieth at a day.
     */
    private fun recency(last: Long, now: Long): Double {
        if (last <= 0L || now < last) return 0.0
        val hours = (now - last).toDouble() / 3_600_000.0
        return 1.0 / (1.0 + hours)
    }

    /**
     * How confident the ranker is in its top pick, as a probability over the shown list.
     *
     * This is what the inline ghost text gates on. A softmax over scores is a calibrated-*enough* answer for
     * the question actually being asked — "is the leader clearly ahead of the field" — and it is the same
     * quantity [Weights.train] optimises, so the number the player sees is the number the model is learning
     * to be right about.
     */
    fun confidence(ranked: List<Candidate>): Double {
        if (ranked.isEmpty()) return 0.0
        if (ranked.size == 1) return 1.0
        return Weights.softmax(DoubleArray(ranked.size) { ranked[it].score }).max()
    }

    /**
     * Scores [key] whether or not it would make a list, for a "why" view opened on any line at all.
     *
     * "This would not be offered here" is exactly the case someone opens that view to understand.
     */
    fun evaluate(key: String, context: ContextSnapshot, now: Long): Candidate =
        score(key, SuggestModel.stat(key)?.text ?: key, Query(key, context, now))

    /** The full arithmetic behind one candidate, for `/hexa suggest why` and the dashboard. */
    fun explain(candidate: Candidate, ranked: List<Candidate>, context: ContextSnapshot, now: Long): Explanation {
        val contributions = Weights.contributions(candidate.features)
        val weights = Weights.current()
        val terms = (0 until Weights.COUNT).map { i ->
            Term(i, candidate.features[i], weights[i], contributions[i])
        }
        val probabilities = Weights.softmax(DoubleArray(ranked.size) { ranked[it].score })
        val index = ranked.indexOfFirst { it.key == candidate.key }

        return Explanation(
            key = candidate.key,
            score = candidate.score,
            probability = if (index >= 0) probabilities[index] else 0.0,
            terms = terms.sortedByDescending { kotlin.math.abs(it.contribution) },
            context = NaiveBayes.contributions(candidate.key, context, now),
            routine = MarkovChain.explain(candidate.key, context),
            refusal = SuggestModel.refusal(candidate.key, context[ContextSnapshot.SERVER], now),
        )
    }

    /** The features whose agreement is worth getting a line considered for. */
    private val TELLING = listOf(
        ContextSnapshot.CUE, ContextSnapshot.SB_EVENT, ContextSnapshot.PREV1, ContextSnapshot.CELL,
    )

    /**
     * How many candidates survive the cheap pass.
     *
     * Many more than get shown, because the expensive pass exists precisely to reorder — a candidate that the crude
     * blend ranks thirtieth and the full model ranks first is the case this whole design is for.
     */
    private const val SHORTLIST = 128

    /** Below this many rows there is no sharing them out. */
    private const val SHARED_FROM = 3

    /** Mirrors [Weights.DEFAULTS]'s emphasis on the match, for the same reason. */
    private const val MATCH_SHORTLIST_WEIGHT = 5.0

    /** Enough to get an unused catalogue entry looked at properly, not enough to beat a real habit. */
    private const val CATALOGUE_SHORTLIST_SEED = 0.5

    /** For a line that has to be looked at whatever else matches. */
    private const val CERTAIN = 20.0

    /** How much of a match counts when it is with what was meant rather than with what was typed. */
    private const val MEANT = 0.95

    /** A cue's usual answer is a guess at what a clickable message would have said outright. */
    private const val ANSWER = 0.4
}
