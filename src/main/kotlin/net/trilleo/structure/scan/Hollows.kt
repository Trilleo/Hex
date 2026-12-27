package net.trilleo.structure.scan

/** The parts of the Crystal Hollows, as Hypixel names them. */
enum class Zone(val id: String) {
    JUNGLE("jungle"),
    MITHRIL_DEPOSITS("mithril_deposits"),
    GOBLIN_HOLDOUT("goblin_holdout"),
    PRECURSOR_REMNANTS("precursor_remnants"),
    MAGMA_FIELDS("magma_fields"),
    CRYSTAL_NUCLEUS("crystal_nucleus"),
}

/**
 * How the Crystal Hollows are laid out: a square, cut into four quarters above the Magma Fields, with the Nucleus in the
 * middle. This is the same in every lobby. What is inside the quarters is not, which is what the rest of this package is for.
 */
object Hollows {
    const val ISLAND = "crystal hollows"

    const val MIN = 202
    const val MAX = 823

    /** The first block of the eastern and southern quarters. */
    const val MIDDLE = 513

    /** The top of the Magma Fields. */
    const val MAGMA_TOP = 64

    private const val NUCLEUS_MIN = 449
    private const val NUCLEUS_MAX = 576

    /** Structures near an edge reach over it. */
    private const val OVERLAP = 64

    const val MIN_CHUNK = MIN shr 4
    const val MAX_CHUNK = MAX shr 4

    /** Chunks along one side. */
    const val CHUNKS = MAX_CHUNK - MIN_CHUNK + 1

    fun inNucleus(x: Int, y: Int, z: Int): Boolean =
        y >= MAGMA_TOP - 2 && x in NUCLEUS_MIN..NUCLEUS_MAX && z in NUCLEUS_MIN..NUCLEUS_MAX

    fun zoneAt(x: Int, y: Int, z: Int): Zone = when {
        y < MAGMA_TOP -> Zone.MAGMA_FIELDS
        inNucleus(x, y, z) -> Zone.CRYSTAL_NUCLEUS
        else -> quarterAt(x, z)
    }

    /** The quarter at x, z, whatever is above or below it. */
    fun quarterAt(x: Int, z: Int): Zone = when {
        z < MIDDLE -> if (x < MIDDLE) Zone.JUNGLE else Zone.MITHRIL_DEPOSITS
        else -> if (x < MIDDLE) Zone.GOBLIN_HOLDOUT else Zone.PRECURSOR_REMNANTS
    }

    /** Whether something that belongs in [zone] could have a block here, with room for structures on the edge. */
    fun near(zone: Zone, x: Int, y: Int, z: Int): Boolean {
        val west = x < MIDDLE + OVERLAP
        val east = x >= MIDDLE - OVERLAP
        val north = z < MIDDLE + OVERLAP
        val south = z >= MIDDLE - OVERLAP
        return when (zone) {
            Zone.JUNGLE -> west && north
            Zone.MITHRIL_DEPOSITS -> east && north
            Zone.GOBLIN_HOLDOUT -> west && south
            Zone.PRECURSOR_REMNANTS -> east && south
            Zone.MAGMA_FIELDS -> y < MAGMA_TOP + 16
            Zone.CRYSTAL_NUCLEUS -> inNucleus(x, y, z)
        }
    }

    /** Where a chunk column is in a [CHUNKS]×[CHUNKS] grid, or -1 when it is outside the Hollows. */
    fun columnIndex(chunkX: Int, chunkZ: Int): Int =
        if (chunkX !in MIN_CHUNK..MAX_CHUNK || chunkZ !in MIN_CHUNK..MAX_CHUNK) -1
        else (chunkZ - MIN_CHUNK) * CHUNKS + (chunkX - MIN_CHUNK)
}
