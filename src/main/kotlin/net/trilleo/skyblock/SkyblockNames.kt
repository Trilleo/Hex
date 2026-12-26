package net.trilleo.skyblock

import net.minecraft.client.Minecraft
import net.trilleo.repo.SkyblockData
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.item.SkyblockItem

/**
 * What to offer in a text field that wants something Skyblock has a name for.
 *
 * Every such field in the mod asks here, so all of them know the same islands and items. What is at hand comes first,
 * then what other rules already name, then everything in the live repositories. Without those the first two remain.
 */
object SkyblockNames {

    /** Island names as the game gives them, lower-cased. [used] is what other rules hold, singly or as lists. */
    fun islands(used: Iterable<String> = emptyList()): List<String> =
        (listOfNotNull(SkyblockLocation.current) + used.flatMap(IslandList::names) + SkyblockRepo.data.islands.map { it.name })
            .distinct()

    /** Skyblock item ids, starting with what is in the player's hand. */
    fun itemIds(used: Iterable<String> = emptyList()): List<String> {
        val held = Minecraft.getInstance().player?.mainHandItem?.let(SkyblockItem::idOf)
        return (listOfNotNull(held) + used + idsIn(SkyblockRepo.data)).distinct()
    }

    /** Mobs, bosses and NPCs, as their name tags have them. */
    fun entities(): List<String> = SkyblockRepo.data.entities

    /**
     * What an item can say its id is. NEU gives every pet and every book one of its own, with a `;`, and writes a colon
     * as a dash; on the item itself those are just `PET` and `ENCHANTED_BOOK`.
     */
    private fun idsIn(data: SkyblockData): List<String> {
        ids?.let { (from, found) -> if (from === data) return found }
        val found = data.items.all.map { it.id }.filter { ';' !in it && '-' !in it }
        ids = data to found
        return found
    }

    private var ids: Pair<SkyblockData, List<String>>? = null
}
