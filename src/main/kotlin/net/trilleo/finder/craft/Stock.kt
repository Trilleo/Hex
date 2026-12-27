package net.trilleo.finder.craft

import net.trilleo.finder.model.Found
import net.trilleo.finder.model.PlaceKind

/** Part of what is in one place: [count] of [found]. */
class Share(val found: Found, val count: Long)

/**
 * What the player owns, as something to craft from.
 *
 * Any copy of an item will do for a recipe, however it has been reforged, starred or enchanted, so they all count. When
 * there is a choice, the plainest copies are handed out first and the ones closest at hand next.
 */
class Stock(owned: Map<String, List<Found>>) {

    /** Best to use first. */
    private val owned: Map<String, List<Found>> = owned.mapValues { (_, all) -> all.sortedWith(ORDER) }

    fun of(type: String): List<Found> = owned[type].orEmpty()

    fun count(type: String): Long = of(type).sumOf { it.count }

    /** One plan's way through the stock. What is taken here is not there to be taken again. */
    inner class Draft {
        private val taken = HashMap<String, Long>()

        fun left(type: String): Long = count(type) - (taken[type] ?: 0)

        fun take(type: String, wanted: Long): List<Share> {
            var skip = taken[type] ?: 0
            var open = minOf(wanted, left(type))
            if (open <= 0) return emptyList()
            taken.merge(type, open, Long::plus)
            val shares = ArrayList<Share>()
            for (found in of(type)) {
                val there = found.count - skip
                skip = (skip - found.count).coerceAtLeast(0)
                if (there <= 0) continue
                val part = minOf(there, open)
                shares += Share(found, part)
                open -= part
                if (open == 0L) break
            }
            return shares
        }
    }

    companion object {
        /** From the easiest to use to what the player is least likely to want taken: what they wear. */
        private val PLACES = listOf(
            PlaceKind.INVENTORY, PlaceKind.SACK, PlaceKind.ENDER_CHEST, PlaceKind.BACKPACK, PlaceKind.VAULT, PlaceKind.CHEST,
            PlaceKind.MINION_CHEST, PlaceKind.MINION, PlaceKind.QUIVER, PlaceKind.POTION_BAG, PlaceKind.FISHING_BAG,
            PlaceKind.ACCESSORY_BAG, PlaceKind.EQUIPMENT_SETS, PlaceKind.ARMOR_SETS, PlaceKind.EQUIPMENT, PlaceKind.RIFT_STORAGE,
        )

        private val ORDER = compareBy<Found>({ it.face.upgrades.weight }, { PLACES.indexOf(it.place.key.kind) }, { it.place.key.page })

        /** Where Hypixel's Supercraft takes ingredients from by itself. */
        private val SUPERCRAFT = setOf(PlaceKind.INVENTORY, PlaceKind.SACK, PlaceKind.ENDER_CHEST, PlaceKind.BACKPACK)

        fun inReach(found: Found): Boolean = found.place.key.kind in SUPERCRAFT
    }
}
