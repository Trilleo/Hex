package net.trilleo.finder.model

import net.trilleo.skyblock.item.Upgrades
import net.trilleo.suggest.model.Near
import java.util.*

/**
 * One result: one item in one place.
 *
 * @property items its stacks there.
 * @property type exactly which item it is, or null when that is not known.
 * @property total how many there are across all places, this one included, whatever has been done to each of them.
 * @property places in how many places that is.
 */
class Found(
    val face: ItemFace,
    val place: StoredPlace,
    val items: List<StoredItem>,
    val type: String?,
    val total: Long,
    val places: Int,
) {
    val count: Long = items.sumOf { it.count.toLong() }
}

/**
 * Every stored item, laid out for searching. Built when the search opens and searched on every keystroke.
 *
 * @param carried uuids of what the player has on them right now. Those items are not in storage any more, even if
 *   nothing has been opened since that would have shown it.
 * @param describe a place's name as the player reads it, so that `backpack 3` or a chest's own name finds what is in it.
 * @param words the names and types of items beyond what the stacks themselves say.
 */
class FinderIndex(
    places: Collection<StoredPlace>,
    carried: Set<String>,
    private val words: Words = Words(),
    describe: (StoredPlace) -> String,
) {
    /**
     * @property typeOf exactly which item a stack is.
     * @property nameOf what an item of a type is called before anything is done to it, so that `hyperion` means a Heroic
     *   Hyperion with five stars as much as a plain one.
     * @property upgrades what has been put into an item, as the player would read it.
     */
    class Words(
        val typeOf: (ItemFace) -> String? = { it.type },
        val nameOf: (String) -> String? = { null },
        val upgrades: (Upgrades) -> String = { "" },
    )

    private inner class Row(val found: Found, describe: String) {
        val name = fold(found.face.name)
        val plain = found.type?.let(words.nameOf)?.let(::fold) ?: name
        val title = if (found.face.detail.isEmpty()) name else "$name ${fold(found.face.detail)}"
        val id = found.face.id.orEmpty().lowercase(Locale.ROOT)
        val initials = name.split(' ').mapNotNull { it.firstOrNull(Char::isLetterOrDigit) }.joinToString("")
        val place = fold(describe)
        val all by lazy {
            "$title $id $place ${fold(words.upgrades(found.face.upgrades))} ${fold(found.face.lore.joinToString(" "))}"
        }
    }

    private val rows: List<Row>

    init {
        class Pile(val face: ItemFace, val place: StoredPlace) {
            val items = ArrayList<StoredItem>()
            val type = words.typeOf(face)
            val kind = type ?: face.sameAs
        }

        val piles = ArrayList<Pile>()
        for (place in places) {
            val here = LinkedHashMap<String, Pile>()
            for (item in place.items) {
                if (item.count <= 0) continue
                if (item.uuid != null && item.uuid in carried && place.key.kind != PlaceKind.INVENTORY) continue
                here.getOrPut(item.face.sameAs) { Pile(item.face, place) }.items += item
            }
            piles += here.values
        }
        val totals = HashMap<String, Long>()
        val spread = HashMap<String, MutableSet<PlaceKey>>()
        piles.forEach { pile ->
            totals.merge(pile.kind, pile.items.sumOf { it.count.toLong() }, Long::plus)
            spread.getOrPut(pile.kind) { HashSet() } += pile.place.key
        }
        rows = piles.map { pile ->
            val found = Found(pile.face, pile.place, pile.items, pile.type, totals.getValue(pile.kind), spread.getValue(pile.kind).size)
            Row(found, describe(pile.place))
        }
    }

    val isEmpty: Boolean get() = rows.isEmpty()

    /** What an empty search box shows. The same every time, and it is asked for whenever the search opens. */
    private val inOrder: List<Row> by lazy { rows.sortedWith(compareBy({ it.name }, { it.found.face.detail }, ::reach)) }

    /** Prepares the tooltips for searching, on whatever thread has the time. A search that comes sooner does it itself. */
    fun warm() = rows.forEach { it.all }

    /** Every item whose type is known, by that type. */
    val byType: Map<String, List<Found>> by lazy {
        rows.map { it.found }.filter { it.type != null }.groupBy { it.type!! }
    }

    /** The groups that hold anything, in their usual order. */
    val groups: List<PlaceGroup> = rows.mapTo(TreeSet()) { it.found.place.key.kind.group }.toList()

    /**
     * The items [typed] could mean, best first, only from [group] when one is given. Everything when nothing is typed.
     *
     * The name counts most, then a chest's own name, then the rest of the tooltip. Every word has to be found, in any
     * order. Misspelled words are only tried when nothing else matched, so they never crowd out a real result.
     */
    fun search(typed: String, group: PlaceGroup? = null): List<Found> {
        val query = fold(typed).replace(SPACES, " ").trim()
        val pool = (if (query.isEmpty()) inOrder else rows).let { all -> if (group == null) all else all.filter { it.found.place.key.kind.group == group } }
        if (query.isEmpty()) return pool.map { it.found }
        val words = query.split(' ')
        val ranked = pool.mapNotNull { row -> rank(row, query, words)?.let { it to row } }
            .ifEmpty { pool.mapNotNull { row -> if (words.all { slip(it, row) }) 0 to row else null } }
        return ranked.sortedWith(
            compareBy({ it.first }, { it.second.title.length }, { it.second.title }, { reach(it.second) }, { -it.second.found.count }),
        ).map { it.second.found }
    }

    private fun rank(row: Row, query: String, words: List<String>): Int? = when {
        row.name == query || row.title == query || row.plain == query || row.id == query.replace(' ', '_') -> 0
        row.name.startsWith(query) || row.plain.startsWith(query) || query.length >= SHORTEST_INITIALS && row.initials.endsWith(query) -> 1
        " $query" in row.title -> 2
        query in row.title || query.replace(' ', '_') in row.id -> 3
        words.all { it in row.title } -> 4
        words.all { it in row.place } -> 5
        words.all { it in row.all } -> 6
        else -> null
    }

    /** Whether [word] is a slip of the finger away from a word of the item's name. */
    private fun slip(word: String, row: Row): Boolean {
        val budget = Near.budget(word.length)
        return row.title.split(' ').any { offered ->
            word in offered || budget > 0 && (Near.distance(word, offered, budget) != null ||
                    offered.length > word.length && Near.distance(word, offered.take(word.length), budget) != null)
        }
    }

    /** What is quickest to get at first: on the player, then by command, then on the island. */
    private fun reach(row: Row): Int = row.found.place.key.kind.ordinal

    companion object {
        private val SPACES = Regex("\\s+")

        /** From three letters on, as in `aotv`. Matched at the end, since a reforge puts a word in front of the name. */
        private const val SHORTEST_INITIALS = 3

        /** Lower-cased, and without the apostrophes nobody types. */
        fun fold(text: String): String = text.lowercase(Locale.ROOT).replace("'", "").replace("’", "")
    }
}
