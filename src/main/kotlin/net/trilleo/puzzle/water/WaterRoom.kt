package net.trilleo.puzzle.water

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LiquidBlock
import net.minecraft.world.level.block.state.BlockState
import net.trilleo.puzzle.DungeonRoom
import net.trilleo.puzzle.PuzzleConfig
import net.trilleo.puzzle.WaterStyle
import net.trilleo.puzzle.water.WaterLayout.Companion.BOARD_MAX_X
import net.trilleo.puzzle.water.WaterLayout.Companion.BOARD_MIN_X
import net.trilleo.puzzle.water.WaterLayout.Companion.BOARD_MIN_Y
import net.trilleo.puzzle.water.WaterLayout.Companion.SHAFT_MIN_Y
import net.trilleo.puzzle.water.WaterLayout.Companion.SIZE
import net.trilleo.puzzle.water.WaterLayout.Companion.SOURCE_X
import net.trilleo.puzzle.water.WaterLayout.Companion.SOURCE_Y
import net.trilleo.skyblock.ServerClock
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.sound.SoundPlayer
import net.trilleo.util.Notify
import net.trilleo.worldcache.loadedChunk
import org.slf4j.LoggerFactory
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Finds the Water Board room around the player and connects it to a [WaterCoach]: blocks and clicks in, advice out.
 *
 * The room is recognised by its seven levers, which stand in the same seven places in no other room, so nothing has
 * to be known about the dungeon's map. Every tick the board and the doors are read from the world and handed to the
 * coach on a thread of its own. Most ticks take it well under a millisecond, but a new solution can take tens, and
 * that must not become a dropped frame in the middle of a timed click.
 */
object WaterRoom {
    private val LOGGER = LoggerFactory.getLogger("hex/puzzle")

    /** One visit to the room. Dropped, with everything that was worked out, once the player is well away from it. */
    class Session(val room: DungeonRoom, val coach: WaterCoach, private val cells: Array<BlockPos?>) {
        val levers: Map<BlockPos, WaterLever> = WaterLever.entries.associateBy { at(it.x, it.y, it.z) }
        private val doors: List<List<BlockPos>> = WaterDoor.entries.map { door ->
            DOOR_HEIGHTS.map { y -> at(WaterLayout.SOURCE_X, y, door.z) }
        }

        @Volatile
        var guide: WaterGuide? = null

        /** The coach no longer recognises the board, or gave up in a way it should not have. */
        @Volatile
        var broken = false

        fun at(x: Int, y: Int, z: Int): BlockPos = BlockPos(room.worldX(x, z), y, room.worldZ(x, z))

        fun posOf(lever: WaterLever): BlockPos = at(lever.x, lever.y, lever.z)

        fun read(level: ClientLevel): WaterReading {
            val seen = IntArray(SIZE) { c -> cells[c]?.let { contentOf(level.getBlockState(it)) } ?: WaterSim.SOLID }
            var closed = 0
            for (door in WaterDoor.entries) {
                if (doors[door.ordinal].any { !level.getBlockState(it).isAir }) closed = closed or door.bit
            }
            return WaterReading(ServerClock.now, seen, closed)
        }
    }

    var session: Session? = null
        private set

    private var level: ClientLevel? = null
    private var ticksToSearch = 0

