package net.trilleo.repo

import net.trilleo.suggest.model.Near
import net.trilleo.sync.ShardText
import java.util.*

/**
 * Everything Hex currently knows about Skyblock from the live repositories, already read and checked.
 *
 * Immutable and replaced whole, so a feature holding one never sees half an update. **Any part may be empty**: a source
 * switched off, a first launch without a connection, or a file upstream that no longer reads. Empty always means "no
 * opinion", and a feature then falls back on what it ships with, so live data can add to Hex and never take it away.
 *
 * @property warps the places `/warp` goes, or empty.
 * @property warpNames every word `/warp` takes, lower-cased. What is not in here is not known to work.
 * @property islands every island, as `/locraw` and the player list name it.
 * @property book how to get items from other items. Its ids are those of [items].
 * @property sackItems the ids `/gfs` takes.
 * @property contacts the names `/call` takes.
 * @property materials what can be mined, and as which blocks.
 * @property entities mobs, bosses and NPCs by name, without levels or decoration.
 * @property commits the commit each source was read at.
 * @property problems what could not be read, for `/hexa repo`. Not translated: they are for a bug report.
 */
class SkyblockData(
    val warps: List<LiveWarp> = emptyList(),
    val warpNames: Set<String> = emptySet(),
    val islands: List<LiveIsland> = emptyList(),
    val items: ItemIndex = ItemIndex.EMPTY,
    val book: RecipeBook = RecipeBook.EMPTY,
    val sackItems: List<String> = emptyList(),
    val contacts: List<String> = emptyList(),
    val shards: ShardIndex = ShardIndex.EMPTY,
    val materials: List<LiveMaterial> = emptyList(),
    val entities: List<String> = emptyList(),
    val commits: Map<RepoSource, String> = emptyMap(),
    val problems: List<String> = emptyList(),
) {
    /** The ids `/viewrecipe` takes. A `;` marks a level or a tier, which is not how the command writes one. */
    val recipes: List<String> by lazy { items.all.filter { it.crafted && ';' !in it.id }.map { it.id } }

    /** Every name in here, for telling a Skyblock word from a misspelled one. */
    fun names(): Sequence<String> = items.all.asSequence().map { it.name } + entities + contacts +
            islands.asSequence().map { it.name } + shards.names

    companion object {
        val EMPTY = SkyblockData()
    }
}

/**
 * One place `/warp` goes.
 *
 * @property names every word for it, lower-cased, the one to offer first.
 * @property island the island it is on, lower-cased, or null when that is not known.
 * @property arrival whether it is the way onto that island rather than a spot within it.
 */
class LiveWarp(val names: List<String>, val island: String?, val arrival: Boolean)

/**
 * @property mode Hypixel's own id for the kind of server (`mining_3`), which stays when the name changes.
 * @property name what it is called, lower-cased: `dwarven mines`.
 * @property title the same as it is written: `Dwarven Mines`.
 * @property names everything any source calls it, lower-cased. They do not always agree: `garden`, `the garden`.
 * @property areas the areas on it, by name. Empty when they are not known, or when there are none.
 */
class LiveIsland(
    val mode: String,
    val name: String,
    val title: String = name,
    val names: Set<String> = setOf(name),
    val areas: List<LiveArea> = emptyList(),
)

/**
 * A part of an island with a name of its own.
 *
 * @property name as it is written: `Divan's Gateway`.
 * @property small whether it is a single house or room rather than a stretch of land.
 */
data class LiveArea(val name: String, val small: Boolean)

/**
 * Something that can be mined.
 *
 * @property key a stable id, `mithril`.
 * @property name its English name, for a material this build has no translation of.
 * @property blocks the blocks it appears as, `minecraft:gray_wool`.
 * @property islands where *all* of [blocks] mean this material, lower-cased. Grey wool is Mithril in the Dwarven Mines
 *   and plain Hard Stone in the Crystal Hollows.
 */
class LiveMaterial(val key: String, val name: String, val group: Group, val blocks: List<String>, val islands: List<String>) {
    enum class Group { MINING, GEMSTONES, ORES }
}

