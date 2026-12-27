package net.trilleo.structure.scan

import net.trilleo.worldcache.BlockGrid

/**
 * The blocks a structure can be told by, and the class each one is recorded as.
 *
 * Everything the ground is made of — stone, dirt, ores, gemstones, water, air — is one class, [PLAIN]. That is what keeps
 * recording the whole height of the Hollows cheap: a section without anything built in it is a single byte. Some of the
 * ground would be decoration anywhere else: Mithril is grey and light blue wool, cyan terracotta and prismarine, and
 * Titanium is polished diorite. Those are left out below on purpose.
 *
 * Blocks are folded where the difference is not worth relying on. A log and the same wood with bark all round are one
 * class, and so are all kinds of head, because what Hypixel's 1.8 blocks become differs between versions of the game.
 *
 * Works on block ids rather than on blocks, so it is unit tested without a running game.
 */
object Palette {
    const val UNKNOWN = BlockGrid.UNKNOWN
    const val PLAIN = 1

    /**
     * @property name how a taught structure is stored. Never change one: it would orphan what players have taught.
     * @property built whether a person would have placed it. Logs, leaves and clay are part of the ground in places.
     * @property ids the blocks it stands for, without the namespace.
     */
    class Entry(val name: String, val built: Boolean, val ids: List<String>)

    private val woods = listOf("oak", "spruce", "birch", "jungle", "acacia", "dark_oak")
    private val colours = listOf(
        "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
        "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black",
    )

    val entries: List<Entry> = buildList {
        fun built(name: String, vararg more: String) = add(Entry(name, true, listOf(name) + more))
        fun natural(name: String, vararg more: String) = add(Entry(name, false, listOf(name) + more))

        for (wood in woods) {
            natural("${wood}_log", "${wood}_wood", "stripped_${wood}_log", "stripped_${wood}_wood")
            built("${wood}_planks")
            built("${wood}_stairs")
            // A wooden slab from before 1.3 is still a block of its own, and looks like oak.
            if (wood == "oak") built("oak_slab", "petrified_oak_slab") else built("${wood}_slab")
            built("${wood}_fence", "${wood}_fence_gate")
        }
        for (colour in colours) {
            if (colour != "gray" && colour != "light_blue") built("${colour}_wool")
            if (colour != "cyan") built("${colour}_terracotta")
        }
        built("terracotta")
        add(Entry("carpet", true, colours.map { "${it}_carpet" }))
        add(Entry("banner", true, colours.flatMap { listOf("${it}_banner", "${it}_wall_banner") }))
        add(Entry("bed", true, colours.map { "${it}_bed" }.sortedBy { it != "red_bed" }))

        built("cobblestone", "mossy_cobblestone")
        built("cobblestone_stairs")
        built("cobblestone_slab")
        built("cobblestone_wall", "mossy_cobblestone_wall")
        built("stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks")
        built("chiseled_stone_bricks")
        built("stone_brick_stairs")
        built("stone_brick_slab")
        built("smooth_stone_slab", "stone_slab", "smooth_stone")
        built("bricks")
        built("brick_stairs")
        built("brick_slab")
        built("sandstone", "chiseled_sandstone", "cut_sandstone", "smooth_sandstone")
        built("sandstone_stairs")
        built("sandstone_slab")
        built("red_sandstone", "chiseled_red_sandstone", "cut_red_sandstone", "smooth_red_sandstone")
        built("red_sandstone_stairs")
        built("red_sandstone_slab")
        built("quartz_block", "chiseled_quartz_block", "smooth_quartz")
        built("quartz_pillar")
        built("quartz_stairs")
        built("quartz_slab")
        built("nether_bricks")
        built("nether_brick_stairs")
        built("nether_brick_slab")
        built("nether_brick_fence")
        built("polished_granite")
        built("polished_andesite")
        built("sea_lantern")
        built("soul_sand")
        built("obsidian")
        built("end_stone")
        built("cobweb")

        natural("oak_leaves")
        natural("clay")
        natural("netherrack")
        natural("nether_quartz_ore")
        natural("lava")
        natural("magenta_stained_glass", "magenta_stained_glass_pane")

        built("glass", "glass_pane")
        built("coal_block")
        built("iron_block")
        built("gold_block")
        built("diamond_block")
        built("emerald_block")
        built("lapis_block")
        built("redstone_block")
        built("glowstone")
        built("bookshelf")
        built("hay_block")
        built("sponge", "wet_sponge")
        built("slime_block")
        built("tnt")
        built("chest", "trapped_chest", "ender_chest")
        built("crafting_table")
        built("furnace")
        built("anvil", "chipped_anvil", "damaged_anvil")
        built("enchanting_table")
        built("brewing_stand")
        built("cauldron", "water_cauldron", "lava_cauldron")
        built("hopper")
        built("dispenser", "dropper")
        built("piston", "sticky_piston", "piston_head")
        built("note_block", "jukebox")
        built("redstone_lamp")
        built("beacon")
        built("end_portal_frame")
        built("iron_bars")
        built("ladder")
        built("rail", "powered_rail", "detector_rail", "activator_rail")
        built("torch", "wall_torch", "redstone_torch", "redstone_wall_torch")
        built("lever")
        built("flower_pot")
        built("cake")
        built("fire", "soul_fire")
        natural("barrier")
        add(Entry("door", true, listOf("oak_door", "iron_door") + woods.drop(1).map { "${it}_door" }))
        add(Entry("trapdoor", true, listOf("oak_trapdoor", "iron_trapdoor") + woods.drop(1).map { "${it}_trapdoor" }))
        add(Entry("sign", true, woods.flatMap { listOf("${it}_sign", "${it}_wall_sign") }))
        add(
            Entry(
                "head", true,
                listOf("player_head", "player_wall_head") +
                    listOf("skeleton", "wither_skeleton").flatMap { listOf("${it}_skull", "${it}_wall_skull") } +
                    listOf("zombie", "creeper", "dragon").flatMap { listOf("${it}_head", "${it}_wall_head") },
            ),
        )
    }