    private val worker: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "hex-water-board").apply { isDaemon = true }
    }

    fun live(): Boolean {
        val s = PuzzleConfig.settings
        return s.water && (!s.dungeonsOnly || inDungeon())
    }

    /** The resolved island when there is one, or the sidebar's area, which is there a moment sooner. */
    private fun inDungeon(): Boolean =
        SkyblockLocation.island == ISLAND || SkyblockLocation.area?.startsWith(AREA_PREFIX) == true

    fun reset() {
        session = null
        ticksToSearch = 0
        forget()
    }

    fun tick(client: Minecraft) {
        val player = client.player
        val here = client.level
        if (player == null || here == null || !live()) {
            if (session != null) reset()
            return
        }
        if (here !== level) {
            reset()
            level = here
        }
        val x = Mth.floor(player.x)
        val z = Mth.floor(player.z)

        session?.let { current ->
            if (current.broken || !current.room.contains(x, z, LEAVE_MARGIN)) reset()
            else if (!current.room.contains(x, z, 0) && --ticksToSearch <= 0) {
                // Just outside is still this room's business, unless it is the inside of another one like it.
                ticksToSearch = SEARCH_INTERVAL
                find(here, x, z)?.takeIf { it.room != current.room }?.let {
                    reset()
                    session = it
                }
            }
        }
        val current = session ?: run {
            if (--ticksToSearch > 0) return
            ticksToSearch = SEARCH_INTERVAL
            find(here, x, z)?.also { session = it } ?: return
        }

        val reading = current.read(here)
        think(current) { it.guide = it.coach.observe(reading) }
        current.guide?.let { announce(client, it) }
    }

    /** A click on [pos], before it is sent. Returns whether to let it through. */
    fun onUse(client: Minecraft, pos: BlockPos): Boolean {
        val current = session ?: return true
        val lever = current.levers[pos] ?: return true
        if (PuzzleConfig.settings.blockWrongClicks && client.player?.isShiftKeyDown != true) {
            if (!current.guide.allows(lever)) return false
        }
        val now = ServerClock.now
        think(current) { it.coach.clicked(lever, now) }
        return true
    }

    /** Whether [lever] is what the player was told to click, or close enough to being due. */
    private fun WaterGuide?.allows(lever: WaterLever): Boolean {
        // Without a next step there is still something to spoil while the water runs, but not before or after that.
        if (this == null || phase != WaterGuide.Phase.STANDARD && phase != WaterGuide.Phase.CORRECTION) return true
        return steps.take(maxOf(setup, 1)).any { it.lever == lever && it.at <= ServerClock.now + EARLY_CLICK }
    }

    /** Everything that touches a session's coach goes through here, so it only ever sees one thread. */
    private fun think(session: Session, task: (Session) -> Unit) = worker.execute {
        if (session.broken) return@execute
        try {
            task(session)
            if (session.coach.stale) session.broken = true
        } catch (e: Exception) {
            // Start over from what is in the world rather than leave the player with advice that no longer moves.
            LOGGER.error("The Water Board solver failed; reading the board again", e)
            session.broken = true
        }
    }

    // ---- finding the room ----------------------------------------------------------------------------------------

    private fun find(level: ClientLevel, x: Int, z: Int): Session? {
        val cornerX = DungeonRoom.cornerOf(x)
        val cornerZ = DungeonRoom.cornerOf(z)
        for (cx in (cornerX shr 4)..((cornerX + 31) shr 4)) {
            for (cz in (cornerZ shr 4)..((cornerZ + 31) shr 4)) level.loadedChunk(cx, cz) ?: return null
        }
        for (turn in 0 until 4) {
            val room = DungeonRoom(cornerX, cornerZ, turn)
            fun state(rx: Int, y: Int, rz: Int): BlockState =
                level.getBlockState(BlockPos(room.worldX(rx, rz), y, room.worldZ(rx, rz)))
            if (WaterLever.entries.any { !state(it.x, it.y, it.z).`is`(Blocks.LEVER) }) continue

            val layout = layout(::state) ?: return null
            val timed = PuzzleConfig.settings.waterStyle == WaterStyle.FAST
            return Session(room, WaterCoach(layout, turn, timed), cellPositions(room))
        }
        return null
    }

    private fun cellPositions(room: DungeonRoom): Array<BlockPos?> {
        val cells = arrayOfNulls<BlockPos>(SIZE)
        for (y in BOARD_MIN_Y..SOURCE_Y) {
            for (x in BOARD_MIN_X..BOARD_MAX_X) {
                if (y >= SHAFT_MIN_Y && x != SOURCE_X) continue
                cells[WaterLayout.cell(x, y)] = BlockPos(room.worldX(x, BOARD_Z), y, room.worldZ(x, BOARD_Z))
            }
        }
        return cells
    }

    /**
     * Reads the walls. A movable block stands in the board or one block behind it, always with a sticky piston behind
     * that, which is what tells it from a wall of the same material. Null while any piston is moving: a block on its
     * way is in neither place.
     */
    private fun layout(state: (Int, Int, Int) -> BlockState): WaterLayout? {
        var moving = false
        val layout = WaterLayout.build { x, y ->
            val front = state(x, y, BOARD_Z)
            val behind = state(x, y, BOARD_Z + 1)
            if (front.`is`(Blocks.MOVING_PISTON) || behind.`is`(Blocks.MOVING_PISTON)) moving = true
            val piston = state(x, y, BOARD_Z + 2).`is`(Blocks.STICKY_PISTON) || behind.`is`(Blocks.PISTON_HEAD)
            val channel = contentOf(front) != WaterSim.SOLID
            when {
                !channel -> leverOf(front.block).takeIf { piston }?.let(WaterLayout.Cell::Out) ?: WaterLayout.Cell.Wall
                else -> leverOf(behind.block).takeIf { piston }?.let(WaterLayout.Cell::In) ?: WaterLayout.Cell.Open
            }
        }
        return layout.takeUnless { moving }
    }

    private fun leverOf(block: Block): WaterLever? = when (block) {
        Blocks.COAL_BLOCK -> WaterLever.COAL
        Blocks.GOLD_BLOCK -> WaterLever.GOLD
        Blocks.QUARTZ_BLOCK -> WaterLever.QUARTZ
        Blocks.DIAMOND_BLOCK -> WaterLever.DIAMOND
        Blocks.EMERALD_BLOCK -> WaterLever.EMERALD
        Blocks.TERRACOTTA -> WaterLever.TERRACOTTA
        else -> null
    }

    private fun contentOf(state: BlockState): Int = when {
        state.isAir -> WaterSim.AIR
        state.`is`(Blocks.WATER) -> state.getValue(LiquidBlock.LEVEL)
        else -> WaterSim.SOLID
    }

    // ---- telling the player --------------------------------------------------------------------------------------

    private var saidCorrections = 0
    private var saidSolved = false
    private var sawShut = false
    private var waitingFor: WaterLever? = null
    private var solvedTicks = 0

    /** Whether there is, or a moment ago was, something to solve here. An open room has nothing to show. */
    val relevant: Boolean get() = sawShut && solvedTicks < SOLVED_SHOWN

    private fun forget() {
        saidCorrections = 0
        saidSolved = false
        sawShut = false
        waitingFor = null
        solvedTicks = 0
    }

    private fun announce(client: Minecraft, guide: WaterGuide) {
        val s = PuzzleConfig.settings
        if (guide.shut != 0) sawShut = true
        solvedTicks = if (guide.phase == WaterGuide.Phase.SOLVED) solvedTicks + 1 else 0

        if (guide.corrections > saidCorrections) {
            saidCorrections = guide.corrections
            saidSolved = false
            SoundPlayer.play(client, s.correctionSound, s.correctionPitch, s.correctionVolume)
            if (s.announce) {
                val text = if (guide.shut == 0) Component.translatable("hex.puzzles.water.will_shut")
                else Component.translatable("hex.puzzles.water.correcting", doorNames(guide.shut))
                Notify.chat(client, text, ChatFormatting.GOLD)
            }
        }

        // Only when there was something to solve: walking back past an open room is not news.
        if (guide.phase == WaterGuide.Phase.SOLVED && sawShut && !saidSolved) {
            saidSolved = true
            if (s.announce) Notify.chat(client, solvedText(guide), ChatFormatting.GREEN)
        }

        val next = guide.steps.firstOrNull()
        val due = next != null && next.at <= ServerClock.now
        if (due && waitingFor == next.lever) SoundPlayer.play(client, s.readySound, s.readyPitch, s.readyVolume)
        waitingFor = if (next == null || due) null else next.lever
    }

    private fun solvedText(guide: WaterGuide): Component {
        val since = guide.since ?: return Component.translatable("hex.puzzles.water.solved")
        val seconds = String.format(Locale.ROOT, "%.1f", (guide.time - since) / TICKS_PER_SECOND)
        return if (guide.corrections == 0) Component.translatable("hex.puzzles.water.solved_in", seconds)
        else Component.translatable("hex.puzzles.water.solved_corrected", seconds, guide.corrections)
    }

    /** The doors in [mask] as a list a sentence can hold. */
    fun doorNames(mask: Int): Component {
        val names = Component.empty()
        WaterDoor.entries.filter { mask and it.bit != 0 }.forEachIndexed { i, door ->
            if (i > 0) names.append(Component.translatable("hex.puzzles.water.list_separator"))
            names.append(Component.translatable("hex.puzzles.water.door.${door.name.lowercase(Locale.ROOT)}"))
        }
        return names
    }

    fun leverName(lever: WaterLever): Component =
        Component.translatable("hex.puzzles.water.lever.${lever.name.lowercase(Locale.ROOT)}")

    const val TICKS_PER_SECOND = 20.0

    /** The board's plane, in template positions. */
    private const val BOARD_Z = 26
    private val DOOR_HEIGHTS = listOf(56, 57)

    /** How Hypixel's `/locraw` names a dungeon, and how the sidebar's area line begins in one. */
    private const val ISLAND = "dungeon"
    private const val AREA_PREFIX = "the catacombs"

    private const val SEARCH_INTERVAL = 10
    private const val LEAVE_MARGIN = 16

    /** How early, in ticks, the next lever may be clicked with wrong clicks blocked. */
    private const val EARLY_CLICK = 15

    /** How long, in ticks, the panel stays once every door is open. */
    private const val SOLVED_SHOWN = 100
}
