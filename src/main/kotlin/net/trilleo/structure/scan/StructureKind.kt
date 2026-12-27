package net.trilleo.structure.scan

/**
 * Every structure Hex knows by name.
 *
 * @property id stored in the settings and part of the translation keys. Never change one.
 * @property zone the part of the Hollows it belongs to, or null when it can be anywhere.
 * @property most how many a lobby can have.
 * @property reach how far its blocks go from the spot that is marked. Two sightings closer than this are of the same one,
 *   and nothing within it is an unknown structure.
 * @property color what it is marked in until the player chooses otherwise.
 * @property area what the sidebar calls the place, lowercased, for the few that have a name there.
 */
enum class StructureKind(
    val id: String,
    val zone: Zone?,
    val most: Int,
    val reach: Int,
    val color: String,
    val area: String? = null,
) {
    KEY_GUARDIAN("key_guardian", Zone.JUNGLE, 2, 24, "#C08040"),
    CORLEONE("corleone", Zone.MITHRIL_DEPOSITS, 2, 40, "#FF5555"),
    ODAWA("odawa", Zone.JUNGLE, 1, 40, "#55FF55"),
    XALX("xalx", Zone.GOBLIN_HOLDOUT, 1, 24, "#B6FF00"),
    THREE_BEARS("three_bears", Zone.GOBLIN_HOLDOUT, 1, 24, "#FFC400"),
    KING_YOLKAR("king_yolkar", Zone.GOBLIN_HOLDOUT, 1, 40, "#FF8800"),
    DRAGONS_LAIR("dragons_lair", null, 1, 48, "#FFFF55", "dragon's lair"),
    FAIRY_GROTTO("fairy_grotto", null, 3, 48, "#FF7EB6", "fairy grotto"),
    WORM_FISHING("worm_fishing", Zone.PRECURSOR_REMNANTS, 12, 24, "#FF6B5A"),
    JUNGLE_TEMPLE("jungle_temple", Zone.JUNGLE, 1, 80, "#AA55FF", "jungle temple"),
    MINES_OF_DIVAN("mines_of_divan", Zone.MITHRIL_DEPOSITS, 1, 80, "#00C8B4", "mines of divan"),
    GOBLIN_QUEENS_DEN("goblin_queens_den", Zone.GOBLIN_HOLDOUT, 1, 64, "#FFAA00", "goblin queen's den"),
    LOST_PRECURSOR_CITY("lost_precursor_city", Zone.PRECURSOR_REMNANTS, 1, 80, "#55CCFF", "lost precursor city"),
    KHAZAD_DUM("khazad_dum", Zone.MAGMA_FIELDS, 1, 64, "#FFE066", "khazad-dûm"),
    ;

    /** How close counts as having been there: well inside, whatever the size. */
    val arrival: Int get() = (reach / 3).coerceIn(10, 24)

    companion object {
        private val byArea = entries.filter { it.area != null }.associateBy { it.area }

        fun byId(id: String): StructureKind? = entries.firstOrNull { it.id == id }

        fun byArea(area: String): StructureKind? = byArea[area]
    }
}

/** What a find is of. */
sealed interface Subject {
    data class Known(val kind: StructureKind) : Subject

    /** A structure the player taught Hex, by its id. */
    data class Taught(val id: String) : Subject

    /** Something built that matches nothing Hex knows. */
    data object Unknown : Subject

    /** See [StructureKind.reach]. */
    val reach: Int get() = (this as? Known)?.kind?.reach ?: OTHER_REACH

    /** How many of it a lobby can have. */
    val most: Int get() = (this as? Known)?.kind?.most ?: Int.MAX_VALUE

    val arrival: Int get() = (this as? Known)?.kind?.arrival ?: OTHER_ARRIVAL

    companion object {
        private const val OTHER_REACH = 28
        private const val OTHER_ARRIVAL = 10
    }
}

/** A block position. */
data class Spot(val x: Int, val y: Int, val z: Int) {
    fun distanceSq(other: Spot): Long {
        val dx = (x - other.x).toLong()
        val dy = (y - other.y).toLong()
        val dz = (z - other.z).toLong()
        return dx * dx + dy * dy + dz * dz
    }

    fun within(other: Spot, distance: Int): Boolean = distanceSq(other) <= distance.toLong() * distance
}
