package net.trilleo.structure.scan

/** The map of the Hollows as numbers: which parts have been explored, and how much of each. */
object HollowsMap {

    /** A rectangle of explored chunks within one quarter, by column and row from the north-western corner. Ends exclusive. */
    data class Area(val quarter: Zone, val left: Int, val top: Int, val right: Int, val bottom: Int)

    /** The first column, or row, of the eastern and southern quarters. */
    const val MIDDLE = (Hollows.MIDDLE - 1) / 16 - Hollows.MIN_CHUNK

    /** What to draw for [explored], in as few rectangles as is easily done. See [ScanResult.explored]. */
    fun areas(explored: BooleanArray): List<Area> {
        val size = Hollows.CHUNKS
        if (explored.size != size * size) return emptyList()
        val done = ArrayList<Area>()
        // Runs of the row above, which this row's runs lengthen when they are just as wide.
        var open = emptyList<Area>()
        for (row in 0 until size) {
            val runs = ArrayList<Area>()
            var column = 0
            while (column < size) {
                if (!explored[row * size + column]) {
                    column++
                    continue
                }
                val left = column
                val end = if (left < MIDDLE) MIDDLE else size
                while (column < end && explored[row * size + column]) column++
                val above = open.firstOrNull { it.left == left && it.right == column && it.quarter == quarter(left, row) }
                runs += above?.copy(bottom = row + 1) ?: Area(quarter(left, row), left, row, column, row + 1)
            }
            open.filterTo(done) { old -> runs.none { it.left == old.left && it.top == old.top } }
            open = runs
        }
        return done + open
    }

    /** How much of [zone] has been explored, from 0 to 1. Null, or a zone that is not a quarter, stands for all of them. */
    fun share(explored: BooleanArray, zone: Zone?): Double {
        val size = Hollows.CHUNKS
        if (explored.size != size * size) return 0.0
        val quarters = zone != null && zone != Zone.MAGMA_FIELDS && zone != Zone.CRYSTAL_NUCLEUS
        var all = 0
        var seen = 0
        for (row in 0 until size) for (column in 0 until size) {
            if (quarters && quarter(column, row) != zone) continue
            all++
            if (explored[row * size + column]) seen++
        }
        return seen.toDouble() / all
    }

    /** Where a block is on the map, from 0 at the western or northern edge to 1 at the opposite one. */
    fun fraction(block: Double): Double = (block - Hollows.MIN_CHUNK * 16) / (Hollows.CHUNKS * 16)

    private fun quarter(column: Int, row: Int): Zone =
        Hollows.quarterAt((column + Hollows.MIN_CHUNK) * 16 + 8, (row + Hollows.MIN_CHUNK) * 16 + 8)
}
