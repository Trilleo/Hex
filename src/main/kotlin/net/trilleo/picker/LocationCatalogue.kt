package net.trilleo.picker

import net.trilleo.repo.LiveArea
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.Island
import net.trilleo.skyblock.Islands
import net.trilleo.skyblock.LocationValue
import net.trilleo.suggest.model.Near

/** The ways to narrow the list down, in the order of the buttons. */
enum class LocationFilter {
    ALL, HERE, RECENT, CHOSEN;

    val id: String get() = name.lowercase()
}

/** One line of the picker's list. */
sealed interface LocationRow {
    /** What choosing it gives, or null for a line that can't be chosen. */
    val value: String?

    /** Which line it is, or null for one that can't be chosen. */
    val key: RowKey<LocationFilter>?

    /** A whole island. [areas] is how many can be shown below it. */
    class Whole(
        override val value: String, private val section: LocationFilter, val title: String, val mode: String?, val areas: Int, val open: Boolean, val here: Boolean,
    ) : LocationRow {
        override val key get() = RowKey(section, value)
    }

    /** An area, [under] the line of its island or on its own. */
    class Part(
        override val value: String, private val section: LocationFilter, val title: String, val island: String, val mode: String?, val small: Boolean,
        val under: Boolean, val here: Boolean,
    ) : LocationRow {
        override val key get() = RowKey(section, value, under)
    }

    /** What was typed, for a place no list has. */
    class Typed(override val value: String) : LocationRow {
        override val key get() = RowKey(LocationFilter.ALL, value)
    }

    /** Says what follows. */
    class Heading(val section: LocationFilter) : LocationRow {
        override val value: String? get() = null
        override val key: RowKey<LocationFilter>? get() = null
    }
}

/**
 * What the location picker has to offer, and what of it fits what was typed.
 *
 * Touches no part of the game, and is unit tested.
 *
 * @param areas whether single areas can be chosen, or whole islands only.
 * @param here where the player is.
 * @param hereTitle the area they are in as the sidebar writes it.
 * @param seen the areas of an island that only the player's own sidebar has told of.
 */