/** Shard and attribute names to item ids. Kept apart, because one shard's name can be another's attribute. */
class ShardIndex(private val byName: Map<String, String>, private val byAttribute: Map<String, String>) {
    val size: Int get() = byName.size
    val names: Set<String> get() = byName.keys + byAttribute.keys

    fun byName(name: String): String? = byName[ShardText.nameKey(name)]
    fun byAttribute(attribute: String): String? = byAttribute[ShardText.nameKey(attribute)]

    companion object {
        val EMPTY = ShardIndex(emptyMap(), emptyMap())
    }
}

/**
 * One Skyblock item.
 *
 * @property id Hypixel's id, `HYPERION`, or for an item that comes in kinds the id of the kind: see
 *   [net.trilleo.skyblock.item.ItemType].
 * @property name its name without colours.
 * @property rarity lower-cased, `very special`, or empty.
 * @property category what Hypixel says it is, upper-cased and without `DUNGEON`: `SWORD`, `FISHING ROD`. Empty for
 *   materials and anything else that says nothing.
 * @property wiki its wiki page, or null.
 * @property needs what has to be unlocked to craft it, `Coal III`, in Hypixel's English. Often empty.
 * @property look how to draw it, or null when that is not known.
 * @property lore its tooltip, with colour codes.
 */
class LiveItem(
    val id: String,
    val name: String,
    val rarity: String,
    val category: String,
    val wiki: String?,
    val crafted: Boolean,
    val needs: String = "",
    val look: ItemLook? = null,
    val lore: List<String> = emptyList(),
) {
    /** What the last line of its tooltip says: `LEGENDARY SWORD`. */
    val kind: String get() = "${rarity.uppercase(Locale.ROOT)} $category".trim()
}

/**
 * What an item is drawn as.
 *
 * @property item the item it is under Hypixel's names, with an id from Minecraft 1.8: `minecraft:skull`.
 * @property damage what told two items of one id apart in 1.8.
 * @property model the model it is drawn with, often one from Hypixel's resource pack. Empty for the item's own.
 * @property skin the hash of a head's skin, or empty.
 * @property color the colour of leather armor, or null.
 */
data class ItemLook(
    val item: String,
    val damage: Int = 0,
    val model: String = "",
    val skin: String = "",
    val color: Int? = null,
    val glint: Boolean = false,
)

/**
 * Every item, by id and by what a player would type to find it.
 *
 * Searched on every keystroke, so all that can be worked out beforehand is, and a search looks at each item once
 * without creating anything. Built on the repository's own thread.
 */
class ItemIndex(items: Collection<LiveItem>) {

    /** One item and what of it is searched. */
    private class Row(val item: LiveItem) {
        val name = plain(item.name)
        val initials = name.split(' ').mapNotNull { it.firstOrNull() }.joinToString("")
    }

    val all: List<LiveItem> = items.sortedBy { it.id }
    private val byId: Map<String, LiveItem> = all.associateBy { it.id }
    private val byName: Map<String, List<LiveItem>> = all.groupBy { plain(it.name) }

    /** Shorter names first, which is the order within a rank. That way a search never has to sort. */
    private val rows: Array<Row> =
        all.sortedWith(compareBy({ it.name.length }, { it.id.length }, { it.id })).map(::Row).toTypedArray()

    val size: Int get() = all.size

    operator fun get(id: String): LiveItem? = byId[id] ?: byId[id.uppercase(Locale.ROOT)]

    /** The item called exactly [name], or null when none is, or more than one: a pet has one name in every rarity. */
    fun named(name: String): LiveItem? = byName[plain(name)]?.singleOrNull()

