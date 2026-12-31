package net.trilleo.blockprotect

import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockPresets
import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.SkyblockLocation
import java.util.*

/**
 * Ready-made protection rules, offered on the presets screen and by `/hexa protect preset`, plus the block
 * kinds lock-on mining treats as one.
 *
 * Presets are only starting points: adding one copies it into the player's own rules, where it can be edited.
 */
object BlockProtectPresets {

    /**
     * One preset. [key] names it in the language file, as `hex.block_protect.preset.<key>`.
     *
     * @property belowFeet see [ProtectRule.belowFeet].
     * @property island where it applies, as a [LocationValue].
     */
    class Preset(
        val key: String,
        val blocks: List<String>,
        val belowFeet: Boolean = false,
        val island: String = LocationValue.ANYWHERE,
    ) {
        val title: Component get() = Component.translatable("hex.block_protect.preset.$key")

        /** What it protects: its blocks by id, or in words where it names none. */
        val description: Component
            get() = if (blocks.isEmpty()) {
                Component.translatable("hex.block_protect.preset.$key.tooltip")
            } else {
                Component.literal(blocks.joinToString("\n") { it.removePrefix("minecraft:") })
            }

        /** A fresh rule copied from this preset, named in the player's language. */
        fun toRule(): ProtectRule = ProtectRule().apply {
            id = UUID.randomUUID().toString()
            name = BlockProtectConfig.uniqueName(title.string)
            blocks = this@Preset.blocks.toMutableList()
            belowFeet = this@Preset.belowFeet
            island = this@Preset.island
        }
    }

    private fun preset(key: String, vararg ids: String) = Preset(key, ids.map { "minecraft:$it" })

    val all: List<Preset> = listOf(
        preset("stems", "melon_stem", "attached_melon_stem", "pumpkin_stem", "attached_pumpkin_stem"),
        preset("farmland", "farmland"),
        preset("storage", "chest", "trapped_chest", "barrel", "ender_chest", "hopper"),
        // For powder grinding, where a block broken in the Crystal Hollows stays broken and leaves a hole to fall into.
        Preset("ground", emptyList(), belowFeet = true, island = "crystal hollows"),
    )

    /** The preset with this key, or null. */
    fun byKey(key: String): Preset? = all.firstOrNull { it.key == key }

    private class Kinds(val presets: List<BlockPresets.Preset>, val island: String?, val byBlock: Map<String, String>)

    private var kinds: Kinds? = null

    /**
     * The lock-on kind of block [id] where the player is. A block in one of Block Highlight's presets belongs to that
     * preset — Mithril's six blocks are one kind, a gemstone's glass and pane are one kind, an ore and its deepslate
     * form are one kind. Every other block is its own kind.
     */
    fun kindOf(id: String): String {
        val presets = BlockPresets.all
        val here = SkyblockLocation.here
        val current = kinds?.takeIf { it.presets === presets && it.island == here.place }
            ?: Kinds(presets, here.place, kindsOn(here, presets)).also { kinds = it }
        return current.byBlock[id] ?: id
    }

    /**
     * Block id to kind on the island the player is on.
     *
     * What a block means there comes first: grey wool is Mithril in the Dwarven Mines and Hard Stone in the Crystal
     * Hollows. Past that a preset this build ships counts everywhere, as it always has. One that is only in the live
     * repositories does not, or plain stone would be of one kind with terracotta on the player's own island.
     */
    internal fun kindsOn(here: Here, presets: List<BlockPresets.Preset>): Map<String, String> = buildMap {
        val shipped = BlockPresets.bundled.mapTo(HashSet()) { it.key }
        val (found, elsewhere) = presets.partition { LocationValue.isIn(it.island, here) }
        (found + elsewhere.filter { it.key in shipped }).forEach { preset ->
            preset.blocks.forEach { id -> putIfAbsent(id, "preset:${preset.key}") }
        }
    }
}
