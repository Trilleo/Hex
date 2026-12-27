package net.trilleo.structure.scan

import net.trilleo.worldcache.BlockGrid
import kotlin.math.abs

/**
 * Turns the blocks around the player into a [Template], so that the same structure is recognised in the next lobby.
 *
 * The structure itself is not known to be separate from the ground, so what is taken is a sample: blocks of every class that
 * is not part of the ground around here, the rarest classes first, and of each the ones nearest to the player. Which way
 * round the structure stands may differ between lobbies, so it is looked for in all four directions.
 */
object Teaching {

    sealed interface Sample {
        class Good(val cells: List<Cell>) : Sample

        /** There is not enough here to tell the place from any other. */
        class TooPlain(val blocks: Int, val types: Int) : Sample
    }

    /** @param ground the classes that are everywhere around here. See [ScanResult.terrain]. */
    fun sample(grid: BlockGrid, at: Spot, ground: Set<Int>): Sample {
        val byType = HashMap<Int, MutableList<Cell>>()
        for (dy in -HEIGHT..HEIGHT) for (dx in -RADIUS..RADIUS) for (dz in -RADIUS..RADIUS) {
            val type = grid.classAt(at.x + dx, at.y + dy, at.z + dz)
            if (type <= Palette.PLAIN || type == Palette.LAVA || type in ground) continue
            byType.getOrPut(type) { ArrayList() } += Cell(dx, dy, dz, type)
        }
        val types = byType.values.sortedWith(
            compareBy({ !Palette.isBuilt(it[0].type) }, { Palette.isOrdinary(it[0].type) }, { it.size }, { it[0].type }),
        )
        val cells = types
            .flatMap { same -> same.sortedBy { abs(it.dx) + abs(it.dy) + abs(it.dz) }.take(MOST_OF_A_TYPE) }
            .take(MOST_CELLS)
        val kinds = cells.distinctBy { it.type }.size
        return if (cells.size < LEAST_CELLS || kinds < LEAST_TYPES) Sample.TooPlain(cells.size, kinds) else Sample.Good(cells)
    }

    /** The templates [cells] are looked for with, one for each way it can stand. */
    fun templates(subject: Subject, cells: List<Cell>): List<Template> {
        if (cells.isEmpty()) return emptyList()
        // Looked for by several blocks, so that one of them missing does not hide the whole structure.
        val rarest = cells.groupBy { it.type }.values
            .sortedWith(compareBy({ Palette.isOrdinary(it[0].type) }, { it.size }))
            .take(ANCHORS)
            .map { it[0] }
        val order = cells.indices.sortedByDescending { cells[it] in rarest }
        val misses = (cells.size * MISSING).toInt()

        var turned = cells
        return List(4) {
            val now = turned
            turned = now.map { Cell(-it.dz, it.dy, it.dx, it.type) }
            Template(subject, order.map { now[it] }, rarest.map { now[cells.indexOf(it)] }, Spot(0, 0, 0), zone = null, misses)
        }
    }

    /** How a sample is written into the settings: `-3 1 12 jungle_planks`. */
    fun encode(cells: List<Cell>): List<String> =
        cells.map { "${it.dx} ${it.dy} ${it.dz} ${requireNotNull(Palette.entry(it.type)).name}" }

    /** Reads [encode]d cells back. Anything that cannot be read, or that a later version no longer knows, is left out. */
    fun decode(lines: List<String>): List<Cell> = lines.mapNotNull { line ->
        val parts = line.split(' ')
        if (parts.size != 4) return@mapNotNull null
        val dx = parts[0].toIntOrNull()?.takeIf { abs(it) <= RADIUS } ?: return@mapNotNull null
        val dy = parts[1].toIntOrNull()?.takeIf { abs(it) <= HEIGHT } ?: return@mapNotNull null
        val dz = parts[2].toIntOrNull()?.takeIf { abs(it) <= RADIUS } ?: return@mapNotNull null
        val type = Palette.named(parts[3])?.takeIf { it > Palette.PLAIN } ?: return@mapNotNull null
        Cell(dx, dy, dz, type)
    }

    /** How far around the player is looked, sideways and up and down. */
    const val RADIUS = 12
    const val HEIGHT = 10

    const val LEAST_CELLS = 12
    const val LEAST_TYPES = 3
    const val MOST_CELLS = 64
    private const val MOST_OF_A_TYPE = 8
    private const val ANCHORS = 3

    /** The share of blocks that may be missing or different: some have always been mined, or not been seen yet. */
    private const val MISSING = 0.15
}