    private const val FIRST = PLAIN + 1

    init {
        check(entries.size + FIRST <= 255) { "more classes than fit in a byte" }
    }

    private val byName: Map<String, Int> = entries.withIndex().associate { (i, entry) -> entry.name to i + FIRST }
    private val byId: Map<String, Int> =
        entries.withIndex().flatMap { (i, entry) -> entry.ids.map { it to i + FIRST } }.toMap()

    /** One more than the highest class. */
    val size: Int = entries.size + FIRST

    /**
     * Changes whenever a class comes to mean something else, so that a saved lobby is never misread. Kept positive, as it
     * goes into a file header.
     */
    val version: Int = entries.joinToString(";") { "${it.name}=${it.ids}" }.hashCode() and Int.MAX_VALUE

    /** The class of the block with this id, given without its namespace. */
    fun classOf(id: String): Int = byId[id] ?: PLAIN

    /** The class named [name], or null when there is none. */
    fun named(name: String): Int? = if (name == "plain") PLAIN else byName[name]

    fun entry(c: Int): Entry? = entries.getOrNull(c - FIRST)

    fun isBuilt(c: Int): Boolean = entry(c)?.built == true

    val LAVA: Int = byName.getValue("lava")
    val JASPER: Int = byName.getValue("magenta_stained_glass")

    /** Found in large numbers in many builds, so a poor place to start looking for one in particular. */
    private val ordinary = listOf(
        "stone_bricks", "cobblestone", "clay", "lava", "netherrack", "polished_granite", "polished_andesite",
        "oak_leaves", "oak_log", "jungle_log", "red_terracotta", "smooth_stone_slab",
    ).mapTo(HashSet()) { byName.getValue(it) }

    fun isOrdinary(c: Int): Boolean = c <= PLAIN || c in ordinary
}
