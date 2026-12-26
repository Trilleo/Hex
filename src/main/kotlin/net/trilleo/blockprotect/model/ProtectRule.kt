package net.trilleo.blockprotect.model

import net.trilleo.skyblock.IslandList
import java.util.*

/**
 * One rule naming block types the player must not break by accident, where, and while holding what.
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

    /** The Skyblock islands this rule applies on, or `""` for "anywhere". See [IslandList]. */
    var island: String = ""

    /**
     * The rule only protects while the main hand holds one of these, or always when empty.
     *
     * An entry with a `:` is a vanilla item id (`minecraft:diamond_hoe`), lowercased; anything else is a Skyblock
     * item id (`MELON_DICER`), uppercased — so matching is a plain `==` against what [HeldIdentity] reads.
     */
    var heldItems: MutableList<String> = mutableListOf()

    /** Whether this rule protects block [blockId] on [island] while the hand holds [held]. */
    fun protects(blockId: String, island: String?, held: HeldIdentity): Boolean {
        if (!enabled || blockId !in blocks) return false
        if (!IslandList.allows(this.island, island)) return false
        if (heldItems.isEmpty()) return true
        return heldItems.any { it == held.skyblockId || it == held.itemId }
    }

    /** A short description of what this rule covers, for the list screen and `/hexa protect list`. */
    fun summary(): String {
        val what = when (blocks.size) {
            0 -> "no blocks"
            1 -> blocks[0].removePrefix("minecraft:")
            else -> "${blocks.size} blocks"
        }
        val where = island.ifBlank { "any island" }
        val holding = when (heldItems.size) {
            0 -> ""
            1 -> " — holding ${heldItems[0].removePrefix("minecraft:")}"
            else -> " — holding ${heldItems.size} items"
        }
        return "$what — $where$holding"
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

    /** Folds [heldItems] to the case each kind matches in, and drops blanks and duplicates. */
    fun normalizeHeldItems() {
        heldItems = heldItems.asSequence()
            .map(::normalizeHeld)
            .filter { it.isNotEmpty() }
            .distinct()
            .toMutableList()
    }

    companion object {
        /** One held-item entry folded to its matching case: vanilla ids lower, Skyblock ids upper. */
        fun normalizeHeld(raw: String): String {
            val value = raw.trim()
            return if (':' in value) value.lowercase(Locale.ROOT) else value.uppercase(Locale.ROOT)
        }

        /** A comma- or space-separated list as the editor's text field holds it, folded. */
        fun parseHeld(text: String): MutableList<String> =
            text.split(',', ' ').map(::normalizeHeld).filter { it.isNotEmpty() }.distinct().toMutableList()
    }
}

/**
 * What the main hand holds, in both the ways a [ProtectRule] can name it: the Skyblock item id (`MELON_DICER`)
 * when it has one, and the vanilla item id (`minecraft:diamond_hoe`) always — empty for an empty hand.
 */
data class HeldIdentity(val skyblockId: String?, val itemId: String?) {
    companion object {
        val EMPTY = HeldIdentity(null, null)
    }
}
