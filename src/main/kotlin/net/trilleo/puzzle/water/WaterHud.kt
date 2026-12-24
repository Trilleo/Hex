package net.trilleo.puzzle.water

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.trilleo.color.ColorValue
import net.trilleo.puzzle.PuzzleConfig
import net.trilleo.puzzle.water.WaterGuide.Phase
import net.trilleo.skyblock.ServerClock

/**
 * The panel under the crosshair: which solution is running, what to do next, and which doors are still shut.
 *
 * The doors are the line that matters. A lever list can be finished with a door still standing, and this is where the
 * player sees that Hex has noticed.
 *
 * Following the [net.trilleo.feature.Feature.onHudRender] contract, the text is built in [update] on the client tick
 * and [draw] only walks what is ready.
 */
object WaterHud {
    private class Line(val text: Component, val color: Int)

    private var lines: List<Line> = emptyList()

    /** One entry per door: its colour, and whether it is shut. */
    private var doors: List<Pair<Int, Boolean>> = emptyList()

    fun update() {
        val guide = WaterRoom.session?.guide
        if (guide == null || !PuzzleConfig.settings.showHud || !WaterRoom.relevant || guide.phase == Phase.READING) {
            lines = emptyList()
            return
        }
        val s = PuzzleConfig.settings
        val ready = ColorValue.resolve(s.readyColor, TEXT, s.chromaSeconds) or OPAQUE
        val wait = ColorValue.resolve(s.waitColor, TEXT, s.chromaSeconds) or OPAQUE
        val built = ArrayList<Line>()

        built += when (guide.phase) {
            Phase.CORRECTION ->
                Line(Component.translatable("hex.puzzles.water.hud.correction", guide.corrections), WARNING)

            else -> Line(Component.translatable("hex.puzzles.water.hud.title"), TITLE)
        }
        built += action(guide, ready, wait)
        if (guide.steps.isNotEmpty()) {
            val total = guide.done + guide.steps.size
            built += Line(Component.translatable("hex.puzzles.water.hud.step", guide.done + 1, total), FAINT)
        }
        guide.lost?.let {
            built += Line(Component.translatable("hex.puzzles.water.hud.lost", WaterRoom.leverName(it)), WARNING)
        }
        lines = built
        doors = WaterDoor.entries.map { door -> DOOR_COLORS[door.ordinal] to (guide.shut and door.bit != 0) }
    }

    private fun action(guide: WaterGuide, ready: Int, wait: Int): Line {
        if (guide.phase == Phase.SOLVED) return Line(Component.translatable("hex.puzzles.water.hud.solved"), ready)
        if (guide.phase == Phase.STUCK) return Line(Component.translatable("hex.puzzles.water.hud.stuck"), WARNING)
        val next = guide.steps.firstOrNull() ?: return Line(Component.translatable("hex.puzzles.water.hud.watch"), wait)
        if (guide.setup > 1) {
            val names = Component.empty()
            guide.steps.take(guide.setup).forEachIndexed { i, step ->
                if (i > 0) names.append(Component.translatable("hex.puzzles.water.list_separator"))
                names.append(WaterRoom.leverName(step.lever))
            }
            return Line(Component.translatable("hex.puzzles.water.hud.set", names), ready)
        }
        val name = WaterRoom.leverName(next.lever)
        val left = next.at - ServerClock.now
        return if (left <= 0) Line(Component.translatable("hex.puzzles.water.hud.now", name), ready)
        else Line(Component.translatable("hex.puzzles.water.hud.in", name, WaterRenderer.seconds(left)), wait)
    }

    fun draw(extractor: GuiGraphicsExtractor) {
        val current = lines
        if (current.isEmpty()) return
        val font = Minecraft.getInstance().font

        val doorsWidth = doors.size * DOOR_SIZE + (doors.size - 1) * DOOR_GAP
        val width = maxOf(current.maxOf { font.width(it.text) }, doorsWidth) + PADDING * 2
        val height = current.size * (font.lineHeight + LINE_GAP) + DOOR_SIZE + PADDING * 2
        val left = (extractor.guiWidth() - width) / 2
        val top = extractor.guiHeight() / 2 + DROP

        extractor.fill(left, top, left + width, top + height, BACKGROUND)
        extractor.outline(left, top, width, height, BORDER)
        var y = top + PADDING
        for (line in current) {
            extractor.text(font, line.text, left + (width - font.width(line.text)) / 2, y, line.color)
            y += font.lineHeight + LINE_GAP
        }
        // A filled square for a door that is shut, an outline for one that is open.
        var x = left + (width - doorsWidth) / 2
        for ((color, shut) in doors) {
            if (shut) extractor.fill(x, y, x + DOOR_SIZE, y + DOOR_SIZE, color)
            else extractor.outline(x, y, DOOR_SIZE, DOOR_SIZE, ColorValue.withAlpha(color, OPEN_ALPHA))
            x += DOOR_SIZE + DOOR_GAP
        }
    }

    /** Clear of the crosshair and the attack indicator under it. */
    private const val DROP = 24
    private const val PADDING = 4
    private const val LINE_GAP = 2
    private const val DOOR_SIZE = 8
    private const val DOOR_GAP = 3
    private const val OPEN_ALPHA = 0xD0

    private const val OPAQUE = 0xFF000000.toInt()
    private const val BACKGROUND = 0xB0101010.toInt()
    private const val BORDER = 0x60FFFFFF
    private const val TITLE = 0xFF55FFFF.toInt()
    private const val TEXT = 0xFFE0E0E0.toInt()
    private const val FAINT = 0xFFA0A0A0.toInt()
    private const val WARNING = 0xFFFFAA00.toInt()

    /** The colours of the real doors, in [WaterDoor] order. Not settings: they have to match what is in the room. */
    private val DOOR_COLORS = intArrayOf(
        0xFFA453CE.toInt(), 0xFFF07613.toInt(), 0xFF35399D.toInt(), 0xFF70B919.toInt(), 0xFFA12722.toInt(),
    )
}
