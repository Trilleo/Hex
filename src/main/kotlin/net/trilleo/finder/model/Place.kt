package net.trilleo.finder.model

import net.trilleo.skyblock.item.ItemType
import net.trilleo.skyblock.item.Upgrades

/** The kinds of place that are switched on and off together, and that the search screen filters by. */
enum class PlaceGroup { ISLAND, MINIONS, STORAGE, SACKS, VAULT, WARDROBE, BAGS, CARRIED }

/**
 * Every kind of place the item finder keeps track of.
 *
 * @property id how the kind is written in the save file, so it must never change.
 */
enum class PlaceKind(val id: String, val group: PlaceGroup) {
    INVENTORY("inventory", PlaceGroup.CARRIED),
    ENDER_CHEST("ender_chest", PlaceGroup.STORAGE),
    BACKPACK("backpack", PlaceGroup.STORAGE),
    RIFT_STORAGE("rift_storage", PlaceGroup.STORAGE),
    SACK("sack", PlaceGroup.SACKS),
    VAULT("vault", PlaceGroup.VAULT),
    ARMOR_SETS("armor_sets", PlaceGroup.WARDROBE),
    EQUIPMENT_SETS("equipment_sets", PlaceGroup.WARDROBE),
    EQUIPMENT("equipment", PlaceGroup.WARDROBE),
    ACCESSORY_BAG("accessory_bag", PlaceGroup.BAGS),
    QUIVER("quiver", PlaceGroup.BAGS),
    POTION_BAG("potion_bag", PlaceGroup.BAGS),
    FISHING_BAG("fishing_bag", PlaceGroup.BAGS),
    CHEST("chest", PlaceGroup.ISLAND),
    MINION("minion", PlaceGroup.MINIONS),
    MINION_CHEST("minion_chest", PlaceGroup.MINIONS);

    /** Whether it stands somewhere on the private island, rather than being opened with a command. */
    val onIsland: Boolean get() = this == CHEST || this == MINION || this == MINION_CHEST

    companion object {
        fun of(id: String): PlaceKind? = entries.firstOrNull { it.id == id }
    }
}

/** A block position, free of Minecraft types so that everything in this package can be tested without the game. */
data class BlockSpot(val x: Int, val y: Int, val z: Int) {
    override fun toString(): String = "$x,$y,$z"

    companion object {
        fun parse(text: String): BlockSpot? {
            val parts = text.split(',').map { it.trim().toIntOrNull() ?: return null }
            return if (parts.size == 3) BlockSpot(parts[0], parts[1], parts[2]) else null
        }
    }
}

/**
 * Which place it is. One of the three is set, depending on the kind: [pos] for one on the island, [name] for a sack,
 * [page] for the rest (1 for a place with a single page).
 */
data class PlaceKey(val kind: PlaceKind, val page: Int = 1, val name: String = "", val pos: BlockSpot? = null) {

    /** `chest:12,70,-5`, `backpack:3`, `sack:Mining Sack`. */
    fun encode(): String = "${kind.id}:" + when {
        kind.onIsland -> pos.toString()
        kind == PlaceKind.SACK -> name
        else -> page.toString()
    }

    companion object {
        fun decode(text: String): PlaceKey? {
            val kind = PlaceKind.of(text.substringBefore(':')) ?: return null
            val rest = text.substringAfter(':', "")
            return when {
                kind.onIsland -> BlockSpot.parse(rest)?.let { PlaceKey(kind, pos = it) }
                kind == PlaceKind.SACK -> rest.takeIf { it.isNotEmpty() }?.let { PlaceKey(kind, name = it) }
                else -> rest.toIntOrNull()?.takeIf { it > 0 }?.let { PlaceKey(kind, it) }
            }
        }
    }
}

/**
 * What an item is and looks like, apart from where it is. Shared by every stack that looks the same, which is what
 * keeps sixty chests of cobblestone from being saved as thousands of copies of one tooltip.
 *
 * @property id the Skyblock id, or null for an item without one.
 * @property name the name Hypixel gave it, without colours.
 * @property detail what tells two items of the same name apart, such as the enchantment on a book. Often empty.
 * @property lore its tooltip without colours, for searching.
 * @property look the item as JSON, enough to draw it and its tooltip. Empty when it could not be written.
 * @property type exactly which item it is: see [ItemType]. Null when that could not be told.
 * @property upgrades what has been put into it.
 */
data class ItemFace(
    val id: String?,
    val name: String,
    val detail: String = "",
    val lore: List<String> = emptyList(),
    val look: String = "",
    val type: String? = ItemType.ofId(id),
    val upgrades: Upgrades = Upgrades.NONE,
) {
    /** The same for two stacks a player would not tell apart, though their tooltips may differ in a number. */
    val sameAs: String get() = "${id.orEmpty()}|$name|$detail" + if (upgrades.isEmpty) "" else "|$upgrades"
}

/** One stack in one slot. [uuid] is only on items that don't stack, and names that single item for good. */
data class StoredItem(val face: ItemFace, val slot: Int, val count: Int, val uuid: String? = null)

/**
 * One place and what was in it when it was last looked at. Never changed, only replaced, so a save can read it from
 * another thread.
 *
 * @property readAt when its menu was last closed.
 * @property updatedAt when chat last changed it, for a sack. 0 when never.
 * @property title what the place is called where that differs between two of a kind: a backpack's size, a minion's
 *   type, the block a chest is.
 * @property label the name the player gave it.
 * @property other the second half of a double chest. The first 27 slots are in the block of [key], the rest in this one.
 * @property unsure a chat message left something out, so the amounts may be wrong until the place is opened again.
 */
data class StoredPlace(
    val key: PlaceKey,
    val items: List<StoredItem>,
    val readAt: Long,
    val updatedAt: Long = 0,
    val title: String = "",
    val label: String = "",
    val other: BlockSpot? = null,
    val unsure: Boolean = false,
) {
    /** When Hex last knew something about it. */
    val knownAt: Long get() = maxOf(readAt, updatedAt)

    fun covers(spot: BlockSpot): Boolean = key.pos == spot || other == spot
}
