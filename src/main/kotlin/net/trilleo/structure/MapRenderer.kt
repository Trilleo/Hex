package net.trilleo.structure

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.trilleo.color.ColorValue
import net.trilleo.structure.scan.Find
import net.trilleo.structure.scan.Hollows
import net.trilleo.structure.scan.HollowsMap
import net.trilleo.structure.scan.Subject
import net.trilleo.structure.scan.Zone
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws the map of the Hollows, north up: the four quarters, brighter where the player has been, every find, and the player.
 *
 * Used for the map on the screen, the larger one in [net.trilleo.structure.gui.StructuresScreen], and the one that is
 * dragged into place, so that all three are the same map.
 */
object MapRenderer {

    /** How high a map [size] wide is with the line under it. */
    fun height(size: Int): Int = size + CAPTION

    private var areasOf: BooleanArray? = null
    private var areas: List<HollowsMap.Area> = emptyList()

    /** The line under the map. Built on the tick, see [net.trilleo.feature.Feature.onHudRender]. */
    private var caption: Component = Component.empty()

    fun tick(client: Minecraft) {
        if (!StructureTracker.live()) return
        val here = StructureTracker.here(client) ?: return
        val zone = Hollows.zoneAt(here.x, here.y, here.z)
        caption = Component.translatable(
            "hex.structures.map.caption",
            StructureNames.of(zone),
            StructureTracker.percent(HollowsMap.share(StructureTracker.explored, zone)),
        )
    }

    /** The map on the screen while playing. */
    fun drawHud(extractor: GuiGraphicsExtractor) {
        val s = StructureConfig.settings
        if (!s.map || !StructureTracker.live()) return
        val (left, top) = corner(extractor.guiWidth(), extractor.guiHeight())
        draw(extractor, left, top, s.mapSize)
    }

    /** Where the upper left corner of the map goes on a screen this large. */
    fun corner(width: Int, height: Int): Pair<Int, Int> {
        val s = StructureConfig.settings
        val x = MARGIN + ((width - s.mapSize - MARGIN * 2).coerceAtLeast(0) * s.mapX).roundToInt()
        val y = MARGIN + ((height - height(s.mapSize) - MARGIN * 2).coerceAtLeast(0) * s.mapY).roundToInt()
        return x to y
    }

    /** The other way round: the position settings for a map whose corner is at [x], [y]. */
    fun place(x: Double, y: Double, width: Int, height: Int) {
        val s = StructureConfig.settings
        val roomX = (width - s.mapSize - MARGIN * 2).coerceAtLeast(1)
        val roomY = (height - height(s.mapSize) - MARGIN * 2).coerceAtLeast(1)
        s.mapX = ((x - MARGIN) / roomX).coerceIn(0.0, 1.0)
        s.mapY = ((y - MARGIN) / roomY).coerceIn(0.0, 1.0)
    }

    /** @param chosen a find to point out, besides the one being guided to. */
    fun draw(extractor: GuiGraphicsExtractor, left: Int, top: Int, size: Int, chosen: Find? = null) {
        extractor.fill(left, top, left + size, top + size, BACKGROUND)
        val middle = cell(HollowsMap.MIDDLE, size)
        extractor.fill(left, top, left + middle, top + middle, tint(Zone.JUNGLE, UNSEEN))
        extractor.fill(left + middle, top, left + size, top + middle, tint(Zone.MITHRIL_DEPOSITS, UNSEEN))
        extractor.fill(left, top + middle, left + middle, top + size, tint(Zone.GOBLIN_HOLDOUT, UNSEEN))
        extractor.fill(left + middle, top + middle, left + size, top + size, tint(Zone.PRECURSOR_REMNANTS, UNSEEN))
        for (area in areas()) {
            extractor.fill(
                left + cell(area.left, size), top + cell(area.top, size),
                left + cell(area.right, size), top + cell(area.bottom, size),
                tint(area.quarter, SEEN),
            )
        }
        val from = (HollowsMap.fraction(NUCLEUS_FROM) * size).roundToInt()
        val to = (HollowsMap.fraction(NUCLEUS_TO) * size).roundToInt()
        extractor.fill(left + from, top + from, left + to, top + to, tint(Zone.CRYSTAL_NUCLEUS, SEEN))
        extractor.outline(left - 1, top - 1, size + 2, size + 2, BORDER)

        // The nearest ones last, so they are on top.
        for (find in StructureTracker.visible.asReversed()) {
            mark(extractor, find, left, top, size, selected = find === chosen || find === StructureTracker.guiding)
        }
        player(extractor, left, top, size)

        caption(extractor, left, top + size + 3, size)
    }

