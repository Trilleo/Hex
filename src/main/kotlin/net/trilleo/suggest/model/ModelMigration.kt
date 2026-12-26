package net.trilleo.suggest.model

import net.trilleo.suggest.SuggestConfig
import net.trilleo.suggest.context.ContextSnapshot
import net.trilleo.suggest.context.Servers
import net.trilleo.suggest.outcome.RefusalKind
import java.util.*

/**
 * Brings a model written by an older Hex up to [SuggestModel.VERSION].
 *
 * Everything a player taught the old version comes along: every line with its counts, pins, blocks, associations and
 * routines, and what the ranker learned from their choices. [ModelStore] also keeps the old file, untouched, next to
 * the new one.
 *
 * Version 1 → 2:
 *
 *  1. **Lines are lower-cased and merged.** `/msg Foo` and `/msg foo` were two habits. The spelling is kept.
 *  2. **Hypixel's addresses become one server.** `mc.hypixel.net` and `hypixel.net` had separate histories.
 *  3. **`/locraw` goes.** Hex sends it by itself on every island, and version 1 took that for the player typing it, so
 *     it became the last command before nearly everything.
 *  4. **The weights are renamed and rescaled.** One weight for all of context becomes five, each starting from where
 *     the player had moved the one.
 *  5. **Likely typos are set aside.** Version 1 learned whatever was typed, right or wrong, and kept no record of
 *     which it was. See [Typos] for how they are told apart and why none are deleted.
 */
object ModelMigration {

    /** What a migration did, for the log. */
    class Report(val merged: Int, val dropped: Int, val suspects: List<Pair<String, String>>)

    /** Migrates [model] in place. Does nothing to one that is already current. */
    fun migrate(model: ModelData, lexicon: Lexicon, automatic: Set<String>, now: Long): Report {
        if (model.version >= SuggestModel.VERSION) return Report(0, 0, emptyList())

        val dropped = dropAutomatic(model, automatic, now)
        val merged = foldKeys(model, now)
        foldServers(model, now)
        carryWeights(model)
        val suspects = setAsideTypos(model, lexicon, now)

        model.version = SuggestModel.VERSION
        return Report(merged, dropped, suspects)
    }

    /** Removes lines nobody typed, and the routines and "last command" associations that were built on them. */
    private fun dropAutomatic(model: ModelData, automatic: Set<String>, now: Long): Int {
        val halfLife = SuggestConfig.halfLifeMs
        fun isAutomatic(line: String) = line.substringBefore(' ') in automatic

        val doomed = model.keys.keys.filter(::isAutomatic)
        doomed.forEach { key ->
            val stat = model.keys.remove(key) ?: return@forEach
            model.names.remove(key.substringBefore(' '))
            model.total.lower(now, halfLife, stat.count.value(now, halfLife))
            stat.ctx.forEach { (feature, values) ->
                values.forEach { (value, counter) ->
                    model.marginals[feature]?.get(value)?.lower(now, halfLife, counter.value(now, halfLife))
                }
            }
        }
        PREVIOUS.forEach { feature ->
            model.marginals[feature]?.keys?.removeAll(::isAutomatic)
            model.keys.values.forEach { it.ctx[feature]?.keys?.removeAll(::isAutomatic) }
        }
        model.joint.keys.removeAll { pair -> pair.split(SuggestModel.JOINT).any(::isAutomatic) }
        model.joint.values.forEach { it.keys.removeAll(::isAutomatic) }
        model.joint.values.removeAll { it.isEmpty() }
        return doomed.size
    }

    /** Lower-cases every place a line is written down, adding together what turns out to be the same line. */
    private fun foldKeys(model: ModelData, now: Long): Int {
        val halfLife = SuggestConfig.halfLifeMs
        val before = model.keys.size
        val folded = HashMap<String, KeyStat>()
        // Most used last, so the spelling that survives a merge is the one the player uses.
        model.keys.entries.sortedBy { it.value.uses }.forEach { (line, stat) ->
            val key = line.lowercase(Locale.ROOT)
            if (key != line) stat.text = line
            val into = folded[key]
            if (into == null) folded[key] = stat else merge(into, stat, now)
        }
        model.keys = folded

        PREVIOUS.forEach { feature ->
            model.marginals[feature]?.let { model.marginals[feature] = fold(it, now, halfLife) }
            model.keys.values.forEach { stat ->
                stat.ctx[feature]?.let { stat.ctx[feature] = fold(it, now, halfLife) }
            }
        }
        val joint = HashMap<String, MutableMap<String, Counter>>()
        model.joint.forEach { (pair, nexts) ->
            val into = joint.getOrPut(pair.lowercase(Locale.ROOT)) { HashMap() }
            fold(nexts, now, halfLife).forEach { (next, counter) ->
                into.getOrPut(next) { Counter() }.absorb(counter, now, halfLife)
            }
        }
        model.joint = joint
        return before - folded.size
    }

