package net.trilleo.structure.scan

import net.trilleo.worldcache.BlockGrid

/** One block of a [Template]: what class it has to be, relative to the template's origin. */
data class Cell(val dx: Int, val dy: Int, val dz: Int, val type: Int)

/**
 * An arrangement of blocks that gives a structure away.
 *
 * Looked for by its [anchors]: whenever the scan comes across a block of an anchor's class, the template is laid over the
 * world so that the two line up, and the rest of its blocks are compared.
 *
 * @property mark the spot to show the player, relative to the origin.
 * @property zone where it is worth looking, or null for everywhere.
 * @property misses how many blocks may differ. None for a signature that was picked to be exact; some for one taught from
 *   what happened to be around the player, where another miner may have been at work.
 */
class Template(
    val subject: Subject,
    val cells: List<Cell>,
    val anchors: List<Cell>,
    val mark: Spot,
    val zone: Zone?,
    val misses: Int = 0,
) {
    /** How many sections up and to the side of its origin's a template can reach, for knowing what to look at again. */
    val height: Int = cells.maxOf { it.dy } - cells.minOf { it.dy }
    val width: Int = cells.maxOf { maxOf(kotlin.math.abs(it.dx), kotlin.math.abs(it.dz)) }

    /** Whether it is there with its origin at x, y, z. */
    fun matches(grid: BlockGrid, x: Int, y: Int, z: Int): Boolean {
        var left = misses
        for (cell in cells) {
            if (grid.classAt(x + cell.dx, y + cell.dy, z + cell.dz) != cell.type && --left < 0) return false
        }
        return true
    }
}

/**
 * The signatures Hex ships with: for each structure, a column of blocks that only it has.
 *
 * Which columns to look for is what the players' scanners have settled on over the years; these follow the ones in Stray
 * (CC0) and Odin's world scanner before it. Blocks that say little, or that versions of the game disagree about, are left
 * open here, and the classes in [Palette] are broader than single blocks.
 *
 * Hypixel can rebuild a structure at any time and a signature then stops matching. That is why none of them is the only
 * way to find anything: [NameTags] knows a structure by who lives in it, and the player can teach Hex a new one.
 */
object Signatures {

    val all: List<Template> = listOf(
        column(StructureKind.KEY_GUARDIAN, Spot(0, 0, 0), "jungle_stairs", "jungle_planks", "glowstone"),
        column(StructureKind.KEY_GUARDIAN, Spot(0, 0, 0), "plain", "polished_granite", "jungle_slab"),
        column(
            StructureKind.CORLEONE, Spot(23, 11, 17),
            "stone_bricks*4", "?*20", "stone_bricks*2", "fire", "stone_bricks",
        ),
        column(
            StructureKind.CORLEONE, Spot(-18, -1, 29),
            "smooth_stone_slab", "polished_andesite", "stone_bricks", "polished_granite",
        ),
        column(StructureKind.ODAWA, Spot(0, 0, 0), "jungle_log", "spruce_stairs*2", "jungle_log"),
        column(StructureKind.XALX, Spot(-2, 1, -2), "plain", "coal_block", "fire", "nether_quartz_ore"),
        column(StructureKind.THREE_BEARS, Spot(0, 0, 0), "netherrack", "fire", "iron_bars"),
        column(StructureKind.KING_YOLKAR, Spot(1, -1, 2), "red_wool", "dark_oak_stairs*3"),
        column(StructureKind.DRAGONS_LAIR, Spot(0, -3, 5), "plain", "red_terracotta*3", "head", "red_wool"),
        column(
            StructureKind.JUNGLE_TEMPLE, Spot(-45, 47, -18),
            "plain*5", "clay*3", "oak_leaves*2", "lime_terracotta*2", "green_terracotta",
        ),
        column(
            StructureKind.MINES_OF_DIVAN, Spot(0, 5, 0),
            "quartz_pillar", "quartz_stairs", "stone_brick_stairs", "chiseled_stone_bricks",
        ),
        column(StructureKind.GOBLIN_QUEENS_DEN, Spot(0, 5, 0), "plain", "acacia_log*4", "cauldron"),
        column(
            StructureKind.LOST_PRECURSOR_CITY, Spot(24, 0, -17),
            "stone_bricks", "cobblestone*4", "cobblestone_stairs", "polished_andesite*2", "dark_oak_stairs",
        ),
        column(StructureKind.KHAZAD_DUM, Spot(0, 1, 0), "lava", "barrier*10"),
    )

    /** [steps] from the bottom up. `name*n` stands for n of them, and `?` for anything. */
    internal fun column(kind: StructureKind, mark: Spot, vararg steps: String): Template {
        val cells = ArrayList<Cell>()
        var y = 0
        for (step in steps) {
            val name = step.substringBefore('*')
            val times = step.substringAfter('*', "1").toInt()
            if (name != "?") {
                val type = requireNotNull(Palette.named(name)) { "no block class called $name" }
                repeat(times) { cells += Cell(0, y + it, 0, type) }
            }
            y += times
        }
        val anchor = cells.firstOrNull { !Palette.isOrdinary(it.type) } ?: cells.first { it.type != Palette.PLAIN }
        return Template(Subject.Known(kind), cells, listOf(anchor), mark, kind.zone)
    }
}
