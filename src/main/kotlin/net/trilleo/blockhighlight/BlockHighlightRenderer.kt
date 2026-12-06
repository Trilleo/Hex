package net.trilleo.blockhighlight

import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.world.phys.AABB
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.color.ColorValue
import java.util.*

/**
 * Draws the matches [BlockScanner] selected as outlined boxes.
 *
 * Built on the game's own gizmo shapes, as [net.trilleo.region.RegionRenderer] is: emitted into the tick's
 * collector, drained at the end of the tick, and drawn by the level renderer — no render code, pipeline or
 * mixin of this mod's own. Emitted every tick, so a chroma rule steps through the rainbow twenty times a second
 * and a mined block's outline is gone by the next one.
 *
 * Outlines are **depth tested** unless their rule sees through walls: a box around a block you can see is drawn
 * like the block itself, and a box around one behind a hill is hidden by the hill.
 */
object BlockHighlightRenderer {

    /** Each rule's style, resolved once per tick rather than once per block. */
    private val styles = IdentityHashMap<BlockRule, GizmoStyle>()

    fun tick(client: Minecraft) {
        val count = BlockScanner.drawnCount
        if (client.level == null || count == 0) return

        val settings = BlockHighlightConfig.settings
        val fillAlpha = (settings.fillOpacity * 255).toInt().coerceIn(0, 255)
        val width = settings.outlineWidth.toFloat()
        styles.clear()

        val positions = BlockScanner.drawnPositions
        val rules = BlockScanner.drawnRules
        client.collectPerTickGizmos().use {
            for (i in 0 until count) {
                val rule = rules[i] ?: continue
                val style = styles.getOrPut(rule) { styleOf(rule, fillAlpha, width) }
                val pos = positions[i]
                val x = BlockPos.getX(pos).toDouble()
                val y = BlockPos.getY(pos).toDouble()
                val z = BlockPos.getZ(pos).toDouble()
                // Grown a hair past the block so the box's faces do not z-fight with the block's own.
                val box = AABB(x - INFLATE, y - INFLATE, z - INFLATE, x + 1 + INFLATE, y + 1 + INFLATE, z + 1 + INFLATE)
                val shape = Gizmos.cuboid(box, style)
                if (rule.seeThrough) shape.setAlwaysOnTop()
            }
        }
    }

    private fun styleOf(rule: BlockRule, fillAlpha: Int, width: Float): GizmoStyle {
        val rgb = colorOf(rule)
        val stroke = ColorValue.withAlpha(rgb, 0xFF)
        return if (fillAlpha == 0) {
            GizmoStyle.stroke(stroke, width)
        } else {
            GizmoStyle.strokeAndFill(stroke, width, ColorValue.withAlpha(rgb, fillAlpha))
        }
    }

    /** The colour a rule draws in this tick, its own or the tab's default, chroma included. */
    fun colorOf(rule: BlockRule): Int {
        val settings = BlockHighlightConfig.settings
        val spec = rule.color.ifBlank { settings.defaultColor }
        return ColorValue.resolve(spec, FALLBACK, settings.chromaSeconds)
    }

    private const val INFLATE = 0.002

    /** A visible colour beats an invisible one when a stored value will not parse. */
    private const val FALLBACK = 0xFF55FFFF.toInt()
}
