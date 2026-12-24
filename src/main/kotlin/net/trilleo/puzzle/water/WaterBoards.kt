package net.trilleo.puzzle.water

/**
 * A fast way to open three doors with one pour: levers to set while the board is dry, then levers to flip at set
 * times after the water starts.
 *
 * @property before levers to flip away from the board's rest state before opening the tap, as [WaterLever] bits.
 * @property levers the timed flips in order, as [WaterLever] ordinals.
 * @property times when each of them has to take effect, in ticks after the tap's plug leaves the board.
 */
class WaterPlan(val before: Int, val levers: IntArray, val times: IntArray) {
    companion object {
        /** Reads `"CQ T@14 E@24"`: coal and quartz first, then terracotta at 14 ticks and emerald at 24. */
        fun parse(text: String): WaterPlan {
            val parts = text.split(' ')
            val before = if (parts[0] == "-") 0 else parts[0].fold(0) { mask, c -> mask or lever(c).bit }
            val timed = parts.drop(1).map { lever(it[0]).ordinal to it.substring(2).toInt() }
            return WaterPlan(before, timed.map { it.first }.toIntArray(), timed.map { it.second }.toIntArray())
        }

        private fun lever(symbol: Char): WaterLever =
            requireNotNull(WaterLever.bySymbol(symbol)) { "no lever is called $symbol" }
    }
}

/** One of the boards the room can have, with a [WaterPlan] for each set of three doors that can start shut. */
class WaterBoard(val layout: WaterLayout, private val plans: Map<Int, WaterPlan>) {
    /** The plan for the doors in [closed], as [WaterDoor] bits, or null when no puzzle starts like that. */
    fun plan(closed: Int): WaterPlan? = plans[closed]

    val doorSets: Set<Int> get() = plans.keys
}

/**
 * The four boards Hypixel uses, and Hex's own timed plans for them.
 *
 * The plans are not another mod's. They were searched for with `WaterPlanSearch` in the test sources, which looks for
 * plans that are quick and also survive what a real run does to them: clicks a few ticks early or late, water that
 * runs a little ahead of schedule, and a server that is slow to move a block. `WaterBoardsTest` replays every one.
 *
 * A board that is not in here still gets solved, by [WaterPlanner], only without a timed plan.
 */
object WaterBoards {

    val all: List<WaterBoard> by lazy { DATA.map { (rows, plans) -> board(rows, plans) } }

    /** The known board with the same walls as [layout], whatever its levers are set to. */
    fun match(layout: WaterLayout): WaterBoard? = all.firstOrNull { it.layout.maskTo(layout) != null }

    /** Each plan's doors are written as five marks in [WaterDoor] order, `x` for a door that starts shut. */
    private fun board(rows: String, plans: String): WaterBoard = WaterBoard(
        WaterLayout.parse(rows.trimIndent().lines()),
        plans.trimIndent().lines().associate { line ->
            val closed = line.take(DOORS).foldIndexed(0) { i, mask, c -> if (c == 'x') mask or (1 shl i) else mask }
            closed to WaterPlan.parse(line.drop(DOORS + 1))
        },
    )

    private const val DOORS = 5

