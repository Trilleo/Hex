package net.trilleo.repo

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
 */
class LiveIsland(val mode: String, val name: String)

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

/** Every item, by id and by what a player would type to find it. */
class ItemIndex(items: Collection<LiveItem>) {
    val all: List<LiveItem> = items.sortedBy { it.id }
    private val byId: Map<String, LiveItem> = all.associateBy { it.id }
    private val folded: List<String> = all.map { plain(it.name) }
    private val byName: Map<String, List<LiveItem>> = all.groupBy { plain(it.name) }
    private val initials: List<String> = folded.map { name -> name.split(' ').mapNotNull { it.firstOrNull() }.joinToString("") }

    val size: Int get() = all.size

    operator fun get(id: String): LiveItem? = byId[id.uppercase(Locale.ROOT)]

    /** The item called exactly [name], or null when none is, or more than one: a pet has one name in every rarity. */
    fun named(name: String): LiveItem? = byName[plain(name)]?.singleOrNull()

    /**
     * The items [typed] could mean, best first.
     *
     * By name as well as by id, because that is what players know: nobody would guess that Storm's Chestplate is
     * `WISE_WITHER_CHESTPLATE`. Initials count from three letters on, for `aotv`. Within a rank the shorter name comes first, so `hyper` finds the Hyperion before a
     * thing that merely belongs to it.
     */
    fun search(typed: String, limit: Int): List<LiveItem> {
        val name = plain(typed)
        if (name.isEmpty() || limit <= 0) return emptyList()
        val id = typed.trim().uppercase(Locale.ROOT).replace(' ', '_')
        val found = ArrayList<Pair<Int, LiveItem>>()
        all.forEachIndexed { i, item ->
            val called = folded[i]
            val rank = when {
                item.id == id || called == name -> 0
                called.startsWith(name) || item.id.startsWith(id) || name.length >= 3 && initials[i] == name -> 1
                " $name" in called || "_$id" in item.id -> 2
                name in called || id in item.id -> 3
                else -> return@forEachIndexed
            }
            found += rank to item
        }
        return found.sortedWith(compareBy({ it.first }, { it.second.name.length }, { it.second.id.length }, { it.second.id }))
            .take(limit).map { it.second }
    }

    companion object {
        val EMPTY = ItemIndex(emptyList())

        /** Lower-cased, and without the apostrophes nobody types. */
        private fun plain(text: String): String = text.trim().lowercase(Locale.ROOT).replace("'", "").replace("’", "")
    }
}