    /**
     * The items [typed] could mean, best first, out of those [keep] lets through.
     *
     * By name as well as by id, because that is what players know: nobody would guess that Storm's Chestplate is
     * `WISE_WITHER_CHESTPLATE`. Initials count from three letters on, for `aotv`. Several words may stand anywhere in the
     * name, so `storm chest` finds it too. Within a rank the shorter name comes first, so `hyper` finds the Hyperion
     * before a thing that merely belongs to it. Misspelled words are only tried when nothing else matched.
     */
    fun search(typed: String, limit: Int, keep: (LiveItem) -> Boolean = { true }): List<LiveItem> {
        val name = plain(typed)
        if (name.isEmpty() || limit <= 0) return emptyList()
        val id = typed.trim().uppercase(Locale.ROOT).replace(' ', '_')
        val words = name.split(' ').filter { it.isNotEmpty() }
        val ranks = arrayOfNulls<ArrayList<LiveItem>>(RANKS)
        for (row in rows) {
            val rank = rank(row, name, id, words)
            if (rank < 0) continue
            val found = ranks[rank] ?: ArrayList<LiveItem>().also { ranks[rank] = it }
            if (found.size < limit && keep(row.item)) found += row.item
        }
        val found = ArrayList<LiveItem>()
        for (rank in ranks) for (item in rank ?: continue) if (found.size < limit) found += item
        return found.ifEmpty { misspelled(words, limit, keep) }
    }

    /** How well [row] fits, 0 being best, or -1 when it does not. */
    private fun rank(row: Row, name: String, id: String, words: List<String>): Int {
        val inName = place(row.name, name, ' ')
        val inId = place(row.item.id, id, '_')
        return when {
            inName == EXACT || inId == EXACT -> 0
            inName == START || inId == START || name.length >= SHORTEST_INITIALS && row.initials == name -> 1
            inName == WORD || inId == WORD -> 2
            inName == INSIDE || inId == INSIDE -> 3
            words.size > 1 && words.all { word -> place(row.name, word, ' ').let { it in EXACT..WORD } } -> 4
            else -> -1
        }
    }

    /** Where [part] first stands in [text] with the best footing: all of it, its start, the start of a word, or anywhere. */
    private fun place(text: String, part: String, gap: Char): Int {
        var at = text.indexOf(part)
        if (at < 0) return NOWHERE
        if (at == 0) return if (text.length == part.length) EXACT else START
        while (at > 0) {
            if (text[at - 1] == gap) return WORD
            at = text.indexOf(part, at + 1)
        }
        return INSIDE
    }

    /** What [words] may have been meant to be. The first letter has to be right, as it nearly always is. */
    private fun misspelled(words: List<String>, limit: Int, keep: (LiveItem) -> Boolean): List<LiveItem> {
        if (words.sumOf { it.length } < SHORTEST_GUESS) return emptyList()
        val found = ArrayList<LiveItem>()
        for (row in rows) {
            if (words.all { slip(it, row.name) } && keep(row.item)) found += row.item
            if (found.size >= limit) break
        }
        return found
    }

    private fun slip(word: String, name: String): Boolean {
        val budget = Near.budget(word.length)
        var start = 0
        while (start < name.length) {
            val end = name.indexOf(' ', start).let { if (it < 0) name.length else it }
            if (name[start] == word[0]) {
                if (name.startsWith(word, start)) return true
                if (budget > 0 && end - start >= word.length - budget) {
                    val offered = name.substring(start, end)
                    if (Near.distance(word, offered, budget) != null) return true
                    if (offered.length > word.length && Near.distance(word, offered.take(word.length), budget) != null) return true
                }
            }
            start = end + 1
        }
        return false
    }

    companion object {
        val EMPTY = ItemIndex(emptyList())

        private const val RANKS = 5
        private const val SHORTEST_INITIALS = 3
        private const val SHORTEST_GUESS = 4

        // Where one text stands in another, best first.
        private const val EXACT = 0
        private const val START = 1
        private const val WORD = 2
        private const val INSIDE = 3
        private const val NOWHERE = 4

        private val SPACES = Regex("\\s+")

        /** Lower-cased, and without the apostrophes nobody types. */
        private fun plain(text: String): String =
            text.trim().lowercase(Locale.ROOT).replace("'", "").replace("’", "").replace(SPACES, " ")
    }
}
