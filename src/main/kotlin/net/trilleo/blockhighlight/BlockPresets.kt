package net.trilleo.blockhighlight

import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.model.BlockRule
import java.util.*

/**
 * Ready-made rules, offered on the presets screen and by `/hexa blocks preset`.
 *
 * Kept in code rather than a resource file: the list is short, every entry is a handful of block ids, and a
 * preset is only ever a starting point — adding one copies it into the player's own rules, where it can be
 * edited like any other.
 *
 * The block ids are what Hypixel's 1.8 blocks become on a modern client: Mithril's grey wool, cyan clay,
 * prismarine and light blue wool; Titanium's smooth diorite; a gemstone's stained glass and pane.
 */
object BlockPresets {

    /** One preset. [key] names it in the language file, as `hex.block_highlights.preset.<key>`. */
    class Preset(
        val key: String,
        val group: Group,
        val island: String,
        val color: String,
        val blocks: List<String>,
    ) {
        val title: Component get() = Component.translatable("hex.block_highlights.preset.$key")

        /** A fresh rule copied from this preset, named in the player's language. */
        fun toRule(): BlockRule = BlockRule().apply {
            id = UUID.randomUUID().toString()
            name = BlockHighlightConfig.uniqueName(title.string)
            blocks = this@Preset.blocks.toMutableList()
            island = this@Preset.island
            color = this@Preset.color
        }
    }

    enum class Group { MINING, GEMSTONES, VANILLA }

    private const val DWARVEN = "dwarven mines"
    private const val HOLLOWS = "crystal hollows"

    private fun gemstone(key: String, glass: String, color: String) = Preset(
        key,
        Group.GEMSTONES,
        HOLLOWS,
        color,
        listOf("minecraft:${glass}_stained_glass", "minecraft:${glass}_stained_glass_pane"),
    )

    private fun ore(key: String, color: String, vararg ids: String) =
        Preset(key, Group.VANILLA, "", color, ids.map { "minecraft:$it" })

    val all: List<Preset> = listOf(
        Preset(
            "mithril",
            Group.MINING,
            DWARVEN,
            "#2DD4BF",
            listOf(
                "minecraft:gray_wool",
                "minecraft:cyan_terracotta",
                "minecraft:prismarine",
                "minecraft:prismarine_bricks",
                "minecraft:dark_prismarine",
                "minecraft:light_blue_wool",
            ),
        ),
        Preset("titanium", Group.MINING, DWARVEN, "#FFFFFF", listOf("minecraft:polished_diorite")),
        Preset("glacite", Group.MINING, DWARVEN, "#A5D8FF", listOf("minecraft:packed_ice")),
        Preset(
            "umber",
            Group.MINING,
            DWARVEN,
            "#B5651D",
            listOf("minecraft:terracotta", "minecraft:brown_terracotta", "minecraft:smooth_red_sandstone"),
        ),
        Preset("tungsten", Group.MINING, DWARVEN, "#9CA3AF", listOf("minecraft:clay", "minecraft:cobblestone")),
        Preset("treasure_chests", Group.MINING, HOLLOWS, "#FFAA00", listOf("minecraft:chest")),

        gemstone("ruby", "red", "#FF5555"),
        gemstone("amber", "orange", "#FFAA00"),
        gemstone("sapphire", "light_blue", "#55CCFF"),
        gemstone("jade", "lime", "#55FF55"),
        gemstone("amethyst", "purple", "#AA55FF"),
        gemstone("topaz", "yellow", "#FFFF55"),
        gemstone("jasper", "magenta", "#FF55FF"),
        gemstone("opal", "white", "#FFFFFF"),
        gemstone("onyx", "black", "#555555"),
        gemstone("aquamarine", "blue", "#5555FF"),
        gemstone("citrine", "brown", "#C08040"),
        gemstone("peridot", "green", "#00AA00"),

        ore("diamond", "#55FFFF", "diamond_ore", "deepslate_diamond_ore", "diamond_block"),
        ore("emerald", "#55FF55", "emerald_ore", "deepslate_emerald_ore", "emerald_block"),
        ore("gold", "#FFAA00", "gold_ore", "deepslate_gold_ore", "nether_gold_ore", "gold_block"),
        ore("iron", "#D8AF93", "iron_ore", "deepslate_iron_ore", "iron_block"),
        ore("lapis", "#5555FF", "lapis_ore", "deepslate_lapis_ore", "lapis_block"),
        ore("redstone", "#FF5555", "redstone_ore", "deepslate_redstone_ore", "redstone_block"),
        ore("coal", "#555555", "coal_ore", "deepslate_coal_ore", "coal_block"),
        ore("ancient_debris", "#AA5533", "ancient_debris"),
    )

    /** The preset with this key, or null. */
    fun byKey(key: String): Preset? = all.firstOrNull { it.key == key }
}
