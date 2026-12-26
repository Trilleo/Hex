package net.trilleo.suggest.model

import net.trilleo.suggest.SuggestConfig
import java.util.*
import kotlin.math.ln

/**
 * The players this player deals with, whatever command they dealt with them through.
 *
 * Learned lines keep a name tied to the command it was used in, so somebody invited to a party every evening is a
 * stranger to `/msg`. This reads the names back out of the learned lines and offers them wherever a name is wanted.
 *
 * Nothing here is stored. It is a view over what is already in the model, so forgetting the lines forgets the person,
 * and with **Learn player names** off there are no names to find.
 */
object People {

    /** Someone, as spelled, and how much they matter right now on a log scale. */
    class Person(val name: String, val weight: Double)

    /** The names of the other players here. Installed once there is a game to ask. */
    @Volatile
    var online: () -> Collection<String> = { emptyList() }

    private var builtFor: Int = -1
    private var known: Map<String, Person> = emptyMap()

    /** Everyone found in the learned lines, keyed by lower-cased name. */
    fun all(now: Long): Map<String, Person> {
        if (builtFor == SuggestModel.revision) return known
        val halfLife = SuggestConfig.halfLifeMs
        val weights = HashMap<String, Double>()
        val spelled = HashMap<String, String>()
        SuggestModel.data.keys.forEach { (key, stat) ->
            if (stat.blocked) return@forEach
            nameIn(stat.text ?: key)?.let { name ->
                val folded = name.lowercase(Locale.ROOT)
                weights.merge(folded, stat.count.value(now, halfLife), Double::plus)
                spelled[folded] = name
            }
        }
        known = weights.mapValues { (folded, weight) -> Person(spelled.getValue(folded), ln(1.0 + weight)) }
        builtFor = SuggestModel.revision
        return known
    }

    /** The player a line names, or null when it names none. */
    fun nameIn(line: String): String? {
        val tokens = line.split(' ')
        for (i in 1 until tokens.size) {
            if (CommandParser.slotAt(tokens[0], tokens[1], i - 1) == SlotKind.PLAYER) return tokens[i]
        }
        return null
    }

    /**
     * What [typed] could become with a name in it: `msg Fo` with everyone whose name starts with *Fo*, both the players
     * known from other commands and the ones who are here.
     *
     * Empty unless the word being typed is one the command wants a player in. A message mentions players too, but not
     * in every word, so there it takes the player [asking] for it.
     */
    fun completions(typed: String, now: Long, asking: Boolean = false): List<String> {
        when (slotBeingTyped(typed)) {
            SlotKind.PLAYER -> Unit
            SlotKind.TEXT -> if (!asking) return emptyList()
            else -> return emptyList()
        }
        val before = typed.substringBeforeLast(' ')
        val start = typed.substringAfterLast(' ')
        val names = TreeSet(String.CASE_INSENSITIVE_ORDER)
        all(now).values.mapTo(names) { it.name }
        names += runCatching(online).getOrDefault(emptyList())
        return names.filter { it.startsWith(start, ignoreCase = true) }.map { "$before $it" }
    }

    /** What the last word of [typed] is, or null while it is still the command itself or nothing is known about it. */
    fun slotBeingTyped(typed: String): SlotKind? {
        val tokens = typed.split(' ')
        if (tokens.size < 2) return null
        return CommandParser.slotAt(tokens[0], tokens[1], tokens.size - 2)
    }

    /** Whether [line] has a player's name where the last word of [typed] goes. */
    fun answers(typed: String, line: String): Boolean {
        val at = typed.count { it == ' ' }
        val tokens = line.split(' ')
        if (at < 1 || tokens.size <= at) return false
        return CommandParser.slotAt(tokens[0], tokens[1], at - 1) == SlotKind.PLAYER
    }
}
