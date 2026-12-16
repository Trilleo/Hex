package net.trilleo.freecam

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import java.util.*

/**
 * The readout panel hanging just under the crosshair while the freecam flies: where the camera is, which way it looks,
 * how far it has gone from the player, and how fast it is moving.
 *
 * The coordinates are the reason it exists — the freecam is how a player measures a room, lines up a region
 * corner or reads off where a structure sits, and the player's own F3 coordinates are of the body left behind,
 * not of the camera. The rest is what makes those numbers easy to act on: the facing tells you which way +X
 * is, the distance tells you how far the camera has wandered, and the speed says what the scroll wheel did.
 *
 * Following the [net.trilleo.feature.Feature.onHudRender] contract, all text is built in [update] on the client
 * tick — the camera's own position only changes once a tick — and [draw] only walks the prepared lines.
 */
object FreecamHud {

    /** How far under the middle of the screen the panel hangs, clear of the crosshair. Same as SensitivityHud. */
    private const val DROP = 14
    private const val PADDING = 4
    private const val LINE_GAP = 2

    private const val BACKGROUND = 0xB0101010.toInt()
    private const val BORDER = 0x60FFFFFF
    private const val TITLE_COLOR = 0xFF55FFFF.toInt()
    private const val TEXT_COLOR = 0xFFE0E0E0.toInt()

    /** The lines to draw this frame; empty when nothing should show. Replaced wholesale on each tick. */
    private var lines: List<Component> = emptyList()

    /** Rebuild the panel's text from the camera as it stands this tick. */
    fun update(client: Minecraft) {
        if (!FreecamState.active || !FreecamConfig.settings.showHud) {
            lines = emptyList()
            return
        }
        val pos = FreecamState.position
        val facing = Direction.fromYRot(FreecamState.yaw.toDouble())
        val distance = client.player?.eyePosition?.distanceTo(pos) ?: 0.0

        lines = listOf(
            Component.translatable("hex.freecam.hud.title"),
            Component.translatable("hex.freecam.hud.position", decimal(pos.x), decimal(pos.y), decimal(pos.z)),
            Component.translatable(
                "hex.freecam.hud.block",
                Mth.floor(pos.x).toString(),
                Mth.floor(pos.y).toString(),
                Mth.floor(pos.z).toString(),
            ),
            Component.translatable(
                "hex.freecam.hud.facing",
                Component.translatable("hex.freecam.hud.facing.${facing.serializedName}"),
                axisOf(facing),
                angle(Mth.wrapDegrees(FreecamState.yaw.toDouble())),
                angle(FreecamState.pitch.toDouble()),
            ),
            Component.translatable("hex.freecam.hud.distance", decimal(distance)),
            // Blocks per tick × 20 ticks per second.
            Component.translatable("hex.freecam.hud.speed", decimal(FreecamState.speed * 20.0)),
        )
    }

    fun draw(extractor: GuiGraphicsExtractor) {
        val current = lines
        if (current.isEmpty()) return
        val font = Minecraft.getInstance().font

        val width = current.maxOf { font.width(it) } + PADDING * 2
        val height = current.size * font.lineHeight + (current.size - 1) * LINE_GAP + PADDING * 2

        val left = (extractor.guiWidth() - width) / 2
        val top = extractor.guiHeight() / 2 + DROP

        extractor.fill(left, top, left + width, top + height, BACKGROUND)
        extractor.outline(left, top, width, height, BORDER)
        var y = top + PADDING
        current.forEachIndexed { index, line ->
            // Each line centred in the panel, so the block of text sits square under the crosshair.
            val x = left + (width - font.width(line)) / 2
            extractor.text(font, line, x, y, if (index == 0) TITLE_COLOR else TEXT_COLOR)
            y += font.lineHeight + LINE_GAP
        }
    }

    /** Not language: the axis a horizontal direction points along, as F3 writes it. */
    private fun axisOf(direction: Direction): String = when (direction) {
        Direction.NORTH -> "-Z"
        Direction.SOUTH -> "+Z"
        Direction.WEST -> "-X"
        Direction.EAST -> "+X"
        else -> ""
    }

    // Locale.ROOT so the decimal separator is a dot regardless of the client's language, as F3 does.
    private fun decimal(value: Double): String = String.format(Locale.ROOT, "%.1f", value)

    private fun angle(value: Double): String = String.format(Locale.ROOT, "%.1f°", value)
}
