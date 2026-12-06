package net.trilleo.blockhighlight

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Block
import java.util.*

/**
 * The block registry, as the picker and the scanner want to read it.
 *
 * Read from the registry rather than written down, for the reason [net.trilleo.highlight.EntityTypes] is: the
 * list is then exactly what a rule can match, including anything another mod added. Cached on first use, which
 * is always long after the registry is populated.
 */
object BlockIds {

    @Volatile
    private var cached: List<String>? = null

    /** Every registered block id except air, sorted, e.g. `minecraft:gray_wool`. */
    fun ids(): List<String> {
        cached?.let { return it }
        val ids = BuiltInRegistries.BLOCK.keySet()
            .asSequence()
            .map { it.toString() }
            .filter { it != "minecraft:air" && it != "minecraft:cave_air" && it != "minecraft:void_air" }
            .sorted()
            .toList()
        cached = ids
        return ids
    }

    /** The block with this id, or null when the id is malformed or this client has no such block. */
    fun block(id: String): Block? {
        val parsed = Identifier.tryParse(id.trim().lowercase(Locale.ROOT)) ?: return null
        // containsKey first: the block registry is a defaulted one, and an unknown id must not come back as air.
        if (!BuiltInRegistries.BLOCK.containsKey(parsed)) return null
        return BuiltInRegistries.BLOCK.getValue(parsed)
    }

    /** The id of [block], e.g. `minecraft:gray_wool`. */
    fun idOf(block: Block): String = BuiltInRegistries.BLOCK.getKey(block).toString()

    fun known(id: String): Boolean = block(id) != null
}
