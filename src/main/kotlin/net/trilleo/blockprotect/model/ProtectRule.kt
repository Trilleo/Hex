package net.trilleo.blockprotect.model

import net.minecraft.network.chat.Component
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.item.ItemIdentity
import net.trilleo.skyblock.item.ItemValue
import java.util.*

/**
 * One rule saying which blocks the player must not break by accident, where, and while holding what: block types, the
 * ground below the player's feet, or both at once.
 *
 * Shaped like [net.trilleo.blockhighlight.model.BlockRule] on purpose — same name, block list and island
 * fields, same plain-class identity semantics for the editor screens, same `var`-only no-arg form for GSON.
 */
class ProtectRule {
    /** Stable identity, a UUID string. */
    var id: String = ""

    /** The rule's name, lowercased and unique — what `/hexa protect` and the list name it by. */
    var name: String = ""

    var enabled: Boolean = true

    /** The protected block ids, e.g. `minecraft:melon_stem`, lowercased, de-duplicated and sorted. */
    var blocks: MutableList<String> = mutableListOf()

    /**
     * The rule only protects blocks lower than the player's feet, so that a stray swing digs no hole in the floor. It
     * narrows [blocks], and with none of those it covers every block down there.
     */
    var belowFeet: Boolean = false

    /** Where this rule applies: islands, areas of them, or `""` for anywhere. See [LocationValue]. */
    var island: String = ""

    /**
     * The rule only protects while the main hand holds one of these, or always when empty. Every form of
     * [ItemValue] is understood, so this can be a kind of item, one single copy, or a plain Minecraft item.
     */
    var heldItems: MutableList<String> = mutableListOf()

    /**
     * Whether this rule protects block [blockId] at [here] while the hand holds [held], null for an empty one.
     *
     * @param below whether that block is lower than the player's feet.
     */
    fun protects(blockId: String, here: Here, held: ItemIdentity?, below: Boolean = false): Boolean {
        if (!enabled || belowFeet && !below) return false
        if (blockId !in blocks && !(belowFeet && blocks.isEmpty())) return false
        if (!LocationValue.allows(island, here)) return false
        return heldItems.isEmpty() || ItemValue.matchesAny(heldItems, held)
    }

    /** A short description of what this rule covers, for the list screen and `/hexa protect list`. */
    fun summary(): String {
        val what = when (blocks.size) {
            0 -> if (belowFeet) Component.translatable("hex.block_protect.every_block").string else "no blocks"
            1 -> blocks[0].removePrefix("minecraft:")
            else -> "${blocks.size} blocks"
        }
        val where = if (belowFeet) " — ${Component.translatable("hex.block_protect.below_feet").string}" else ""
        val holding = if (heldItems.isEmpty()) "" else " — holding ${ItemValue.describe(heldItems).string}"
        return "$what$where — ${LocationValue.phrase(island)}$holding"
    }

    /** Folds, de-duplicates and sorts [blocks]. Called whenever the list changes. */
    fun normalizeBlocks() {
        blocks = blocks.asSequence()
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .map { if (':' in it) it else "minecraft:$it" }
            .distinct()
            .sorted()
            .toMutableList()
    }

    /** Puts [heldItems] in the form [ItemValue] compares, without blanks and duplicates. */
    fun normalizeHeldItems() {
        heldItems = ItemValue.clean(heldItems).toMutableList()
    }
}