    /** Centred, and smaller where the name of the place is wider than the map: past its edge may be past the screen's. */
    private fun caption(extractor: GuiGraphicsExtractor, left: Int, top: Int, size: Int) {
        val font = Minecraft.getInstance().font
        val wide = font.width(caption)
        if (wide == 0) return
        val scale = (size.toFloat() / wide).coerceAtMost(1f)
        val pose = extractor.pose()
        pose.pushMatrix()
        pose.translate(left + (size - wide * scale) / 2, top + font.lineHeight * (1 - scale) / 2)
        pose.scale(scale, scale)
        extractor.text(font, caption, 0, 0, TEXT)
        pose.popMatrix()
    }

    /** The find drawn at [mouseX], [mouseY] on a map drawn at [left], [top], if there is one. */
    fun findAt(mouseX: Double, mouseY: Double, left: Int, top: Int, size: Int): Find? =
        StructureTracker.visible.filter {
            kotlin.math.abs(mouseX - (left + position(it.spot.x + 0.5, size))) <= REACH &&
                kotlin.math.abs(mouseY - (top + position(it.spot.z + 0.5, size))) <= REACH
        }.minByOrNull {
            val dx = mouseX - (left + position(it.spot.x + 0.5, size))
            val dy = mouseY - (top + position(it.spot.z + 0.5, size))
            dx * dx + dy * dy
        }

    private fun mark(extractor: GuiGraphicsExtractor, find: Find, left: Int, top: Int, size: Int, selected: Boolean) {
        val x = left + position(find.spot.x + 0.5, size)
        val y = top + position(find.spot.z + 0.5, size)
        val dim = find.visited && StructureConfig.settings.visited != VisitedStyle.KEEP
        val color = ColorValue.withAlpha(StructureNames.color(find), if (dim) FADED else 0xFF)
        extractor.fill(x - 3, y - 3, x + 4, y + 4, if (selected) SELECTED else OUTLINE)
        // Hollow for what has no name, so that the two can be told apart whatever the colours.
        if (find.subject == Subject.Unknown) extractor.outline(x - 2, y - 2, 5, 5, color)
        else extractor.fill(x - 2, y - 2, x + 3, y + 3, color)
    }

    /** A dot, and a line in the direction the player looks. */
    private fun player(extractor: GuiGraphicsExtractor, left: Int, top: Int, size: Int) {
        val player = Minecraft.getInstance().player ?: return
        if (!StructureTracker.live()) return
        val x = left + position(player.x, size)
        val y = top + position(player.z, size)
        val yaw = Math.toRadians(player.yRot.toDouble())
        for (step in 2..6) {
            val px = x + (-sin(yaw) * step).roundToInt()
            val py = y + (cos(yaw) * step).roundToInt()
            extractor.fill(px, py, px + 1, py + 1, PLAYER)
        }
        extractor.fill(x - 2, y - 2, x + 3, y + 3, OUTLINE)
        extractor.fill(x - 1, y - 1, x + 2, y + 2, PLAYER)
    }

    private fun areas(): List<HollowsMap.Area> {
        val explored = StructureTracker.explored
        if (explored !== areasOf) {
            areasOf = explored
            areas = HollowsMap.areas(explored)
        }
        return areas
    }

    private fun position(block: Double, size: Int): Int =
        (HollowsMap.fraction(block) * size).roundToInt().coerceIn(0, size - 1)

    private fun cell(column: Int, size: Int): Int = column * size / Hollows.CHUNKS

    private fun tint(zone: Zone, alpha: Int): Int = ColorValue.withAlpha(
        when (zone) {
            Zone.JUNGLE -> 0x9A5BE0
            Zone.MITHRIL_DEPOSITS -> 0x35B58A
            Zone.GOBLIN_HOLDOUT -> 0xE0913A
            Zone.PRECURSOR_REMNANTS -> 0x4AA3E0
            Zone.MAGMA_FIELDS -> 0xE0C24A
            Zone.CRYSTAL_NUCLEUS -> 0xE8E8E8
        },
        alpha,
    )

    /** Between the map and the edge of the screen, at least. */
    private const val MARGIN = 4
    private const val CAPTION = 13
    private const val NUCLEUS_FROM = 462.0
    private const val NUCLEUS_TO = 564.0
    private const val REACH = 5

    private const val UNSEEN = 0x30
    private const val SEEN = 0x90
    private const val FADED = 0x70
    private const val BACKGROUND = 0xB0101014.toInt()
    private const val BORDER = 0xFF2A2A30.toInt()
    private const val OUTLINE = 0xFF000000.toInt()
    private const val SELECTED = 0xFFFFFF55.toInt()
    private const val PLAYER = 0xFFFFFFFF.toInt()
    private const val TEXT = 0xFFE0E0E0.toInt()
}
