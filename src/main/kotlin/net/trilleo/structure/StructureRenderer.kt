package net.trilleo.structure

import net.minecraft.client.Minecraft
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.gizmos.TextGizmo
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.trilleo.color.ColorValue
import net.trilleo.structure.scan.Find

/**
 * Marks the finds in the world, through walls: everything here is inside rock until the player has dug their way to it.
 *
 * A structure can be on the other side of the Hollows, much further away than the game draws anything, so a label is put on
 * the line of sight to it at a distance that is still drawn, and is made as large as it takes to be read there.
 */
object StructureRenderer {

    fun tick(client: Minecraft) {
        val s = StructureConfig.settings
        val player = client.player ?: return
        if (!StructureTracker.live() || client.level == null) return
        val finds = StructureTracker.visible.filter { shown(it) }
        if (finds.isEmpty()) return

        client.collectPerTickGizmos().use {
            for (find in finds) {
                val guiding = find === StructureTracker.guiding
                if (!s.waypoints && !guiding) continue
                val spot = Vec3(find.spot.x + 0.5, find.spot.y + 0.5, find.spot.z + 0.5)
                val way = spot.subtract(player.eyePosition)
                val distance = way.length()
                val dim = find.visited && !guiding && s.visited == VisitedStyle.DIM
                val color = ColorValue.withAlpha(StructureNames.color(find), if (dim) DIMMED else 0xFF)

                if (distance < DRAWN) {
                    Gizmos.cuboid(AABB(find.spot.x - 1.0, find.spot.y - 1.0, find.spot.z - 1.0, find.spot.x + 2.0, find.spot.y + 2.0, find.spot.z + 2.0), GizmoStyle.stroke(color, STROKE))
                        .setAlwaysOnTop()
                    if (guiding || (s.beams && !dim)) {
                        Gizmos.line(spot, spot.add(0.0, BEAM_HEIGHT, 0.0), color, if (guiding) GUIDE_WIDTH else BEAM_WIDTH)
                            .setAlwaysOnTop()
                    }
                }
                // From the feet rather than the eyes: this is redrawn each tick, and a line starting at the camera would
                // trail behind every turn of the head.
                if (guiding) {
                    val from = player.position().add(0.0, LINE_LIFT, 0.0)
                    val there = spot.subtract(from)
                    val to = if (there.length() <= DRAWN) spot else from.add(there.normalize().scale(DRAWN))
                    Gizmos.line(from, to, color, LINE_WIDTH).setAlwaysOnTop()
                }

                val away = distance.coerceAtMost(LABEL_DISTANCE)
                val at = if (distance <= LABEL_DISTANCE) spot.add(0.0, LABEL_LIFT, 0.0)
                else player.eyePosition.add(way.normalize().scale(LABEL_DISTANCE))
                Gizmos.billboardText(
                    "${StructureNames.of(find.subject).string} · ${Math.round(distance)}m",
                    at,
                    TextGizmo.Style.forColorAndCentered(color)
                        .withScale((away * LABEL_PER_BLOCK).coerceAtLeast(LEAST_LABEL).toFloat()),
                ).setAlwaysOnTop()
            }
        }
    }

    private fun shown(find: Find): Boolean =
        find === StructureTracker.guiding || !find.visited || StructureConfig.settings.visited != VisitedStyle.HIDE

    private const val DIMMED = 0x70

    /** Beyond this, boxes and beams are left out and the guiding line is cut short. */
    private const val DRAWN = 160.0
    private const val LABEL_DISTANCE = 48.0
    private const val LABEL_LIFT = 2.4
    private const val LABEL_PER_BLOCK = 0.12
    private const val LEAST_LABEL = 0.6
    private const val STROKE = 2.5f
    private const val BEAM_HEIGHT = 40.0
    private const val BEAM_WIDTH = 2.5f
    private const val GUIDE_WIDTH = 4f
    private const val LINE_LIFT = 0.4
    private const val LINE_WIDTH = 2.5f
}