    private fun merge(into: KeyStat, from: KeyStat, now: Long) {
        val halfLife = SuggestConfig.halfLifeMs
        into.uses += from.uses
        into.last = maxOf(into.last, from.last)
        into.count.absorb(from.count, now, halfLife)
        into.pinned = into.pinned || from.pinned
        into.blocked = into.blocked || from.blocked
        into.text = from.text ?: into.text
        from.ctx.forEach { (feature, values) ->
            val target = into.ctx.getOrPut(feature) { HashMap() }
            values.forEach { (value, counter) ->
                target.getOrPut(value) { Counter() }.absorb(counter, now, halfLife)
            }
        }
    }

    private fun fold(
        values: Map<String, Counter>,
        now: Long,
        halfLife: Long,
        rename: (String) -> String = { it.lowercase(Locale.ROOT) },
    ): MutableMap<String, Counter> {
        val out = HashMap<String, Counter>()
        values.forEach { (value, counter) ->
            val name = rename(value)
            val into = out[name]
            if (into == null) out[name] = counter else into.absorb(counter, now, halfLife)
        }
        return out
    }

    private fun foldServers(model: ModelData, now: Long) {
        val halfLife = SuggestConfig.halfLifeMs
        val feature = ContextSnapshot.SERVER
        model.marginals[feature]?.let { model.marginals[feature] = fold(it, now, halfLife, Servers::canonical) }
        model.keys.values.forEach { stat ->
            stat.ctx[feature]?.let { stat.ctx[feature] = fold(it, now, halfLife, Servers::canonical) }
        }
    }

    /**
     * Carries training over as *how far the player moved each weight*, not as the number itself.
     *
     * The signals are scaled differently now, so the old numbers would mean something else. Twice as much trust in
     * habit is still twice as much.
     */
    private fun carryWeights(model: ModelData) {
        val old = model.weights.toList()
        model.weights = mutableListOf()
        if (old.size != V1_DEFAULTS.size || old.any { !it.isFinite() }) return
        V1_SIGNALS.forEachIndexed { i, targets ->
            val moved = (old[i] / V1_DEFAULTS[i]).coerceIn(1.0 / MOST_MOVED, MOST_MOVED)
            targets.forEach { model.blend[Weights.IDS[it]] = Weights.DEFAULTS[it] * moved }
        }
    }

    private fun setAsideTypos(model: ModelData, lexicon: Lexicon, now: Long): List<Pair<String, String>> {
        val suspects = ArrayList<Pair<String, String>>()
        model.keys.forEach { (key, stat) ->
            if (stat.pinned || stat.blocked) return@forEach
            val servers = stat.ctx[ContextSnapshot.SERVER]?.keys?.filter { it != ContextSnapshot.UNKNOWN }.orEmpty()
            // The catalogue describes one server's commands, so it says nothing about a line used only elsewhere.
            val known = if (servers.isEmpty() || Servers.HYPIXEL in servers) lexicon else Lexicon.Empty
            val meant = Typos.slipOf(key, stat.uses, known, model, now) ?: return@forEach
            suspects += key to meant
            servers.ifEmpty { listOf(SuggestModel.EVERYWHERE) }.forEach { server ->
                model.refused.getOrPut(server) { HashMap() }[key] = Refused().also {
                    it.kind = RefusalKind.SUSPECT.name
                    it.at = now
                    it.times = 1
                    it.fix = meant
                }
            }
        }
        return suspects
    }

    private val PREVIOUS = listOf(ContextSnapshot.PREV1, ContextSnapshot.PREV2)

    /** Version 1's shipped weights, in the order it saved them. */
    private val V1_DEFAULTS = doubleArrayOf(1.0, 0.6, 0.5, 3.0, 0.35, 1.2, 0.8, 6.0, 0.15)

    /** What each of version 1's weights became. Its "already used this session" is the burst signal now. */
    private val V1_SIGNALS: List<List<Int>> = listOf(
        listOf(Weights.HABIT),
        listOf(Weights.PLACE, Weights.GEAR, Weights.MOMENT, Weights.ROUTINE, Weights.CHAT),
        listOf(Weights.MARKOV),
        listOf(Weights.MATCH),
        listOf(Weights.FAMILY),
        listOf(Weights.CATALOGUE),
        listOf(Weights.RECENCY),
        listOf(Weights.PINNED),
        emptyList(),
    )

    /** A weight trained past this was fitting something the old signals got wrong. */
    private const val MOST_MOVED = 2.0
}
