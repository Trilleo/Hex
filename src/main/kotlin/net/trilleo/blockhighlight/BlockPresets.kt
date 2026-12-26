package net.trilleo.blockhighlight

import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.repo.LiveMaterial
import net.trilleo.repo.SkyblockRepo
import net.trilleo.skyblock.IslandList
import java.util.*

/**
 * Ready-made rules, offered on the presets screen and by `/hexa blocks preset`.
 *
 * Brought up to date from the live repositories, which list every material that can be mined with its blocks and its
 * islands: see [merge]. What is written here is what there is without them, and what colour each one gets.
 *
 * A preset is only ever a starting point. Adding one copies it into the player's own rules, where it can be edited like
 * any other, so a later change upstream never touches a rule somebody already has.
 *
 * The block ids are what Hypixel's 1.8 blocks become on a modern client: Mithril's grey wool, cyan clay,
 * prismarine and light blue wool; Titanium's smooth diorite; a gemstone's stained glass and pane.
 */
object BlockPresets {

    /**
     * One preset. [key] names it in the language file, as `hex.block_highlights.preset.<key>`.
     *
     * @property name its English name, for a material newer than the language files.
     * @property island where it applies, as an [net.trilleo.skyblock.IslandList].
     */
    class Preset(
        val key: String,
        val group: Group,
        val island: String,
        val color: String,
        val blocks: List<String>,
        private val name: String = key,
    ) {
        val title: Component get() = Component.translatableWithFallback("hex.block_highlights.preset.$key", name)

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

    private const val HOLLOWS = "crystal hollows"

    /** The Dwarven Mines with their Glacite Tunnels, and the mineshafts found there. */
    private const val GLACITE = "dwarven mines, mineshaft"

    private fun gemstone(key: String, glass: String, color: String, island: String = "$HOLLOWS, $GLACITE") = Preset(
        key,
        Group.GEMSTONES,
        island,
        color,
        listOf("minecraft:${glass}_stained_glass", "minecraft:${glass}_stained_glass_pane"),
    )

    private fun ore(key: String, color: String, vararg ids: String) =
        Preset(key, Group.VANILLA, "", color, ids.map { "minecraft:$it" })

    /** The presets as this build knows them. */
    val bundled: List<Preset> = listOf(
        Preset(
            "mithril",
            Group.MINING,
            GLACITE,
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
        Preset("titanium", Group.MINING, GLACITE, "#FFFFFF", listOf("minecraft:polished_diorite")),
        Preset("glacite", Group.MINING, GLACITE, "#A5D8FF", listOf("minecraft:packed_ice")),
        Preset(
            "umber",
            Group.MINING,
            GLACITE,
            "#B5651D",
            listOf("minecraft:terracotta", "minecraft:brown_terracotta", "minecraft:smooth_red_sandstone"),
        ),
        Preset("tungsten", Group.MINING, GLACITE, "#9CA3AF", listOf("minecraft:clay", "minecraft:cobblestone")),
        Preset("treasure_chests", Group.MINING, HOLLOWS, "#FFAA00", listOf("minecraft:chest")),

        gemstone("ruby", "red", "#FF5555"),
        gemstone("amber", "orange", "#FFAA00"),
        gemstone("sapphire", "light_blue", "#55CCFF"),
        gemstone("jade", "lime", "#55FF55"),
        gemstone("amethyst", "purple", "#AA55FF"),
        gemstone("topaz", "yellow", "#FFFF55"),
        gemstone("jasper", "magenta", "#FF55FF", "$HOLLOWS, mineshaft"),
        gemstone("opal", "white", "#FFFFFF", "crimson isle, mineshaft"),
        gemstone("onyx", "black", "#555555", GLACITE),
        gemstone("aquamarine", "blue", "#5555FF", GLACITE),
        gemstone("citrine", "brown", "#C08040", GLACITE),
        gemstone("peridot", "green", "#00AA00", GLACITE),

        ore("diamond", "#55FFFF", "diamond_ore", "deepslate_diamond_ore", "diamond_block"),
        ore("emerald", "#55FF55", "emerald_ore", "deepslate_emerald_ore", "emerald_block"),
        ore("gold", "#FFAA00", "gold_ore", "deepslate_gold_ore", "nether_gold_ore", "gold_block"),
        ore("iron", "#D8AF93", "iron_ore", "deepslate_iron_ore", "iron_block"),
        ore("lapis", "#5555FF", "lapis_ore", "deepslate_lapis_ore", "lapis_block"),
        ore("redstone", "#FF5555", "redstone_ore", "deepslate_redstone_ore", "redstone_block"),
        ore("coal", "#555555", "coal_ore", "deepslate_coal_ore", "coal_block"),
        ore("ancient_debris", "#AA5533", "ancient_debris"),
    )

    /** Colours for materials that are only in the live repositories. One not listed gets the tab's default. */
    private val colors = mapOf(
        "ender_node" to "#CC66FF",
        "hardstone" to "#9CA3AF",
        "sulphur" to "#FFE066",
        "pure_coal" to "#555555",
        "pure_diamond" to "#55FFFF",
        "pure_emerald" to "#55FF55",
        "pure_gold" to "#FFAA00",
        "pure_iron" to "#D8AF93",
        "pure_lapis" to "#5555FF",
        "pure_quartz" to "#F5EFE6",
        "pure_redstone" to "#FF5555",
    )

    private var merged: Pair<List<LiveMaterial>, List<Preset>> = emptyList<LiveMaterial>() to bundled

    /** Every preset there is, with what the live repositories have to say. */
    val all: List<Preset>
        get() {
            val materials = SkyblockRepo.data.materials
            if (materials !== merged.first) merged = materials to merge(materials)
            return merged.second
        }

    /**
     * [bundled] with the blocks and islands of [materials], and then the ones that are new.
     *
     * The live entry replaces what is written here rather than adding to it, since what it gets right is mostly where a
     * material is *not*: the newer gemstones are in the Dwarven Mines and nowhere near the Crystal Hollows.
     */
    fun merge(materials: List<LiveMaterial>): List<Preset> {
        val live = materials.associateBy { it.key }
        val known = bundled.mapTo(HashSet()) { it.key }
        fun LiveMaterial.where() = IslandList.normalize(islands.joinToString(","))
        return bundled.map { preset ->
            val material = live[preset.key] ?: return@map preset
            Preset(preset.key, preset.group, material.where(), preset.color, material.blocks, material.name)
        } + materials.filter { it.key !in known }.map { material ->
            val group = if (material.group == LiveMaterial.Group.GEMSTONES) Group.GEMSTONES else Group.MINING
            Preset(material.key, group, material.where(), colors[material.key].orEmpty(), material.blocks, material.name)
        }
    }

    /** The preset with this key, or null. */
    fun byKey(key: String): Preset? = all.firstOrNull { it.key == key }
}
