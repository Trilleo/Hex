package net.trilleo.blockprotect

import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockPresets
import net.trilleo.blockprotect.model.ProtectRule
import java.util.*

/**
 * Ready-made protection rules, offered on the presets screen and by `/hexa protect preset`, plus the block
 * kinds lock-on mining treats as one.
 *
 * Presets are only starting points: adding one copies it into the player's own rules, where it can be edited.
 */
object BlockProtectPresets {

    /** One preset. [key] names it in the language file, as `hex.block_protect.preset.<key>`. */
    class Preset(val key: String, val blocks: List<String>) {
        val title: Component get() = Component.translatable("hex.block_protect.preset.$key")

        /** A fresh rule copied from this preset, named in the player's language. */
        fun toRule(): ProtectRule = ProtectRule().apply {
            id = UUID.randomUUID().toString()
            name = BlockProtectConfig.uniqueName(title.string)
            blocks = this@Preset.blocks.toMutableList()
        }
    }

    private fun preset(key: String, vararg ids: String) = Preset(key, ids.map { "minecraft:$it" })

    val all: List<Preset> = listOf(
        preset("stems", "melon_stem", "attached_melon_stem", "pumpkin_stem", "attached_pumpkin_stem"),
        preset("farmland", "farmland"),
        preset("storage", "chest", "trapped_chest", "barrel", "ender_chest", "hopper"),
    )

    /** The preset with this key, or null. */
    fun byKey(key: String): Preset? = all.firstOrNull { it.key == key }

    /**
     * Block id to lock-on kind. A block in one of Block Highlight's presets belongs to that preset — Mithril's
     * six blocks are one kind, a gemstone's glass and pane are one kind, an ore and its deepslate form are one
     * kind. Every other block is its own kind.
     */
    private val kinds: Map<String, String> by lazy {
        buildMap {
            BlockPresets.all.forEach { preset ->
                preset.blocks.forEach { id -> putIfAbsent(id, "preset:${preset.key}") }
            }
        }
    }

    /** The lock-on kind of block [id]. */
    fun kindOf(id: String): String = kinds[id] ?: id
}
