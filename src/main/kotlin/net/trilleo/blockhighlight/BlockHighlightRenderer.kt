package net.trilleo.blockhighlight

import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.trilleo.blockhighlight.cluster.Cluster
import net.trilleo.blockhighlight.cluster.DotAim
import net.trilleo.blockhighlight.model.BlockLook
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.color.ColorValue
import java.util.*
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * Draws what [BlockMarks] selected: a box for a block, a hull or a dot for a cluster.
 *
 * Built on the game's own gizmo shapes, as [net.trilleo.region.RegionRenderer] is: emitted into the tick's
 * collector, drained at the end of the tick, and drawn by the level renderer — no render code, pipeline or
 * mixin of this mod's own. Emitted every tick, so a chroma rule steps through the rainbow twenty times a second
 * and a mined block's outline is gone by the next one.
 *
 * Outlines are **depth tested** unless their rule sees through walls: a box around a block you can see is drawn
 * like the block itself, and a box around one behind a hill is hidden by the hill. A dot is too, and besides has to be
 * somewhere in plain sight: see [DotAim].
 */
object BlockHighlightRenderer {

    /** Each rule's look for this tick, resolved once rather than once per block. */
    private val paints = IdentityHashMap<BlockRule, Paint>()

    /** The colour of one rule, and the styles made from it so far, by how faded they are. */
    private class Paint(val rgb: Int) {
        val styles = arrayOfNulls<GizmoStyle>(FADE_STEPS + 1)
    }

    fun tick(client: Minecraft) {
        val level = client.level ?: return
        val player = client.player ?: return
        val count = BlockMarks.count
        if (count == 0) return

        val settings = BlockHighlightConfig.settings
        paints.clear()
        // From the camera, not the player's eyes: in third person they are not in the same place.
        DotAim.tick(level, player, client.gameRenderer.mainCamera().position(), BlockMarks.dots)

        client.collectPerTickGizmos().use {
            for (i in 0 until count) {
                val rule = BlockMarks.rules[i] ?: continue
                val paint = paints.getOrPut(rule) { Paint(colorOf(rule)) }
                val fade = (fadeAt(BlockMarks.distances[i] / rule.maxDistance, settings.fadeStrength) * FADE_STEPS).roundToInt()
                val cluster = BlockMarks.clusters[i]
                val shape = when {
                    cluster == null -> box(i, style(paint, fade))
                    BlockScanner.lookOf(rule) == BlockLook.DOT -> dot(cluster, paint, fade) ?: continue
                    else -> Gizmos.addGizmo(MeshGizmo(BlockScanner.hullOf(level, cluster), Vec3.ZERO, style(paint, fade)))
                }
                if (rule.seeThrough) shape.setAlwaysOnTop()
            }
        }
    }

    private fun box(i: Int, style: GizmoStyle) = BlockMarks.positions[i].let { pos ->
        val x = BlockPos.getX(pos).toDouble()
        val y = BlockPos.getY(pos).toDouble()
        val z = BlockPos.getZ(pos).toDouble()
        val shape = BlockMarks.shapes[i]
        if (shape != null) {
            Gizmos.addGizmo(MeshGizmo(shape, Vec3(x, y, z), style))
        } else {
            // Grown a hair past the block so the box's faces do not z-fight with the block's own.
            Gizmos.cuboid(AABB(x, y, z, x + 1, y + 1, z + 1).inflate(INFLATE), style)
        }
    }

    private fun dot(cluster: Cluster, paint: Paint, fade: Int) = spotOf(cluster)?.let { spot ->
        val settings = BlockHighlightConfig.settings
        val blocks = cluster.blocks.size
        Gizmos.addGizmo(
            DotGizmo(
                spot,
                if (cluster.rule.seeThrough) Vec3.ZERO else cluster.aim.face,
                ColorValue.withAlpha(paint.rgb, 0xFF * fade / FADE_STEPS),
                settings.dotSize * (1 + log2(blocks.toDouble()) / GROWTH).coerceAtMost(LARGEST),
                if (cluster.rule.seeThrough) 0.0 else DOT_LIFT,
                if (settings.dotCount) "×$blocks" else null,
            ),
        )
    }

    /** Where the dot of [cluster] goes: in the middle when it is drawn through everything, and where it can be seen if not. */
    private fun spotOf(cluster: Cluster): Vec3? = if (cluster.rule.seeThrough) {
        Vec3.atCenterOf(BlockPos.of(cluster.byCentre[0]))
    } else {
        cluster.aim.spot
    }

    private fun style(paint: Paint, fade: Int): GizmoStyle = paint.styles[fade] ?: run {
        val settings = BlockHighlightConfig.settings
        val stroke = ColorValue.withAlpha(paint.rgb, 0xFF * fade / FADE_STEPS)
        val width = settings.outlineWidth.toFloat()
        val fill = (settings.fillOpacity * 255 * fade / FADE_STEPS).toInt().coerceIn(0, 255)
        val style = if (fill == 0) {
            GizmoStyle.stroke(stroke, width)
        } else {
            GizmoStyle.strokeAndFill(stroke, width, ColorValue.withAlpha(paint.rgb, fill))
        }
        style.also { paint.styles[fade] = it }
    }

    /**
     * How much of its colour a mark keeps at [far] along its rule's range, 0 to 1. Everything in the nearest quarter keeps all
     * of it, and what is at the very end loses [strength].
     */
    fun fadeAt(far: Double, strength: Double): Double =
        1 - strength * ((far - FADE_FROM) / (1 - FADE_FROM)).coerceIn(0.0, 1.0)

    /** The colour a rule draws in this tick, its own or the tab's default, chroma included. */
    fun colorOf(rule: BlockRule): Int {
        val settings = BlockHighlightConfig.settings
        val spec = rule.color.ifBlank { settings.defaultColor }
        return ColorValue.resolve(spec, FALLBACK, settings.chromaSeconds)
    }

    private const val INFLATE = 0.002

    private const val FADE_FROM = 0.25
    private const val FADE_STEPS = 16

    /** A dot is twice the size at 2^[GROWTH] blocks, and never larger than [LARGEST] times. */
    private const val GROWTH = 8.0
    private const val LARGEST = 2.0
    private const val DOT_LIFT = 0.6

    /** A visible colour beats an invisible one when a stored value will not parse. */
    private const val FALLBACK = 0xFF55FFFF.toInt()
}
