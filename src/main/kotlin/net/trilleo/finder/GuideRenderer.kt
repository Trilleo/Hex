package net.trilleo.finder

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.gizmos.TextGizmo
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.trilleo.color.ColorValue
import net.trilleo.finder.model.BlockSpot
import net.trilleo.mixin.AbstractContainerScreenAccessor
import kotlin.math.roundToInt

/** Draws what [Guide] points at: the chest in the world, and the slots in an open menu. */
object GuideRenderer {

    /** The chest, through walls: it is the player's own, and usually in a room full of others. */
    fun tick(client: Minecraft) {
        val target = Guide.target?.takeIf { it.here } ?: return
        val pos = target.place.key.pos ?: return
        val player = client.player ?: return
        if (client.level == null) return
        val color = color()
        val box = target.place.other?.let { box(pos).minmax(box(it)) } ?: box(pos)
        val name = target.place.label.ifEmpty { target.face.name }
        val metres = player.position().distanceTo(box.center).roundToInt()

        client.collectPerTickGizmos().use {
            Gizmos.cuboid(box.inflate(MARGIN), GizmoStyle.strokeAndFill(color, STROKE, ColorValue.withAlpha(color, FILL_ALPHA)))
                .setAlwaysOnTop()
            // From the feet rather than the eyes: this is redrawn each tick, and a line starting at the camera would
            // trail behind every turn of the head.
            if (FinderConfig.settings.showLine) {
                Gizmos.line(player.position().add(0.0, LINE_LIFT, 0.0), box.center, color, LINE_WIDTH).setAlwaysOnTop()
            }
            Gizmos.billboardText(
                "$name · ${metres}m",
                Vec3(box.center.x, box.maxY + LABEL_LIFT, box.center.z),
                TextGizmo.Style.forColorAndCentered(color).withScale(LABEL_SCALE),
            ).setAlwaysOnTop()
        }
    }

    fun drawSlots(screen: Screen, extractor: GuiGraphicsExtractor) {
        if (screen !is AbstractContainerScreen<*> || Guide.slots.isEmpty()) return
        val accessor = screen as AbstractContainerScreenAccessor
        val color = color()
        for (slot in Guide.slots) {
            // The screen may have been replaced since the slots were looked up.
            if (screen.menu.slots.getOrNull(slot.index) !== slot) continue
            val x = accessor.hexLeftPos() + slot.x
            val y = accessor.hexTopPos() + slot.y
            extractor.fill(x, y, x + SLOT, y + SLOT, ColorValue.withAlpha(color, SLOT_ALPHA))
            extractor.outline(x - 1, y - 1, SLOT + 2, SLOT + 2, color)
        }
    }

    private fun color(): Int = ColorValue.withAlpha(ColorValue.resolve(FinderConfig.settings.color, FALLBACK), 0xFF)

    private fun box(spot: BlockSpot) =
        AABB(spot.x.toDouble(), spot.y.toDouble(), spot.z.toDouble(), spot.x + 1.0, spot.y + 1.0, spot.z + 1.0)

    private const val FALLBACK = 0xFF55FF55.toInt()
    private const val MARGIN = 0.01
    private const val STROKE = 3f
    private const val FILL_ALPHA = 0x40
    private const val LINE_LIFT = 0.4
    private const val LINE_WIDTH = 2.5f
    private const val LABEL_LIFT = 0.5
    private const val LABEL_SCALE = 0.55f
    private const val SLOT = 16
    private const val SLOT_ALPHA = 0x50
}
