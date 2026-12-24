package net.trilleo.puzzle.water

/**
 * One of the seven levers in the Water Board room, at its position relative to the room's corner.
 *
 * The first six each move every block of one material in or out of the board; [WATER] opens and shuts the tap.
 * The declaration order is stored in the bundled plans and in lever masks, so it must not change.
 */
enum class WaterLever(val x: Int, val y: Int, val z: Int, val symbol: Char) {
    COAL(20, 61, 10, 'C'),
    GOLD(20, 61, 15, 'G'),
    QUARTZ(20, 61, 20, 'Q'),
    DIAMOND(10, 61, 20, 'D'),
    EMERALD(10, 61, 15, 'E'),
    TERRACOTTA(10, 61, 10, 'T'),
    WATER(15, 60, 5, 'W');

    /** This lever's bit in a lever mask. */
    val bit: Int get() = 1 shl ordinal

    companion object {
        /** The six levers that move blocks, without [WATER]. */
        val BLOCKS: List<WaterLever> = entries.filter { it != WATER }

        fun bySymbol(symbol: Char): WaterLever? = entries.firstOrNull { it.symbol == symbol }
    }
}

/**
 * One of the five coloured doors, and the outlet at the bottom of the board that toggles it.
 *
 * @property outletX the column whose bottom cell the water has to reach.
 * @property z how far into the room the door stands, always on the centre line.
 */
enum class WaterDoor(val outletX: Int, val z: Int) {
    PURPLE(24, 19),
    ORANGE(20, 18),
    BLUE(15, 17),
    GREEN(10, 16),
    RED(6, 15);

    /** This door's bit in a door mask. */
    val bit: Int get() = 1 shl ordinal

    companion object {
        /** Every door shut. */
        const val ALL = 0b11111
    }
}

/**
 * The walls of one Water Board, as a flat grid seen from the front: which cells are channel, and which hold a block
 * that a lever moves in and out.
 *
 * The board is one block thick, so the whole puzzle happens in this plane. Cells are numbered along x and then up
 * y; [cell], [xOf] and [yOf] convert. Everything outside the channels is solid.
 *
 * @property open channel cells, not counting the ones a lever can fill.
 * @property slotCell the cells a lever fills and empties.
 * @property slotLever which lever moves the block in each of [slotCell], as a [WaterLever] ordinal.
 * @property slotOut whether each block stands in the board while its lever is untouched.
 */
class WaterLayout(
    val open: BooleanArray,
    val slotCell: IntArray,
    val slotLever: IntArray,
    val slotOut: BooleanArray,
) {
    /** Levers that move at least one block here. Coal and terracotta do nothing at all on one of the boards. */
    val usedLevers: Int = slotLever.fold(0) { mask, lever -> mask or (1 shl lever) }

    /** Whether slot [k]'s block stands in the board once the levers in [mask] have been flipped. */
    fun isOut(k: Int, mask: Int): Boolean = slotOut[k] xor (mask and (1 shl slotLever[k]) != 0)

    /** Whether [other] has the same walls and the same movable blocks, whatever its levers were set to. */
    fun sameBoard(other: WaterLayout): Boolean =
        open.contentEquals(other.open) &&
                slotCell.contentEquals(other.slotCell) &&
                slotLever.contentEquals(other.slotLever)

    /**
     * Which levers have to be flipped to turn this layout's blocks into [other]'s, or null when no set of levers
     * does — two blocks of one material always move together, so a mix means a half-finished read.
     */
    fun maskTo(other: WaterLayout): Int? {
        if (!sameBoard(other)) return null
        var mask = 0
        for (k in slotCell.indices) if (slotOut[k] != other.slotOut[k]) mask = mask or (1 shl slotLever[k])
        return mask.takeIf { m -> slotCell.indices.all { isOut(it, m) == other.slotOut[it] } }
    }

    companion object {
        /** The board with a border of solid cells around it, so a neighbour lookup never leaves the grid. */
        const val MIN_X = 4
        const val MAX_X = 26
        const val MIN_Y = 56
        const val MAX_Y = 83
        const val WIDTH = MAX_X - MIN_X + 1
        const val SIZE = WIDTH * (MAX_Y - MIN_Y + 1)

        /** The part of the grid the room actually fills with a board. */
        const val BOARD_MIN_X = 6
        const val BOARD_MAX_X = 24
        const val BOARD_MIN_Y = 58
        const val BOARD_MAX_Y = 82

        /** Where the water comes in: the cell the tap's plug sits in, at the top of the shaft. */
        const val SOURCE_X = 15
        const val SOURCE_Y = 82

        /** Above this the board is only the shaft; the cells beside it are decoration that is always wet. */
        const val SHAFT_MIN_Y = 79

        fun cell(x: Int, y: Int): Int = (y - MIN_Y) * WIDTH + (x - MIN_X)
        fun xOf(cell: Int): Int = cell % WIDTH + MIN_X
        fun yOf(cell: Int): Int = cell / WIDTH + MIN_Y

        val SOURCE: Int = cell(SOURCE_X, SOURCE_Y)
        val OUTLETS: IntArray = IntArray(WaterDoor.entries.size) { cell(WaterDoor.entries[it].outletX, BOARD_MIN_Y) }

        /**
         * Reads a board drawn as text, top row first: `.` for channel, `#` for wall, and a lever's symbol for a
         * block it moves — upper case while the block stands in the board, lower case while it is drawn back.
         */
        fun parse(rows: List<String>): WaterLayout {
            require(rows.size == BOARD_MAX_Y - BOARD_MIN_Y + 1) { "a board has ${BOARD_MAX_Y - BOARD_MIN_Y + 1} rows" }
            return build { x, y ->
                val symbol = rows[BOARD_MAX_Y - y][x - BOARD_MIN_X]
                val lever = WaterLever.bySymbol(symbol.uppercaseChar())
                when {
                    lever != null -> if (symbol.isUpperCase()) Cell.Out(lever) else Cell.In(lever)
                    symbol == '.' -> Cell.Open
                    else -> Cell.Wall
                }
            }
        }

        /** Builds a layout by asking [read] about every board cell. The shaft and the tap are filled in here. */
        fun build(read: (x: Int, y: Int) -> Cell): WaterLayout {
            val open = BooleanArray(SIZE)
            val cells = ArrayList<Int>()
            val levers = ArrayList<Int>()
            val out = ArrayList<Boolean>()
            for (y in BOARD_MIN_Y until SOURCE_Y) {
                for (x in BOARD_MIN_X..BOARD_MAX_X) {
                    if (y >= SHAFT_MIN_Y && x != SOURCE_X) continue
                    val c = cell(x, y)
                    when (val what = read(x, y)) {
                        Cell.Open -> open[c] = true
                        Cell.Wall -> Unit
                        is Cell.Out -> {
                            cells += c; levers += what.lever.ordinal; out += true
                        }

                        is Cell.In -> {
                            cells += c; levers += what.lever.ordinal; out += false
                        }
                    }
                }
            }
            return WaterLayout(open, cells.toIntArray(), levers.toIntArray(), out.toBooleanArray())
        }
    }

    /** What stands in one cell of the board, for [build]. */
    sealed interface Cell {
        data object Open : Cell
        data object Wall : Cell

        /** A movable block that is currently in the board. */
        data class Out(val lever: WaterLever) : Cell

        /** A movable block that is currently drawn back, leaving channel. */
        data class In(val lever: WaterLever) : Cell
    }
}