class LocationCatalogue(
    private val islands: List<Island>,
    private val areas: Boolean,
    private val here: Here = Here.UNKNOWN,
    private val hereTitle: String? = null,
    private val seen: (String) -> List<LiveArea> = { emptyList() },
) {
    private val areasOf = HashMap<String, List<LiveArea>>()

    val filters: List<LocationFilter> = LocationFilter.entries.filter { it != LocationFilter.HERE || here.place != null }

    /** Where the player is, as something to choose, or null when that is not known. */
    val current: String? get() = here.place?.let { LocationValue.of(it) }

    /** The area the player is in, or null when it has none, or none that can be chosen. */
    val currentArea: String?
        get() = if (!areas || here.island == null || here.area == null) null else LocationValue.of(here.island, here.area)

    /**
     * The lines to show.
     *
     * @param recent what was chosen lately, and [chosen] what is chosen now.
     * @param open the lines whose areas are shown below them.
     */
    fun rows(filter: LocationFilter, typed: String, recent: List<String>, chosen: List<String>, open: Set<RowKey<LocationFilter>>): List<LocationRow> {
        val query = fold(typed.trim())
        val rows = when (filter) {
            LocationFilter.ALL -> if (query.isEmpty()) everything(recent, open) else found(query, open)
            LocationFilter.HERE -> hereAndAround().filter { fits(it, query) }
            LocationFilter.RECENT -> listed(usable(recent), filter, query, open)
            LocationFilter.CHOSEN -> listed(chosen, filter, query, open)
        }
        return rows + listOfNotNull(typed(typed, rows))
    }

    private fun everything(recent: List<String>, open: Set<RowKey<LocationFilter>>): List<LocationRow> = buildList {
        val lately = usable(recent).take(FEW_RECENT)
        if (here.place != null) {
            add(LocationRow.Heading(LocationFilter.HERE))
            addAll(listed(listOfNotNull(current, currentArea), LocationFilter.HERE, "", open))
        }
        if (lately.isNotEmpty()) {
            add(LocationRow.Heading(LocationFilter.RECENT))
            addAll(listed(lately, LocationFilter.RECENT, "", open))
        }
        if (isNotEmpty()) add(LocationRow.Heading(LocationFilter.ALL))
        islands.forEach { addAll(island(it, open)) }
    }

    /** The lines for [entries] that fit [query], each with its areas right below it where that was asked for. */
    private fun listed(entries: List<String>, section: LocationFilter, query: String, open: Set<RowKey<LocationFilter>>): List<LocationRow> =
        entries.map { row(it, section, open) }.filter { fits(it, query) }.flatMap { row ->
            val island = if (row is LocationRow.Whole && row.open) find(row.value) else null
            listOf(row) + island?.let { areas(it).map { area -> part(it, area, section, under = true) } }.orEmpty()
        }

    /** Where the player is, and then the rest of the island. Its areas are all there already, so there is nothing to unfold. */
    private fun hereAndAround(): List<LocationRow> {
        val section = LocationFilter.HERE
        val whole = current?.let { row(it, section, emptySet(), folds = false) } ?: return emptyList()
        val part = currentArea?.let { row(it, section, emptySet()) }
        val others = if (areas) find(whole.value.orEmpty())?.let { island -> areas(island).map { part(island, it, section, under = false) } }.orEmpty() else emptyList()
        return listOfNotNull(whole, part) + others.filter { part == null || !LocationValue.same(it.value.orEmpty(), part.value.orEmpty()) }
    }

    /** Islands and areas in one list, best first. Every word has to be there, in the area's name or in its island's. */
    private fun found(query: String, open: Set<RowKey<LocationFilter>>): List<LocationRow> {
        val words = query.split(' ').filter { it.isNotEmpty() }
        val ranked = ArrayList<Pair<Int, List<LocationRow>>>()
        for (island in islands) {
            rank(island, query, words)?.let { ranked += it to island(island, open) }
            if (!areas) continue
            for (area in areas(island)) {
                val name = fold(area.name)
                val rank = rank(listOf(name), query, words) ?: if (words.size > 1 && words.all { it in name || it in fold(island.title) } && words.any { it in name }) 4 else null
                rank?.let { ranked += it to listOf(part(island, area, LocationFilter.ALL, under = false)) }
            }
        }
        if (ranked.isEmpty()) return misspelled(words, open)
        return ranked.sortedBy { it.first }.flatMap { it.second }
    }

    /** By what it is called today, and behind that by what it once was. Only a former name in full is as good as the present one. */
    private fun rank(island: Island, query: String, words: List<String>): Int? {
        val names = names(island)
        rank(names.take(1), query, words)?.let { return it }
        return rank(names.drop(1), query, words)?.let { if (it == 0) 0 else it + FORMER }
    }

    private fun rank(names: List<String>, query: String, words: List<String>): Int? = names.mapNotNull { name ->
        when {
            name == query || name == "the $query" -> 0
            name.startsWith(query) || name.startsWith("the $query") -> 1
            " $query" in name -> 2
            words.all { it in name } -> 3
            else -> null
        }
    }.minOrNull()

    private fun misspelled(words: List<String>, open: Set<RowKey<LocationFilter>>): List<LocationRow> {
        fun close(name: String) = words.all { word ->
            val budget = Near.budget(word.length)
            name.split(' ').any { offered -> budget > 0 && Near.distance(word, offered, budget) != null || offered.startsWith(word) }
        }
        return islands.flatMap { island ->
            (if (names(island).any(::close)) island(island, open) else emptyList()) +
                    if (areas) areas(island).filter { close(fold(it.name)) }.map { part(island, it, LocationFilter.ALL, under = false) } else emptyList()
        }
    }

    // ---- lines ---------------------------------------------------------------------------------------

    /** An island in the list of all of them. */
    private fun island(island: Island, open: Set<RowKey<LocationFilter>>): List<LocationRow> {
        val section = LocationFilter.ALL
        val parts = if (areas) areas(island) else emptyList()
        val isOpen = parts.isNotEmpty() && RowKey(section, island.name) in open
        val row = LocationRow.Whole(island.name, section, island.title, island.mode, parts.size, isOpen, isHere(island.name))
        return if (isOpen) listOf(row) + parts.map { part(island, it, section, under = true) } else listOf(row)
    }

    private fun part(island: Island, area: LiveArea, section: LocationFilter, under: Boolean): LocationRow {
        val value = LocationValue.of(island.name, area.name)
        return LocationRow.Part(value, section, area.name, island.title, island.mode, area.small, under, isHere(value))
    }

    /** The line for an entry as a rule holds it, under the name its island has today. Without [folds] its areas can't be shown below it. */
    private fun row(entry: String, section: LocationFilter, open: Set<RowKey<LocationFilter>>, folds: Boolean = true): LocationRow {
        val name = LocationValue.island(entry)
        val island = find(name)
        val area = LocationValue.area(entry)
        if (area == null) {
            val value = island?.name ?: name
            val parts = if (areas && folds && island != null) areas(island).size else 0
            return LocationRow.Whole(value, section, Islands.title(name), island?.mode, parts, parts > 0 && RowKey(section, value) in open, isHere(entry))
        }
        val title = if (area == here.area && hereTitle != null) hereTitle else LocationValue.areaTitle(entry)
        val small = island?.areas?.any { it.small && it.name.equals(area, ignoreCase = true) } == true
        return LocationRow.Part(LocationValue.of(island?.name ?: name, area), section, title, Islands.title(name), island?.mode, small, under = false, isHere(entry))
    }

    /** The island called [name], today or formerly, as this list has it. */
    private fun find(name: String): Island? = Islands.find(name)?.let { known -> islands.firstOrNull { it.mode == known.mode } ?: known }

    /** The areas of [island]: stretches of land first, then houses and rooms, each by name. */
    private fun areas(island: Island): List<LiveArea> = areasOf.getOrPut(island.mode) {
        (island.areas + seen(island.mode)).distinctBy { fold(it.name) }.sortedWith(compareBy({ it.small }, { fold(it.name).removePrefix("the ") }))
    }

    private fun usable(entries: List<String>): List<String> = if (areas) entries else entries.filter { LocationValue.area(it) == null }

    private fun isHere(entry: String): Boolean = LocationValue.isIn(entry, here)

    private fun fits(row: LocationRow, query: String): Boolean {
        val name = when (row) {
            is LocationRow.Whole -> Islands.find(row.value)?.let(::names)?.joinToString(" ") ?: fold(row.title)
            is LocationRow.Part -> fold("${row.title} ${row.island}")
            else -> return true
        }
        return query.split(' ').all { it in name }
    }

    private fun typed(typed: String, rows: List<LocationRow>): LocationRow? {
        val value = LocationValue.normalize(typed.replace(LocationValue.SEPARATOR, ' ')).let { if (areas) it else LocationValue.island(it) }
        if (value.length < SHORTEST_NAME || rows.any { it.value != null && LocationValue.same(it.value!!, value) }) return null
        // An area's whole name is that area, and not an island nobody has heard of. That is so on the pages that don't list it, too.
        if (areas && islands.any { island -> areas(island).any { fold(it.name) == fold(value) } }) return null
        return LocationRow.Typed(value)
    }

    /** Everything [island] goes by, its former names included, so that whoever still says Galatea finds it. */
    private fun names(island: Island): List<String> = Islands.namesOf(island.mode).map(::fold)

    private companion object {
        const val FEW_RECENT = 5
        const val SHORTEST_NAME = 3
        const val FORMER = 4

        fun fold(text: String): String = text.lowercase().replace("'", "").replace("’", "")
    }
}
