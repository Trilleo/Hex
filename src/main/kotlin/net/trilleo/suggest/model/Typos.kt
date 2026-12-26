package net.trilleo.suggest.model

import net.trilleo.suggest.SuggestConfig

/**
 * Tells a line nobody has refused, but that is probably wrong anyway, from one that is merely new.
 *
 * Refusals catch what a server says is wrong. This is for what it does not say: a server whose errors Hex cannot
 * read, and everything learned before Hex listened for refusals at all. The case is always the same. A line has been
 * used once or twice, and it is one slip away from a line that is known to be real.
 *
 * Being wrong about it has to be cheap, so nothing is deleted. The line is only held back, it is listed with the
 * refused ones, and using it again settles the matter.
 */
object Typos {

    /**
     * What [key] looks like a slip of, or null when it stands on its own.
     *
     * @param uses how often it has been used, all told.
     * @param lexicon the commands known to exist, or [Lexicon.Empty] for a server it does not describe.
     */
    fun slipOf(key: String, uses: Int, lexicon: Lexicon, model: ModelData, now: Long): String? {
        if (uses > FEW || lexicon.knows(key)) return null
        // One player's name is never a misspelling of another's.
        if (People.nameIn(key) != null) return null
        val halfLife = SuggestConfig.halfLifeMs

        val established = model.keys.entries.asSequence()
            .filter { (line, stat) -> line != key && !stat.blocked && (lexicon.knows(line) || stat.uses >= OFTEN) }
            .map { it.key }
        val pool = (established + lexicon.lines.keys.asSequence()).asIterable()
        return Near.best(key, pool, shortest = SHORTEST) { line ->
            (model.keys[line]?.count?.value(now, halfLife) ?: 0.0) + lexicon.prior(line)
        }?.takeIf { lexicon.canonical(it) != lexicon.canonical(key) }
    }

    /**
     * What a refused [line] was most likely meant to be, or null when nothing is close.
     *
     * Freer than [slipOf], since here it is already certain that the line is wrong. Lines that are themselves being
     * held back are never the answer.
     */
    fun correction(line: String, lexicon: Lexicon, server: String, now: Long): String? {
        val pool = SuggestModel.data.keys.keys + lexicon.lines.keys
        return Near.best(line, pool.filter { SuggestModel.refusal(it, server, now) == null }) { candidate ->
            SuggestModel.keyCount(candidate, now) + lexicon.prior(candidate)
        }
    }

    /**
     * Which command an unknown [name] was most likely meant to be, or null when nothing is close.
     *
     * @param others names known some other way, from the server's own command tree for one.
     */
    fun command(name: String, lexicon: Lexicon, others: Collection<String>, server: String, now: Long): String? {
        val pool = SuggestModel.data.names.keys + lexicon.commands + others
        return Near.best(name, pool.filter { SuggestModel.refusal(it, server, now) == null }) { candidate ->
            SuggestModel.nameCount(candidate, now) + lexicon.prior(candidate)
        }
    }

    /** Used more often than this, a line is what the player means by it. */
    private const val FEW = 2

    /** Used at least this often, a line is worth being a slip of. */
    private const val OFTEN = 5

    /** `end` and `and` are one letter apart and both perfectly good words. */
    private const val SHORTEST = 4
}