    private val DATA: List<Pair<String, String>> = listOf(
        """
        #########.#########
        #########.#########
        #########.#########
        #########.#########
        #########.#########
        ###.....t.G...#####
        ###.#####C###.#####
        ###.#####.###.#####
        ###.#####.q.#.#####
        ###.#....d#.#.....#
        #..d#.#####.#####.#
        #.#.#.....#...C.Q.#
        #.#.#####.#d###T###
        #.#.#####.#.###.###
        .g.q.d..e.C.###.###
        .###T######.###.###
        .....#####..##E.D..
        .#########.###.###.
        .q...#####.###.###.
        e###.e...C.G...###.
        .###d#####T###q###.
        .###.####..###.###.
        .###.####.####.###.
        ...................
        .###.####.####.###.
        """ to """
        xxx-- C D@67 T@85 E@152
        xx-x- CGDE E@26 G@67 T@85 D@138 E@167 T@180 E@202
        xx--x - Q@28 T@56 Q@81 C@97 G@118 D@140 T@222
        x-xx- CDET E@84 T@116 D@138 T@207
        x-x-x Q Q@41 C@57 T@82 E@98 D@114 E@154
        x--xx CGQD G@19 Q@31 T@76 C@103 T@121 C@146 D@172
        -xxx- D C@27 D@61 G@130 T@149
        -xx-x - C@69 D@111 T@159 E@170
        -x-xx - C@52 E@161 G@181
        --xxx E D@28 C@55 D@81 T@142 E@159
        """,
        """
        #########.#########
        #########.#########
        #########.#########
        #########.#########
        ###.....Q.e...#####
        ###.###D###c#.#####
        ###.###...E.G.#####
        #g..#####t#q#.#####
        #.#c#####.#........
        ..#.#####.########.
        .##.#####........#.
        .#t.G...########.#.
        .#.####..#######.#.
        .#.#####....##...#.
        .#.....####.##.###.
        .#####.####.t..#...
        ....#..##...####.##
        ###.#.###D#G####.##
        ....#.G...#.t..c.e.
        .###.c###.#d######.
        .....####.#.######.
        Q###t####.#....###.
        .###.####.####.###.
        ...................
        .###.####.####.###.
        """ to """
        xxx-- CGQET C@34 E@55 T@107 C@166
        xx-x- GQD D@61
        xx--x Q E@18 T@31 E@51 G@86 T@112 T@184
        x-xx- GQD D@51 D@76 G@106
        x-x-x CGQE G@23 E@41 C@77 C@101 G@164
        x--xx CQDE D@29 E@39 C@84
        -xxx- GQE E@42 E@79 C@186
        -xx-x QE D@52 C@103 G@154 D@173
        -x-xx CT Q@34 E@55 T@88 C@121
        --xxx CQ T@14 E@24 D@56 T@79 Q@207
        """,
        """
        #########.#########
        #########.#########
        #########.#########
        #########.#########
        ###E....d.Q........
        ###.#g######q#g#e##
        ....#........#.#...
        .#######.#####..##.
        .###.....######.##.
        .###.###........d..
        .....###e##.######.
        .#######.##.#......
        .........##.#.#g###
        #.#D######..#.#....
        #.#......#.##.####.
        #.######.#.##......
        G.e....#.#.##d##Q##
        .#####.#.#.....#.##
        .#####.#.#e###.#.##
        .......#...###.#.##
        E###d####.####.#...
        .###.####.####.###.
        .###.####.####.###.
        ...................
        .###.####.####.###.
        """ to """
        xxx-- GQE G@44 D@160 E@171
        xx-x- QD D@37 G@145
        xx--x GQ G@63 E@85 G@151
        x-xx- GE Q@29 G@51 E@121
        x-x-x G G@26 G@39 Q@52 G@62 G@106 D@158 E@219
        x--xx Q E@18 G@43 Q@56 Q@68 E@107 D@197 E@219
        -xxx- GQE G@52 G@106 E@134
        -xx-x GQE Q@49 D@165 E@176
        -x-xx GQE E@22 E@38 G@58 E@90 G@114 E@175
        --xxx G E@19 G@79 G@133 E@179
        """,
        """
        #########.#########
        #########.#########
        #########.#########
        #########.#########
        ####....q.G........
        ####.#########C#.#.
        ####E..........#.#.
        ####.######.####G#.
        ....G.d..#E....t.E.
        .####t##.#.#####d##
        .####.##.#.#####.##
        .###..#E.c.G.E.t...
        .###.##.######Q###.
        ...d.q..######.#...
        c#.###########.#.##
        .#.###########.#.#.
        .#......t.G....#.#.
        .########.######.##
        .###....G.D....d.c.
        ...q.####T##.###e#.
        E###c####.E..#...#.
        .###.####.####.###.
        .###.####.####.###.
        ...................
        .###.####.####.###.
        """ to """
        xxx-- GQE T@131 E@162
        xx-x- GQ E@172
        xx--x CGET C@45 Q@77 E@166
        x-xx- GQE C@83 C@164
        x-x-x CGET C@35 Q@63 T@95 T@168
        x--xx GET D@29 Q@48 T@87 D@121
        -xxx- GQT T@15 T@187
        -xx-x GQE E@54 C@123 Q@152 E@178 T@203
        -x-xx ET C@17 G@47 C@72 E@168
        --xxx GET T@87 E@168 T@191
        """,
    )
}
