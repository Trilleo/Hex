package net.trilleo.scatha

import net.minecraft.client.Minecraft
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.gizmos.TextGizmo
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.trilleo.color.ColorValue
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Draws what [ScathaPlanner] decided: the suggested tunnel, the rest of the one being dug, a beam over where the
 * next one starts, and the gemstones in the way.
 *
 * Built on the game's gizmo shapes and emitted every tick, like [net.trilleo.blockhighlight.BlockHighlightRenderer]
 * and [net.trilleo.region.RegionRenderer]. Everything here is **drawn through walls**: a tunnel that has not been
 * dug yet is inside solid rock, and an outline hidden by that rock would show nothing.
 */
object ScathaRenderer {

    fun tick(client: Minecraft) {
        if (!ScathaPlanner.live() || client.level == null) return
        val s = ScathaConfig.settings
        val path = color(s.pathColor, DEFAULT_PATH)
        val beacon = color(s.beaconColor, DEFAULT_BEACON)
        val gem = color(s.gemColor, DEFAULT_GEM)
        val gemStyle = GizmoStyle.strokeAndFill(opaque(gem), GEM_STROKE, ColorValue.withAlpha(gem, GEM_FILL_ALPHA))

        client.collectPerTickGizmos().use {
            val target = ScathaPlanner.target
            val digging = ScathaPlanner.digging

            if (s.showPath) {
                target?.let { t ->
                    outline(t, 1, path)
                    t.gems.forEach { marker(it, gemStyle) }
                }
                digging?.let { t ->
                    // Only what is left, so the outline shrinks toward the end as the player digs.
                    val from = (ScathaPlanner.progress + 1).coerceAtMost(t.length)
                    outline(t, from, path, connector = false)
                    t.gems.forEach { packed ->
                        val along = t.alongTunnel(TunnelSearch.unpackX(packed), TunnelSearch.unpackZ(packed))
                        if (along >= from) marker(packed, gemStyle)
                    }
                }
            }

            if (s.showBeacon) target?.let { beam(client, it, beacon) }

            if (s.markGemsAhead) {
                val ahead = ScathaPlanner.gemsAhead
                for (i in 0 until ScathaPlanner.gemsAheadCount) marker(ahead[i], gemStyle)
            }
        }
    }

    /** The tunnel from block [from] along to its end, as one long 1×2 box, plus its connector. */
    private fun outline(t: Tunnel, from: Int, color: Int, connector: Boolean = true) {
        val style = GizmoStyle.stroke(opaque(color), PATH_STROKE)
        val ax = t.originX + t.heading.dx * from
        val az = t.originZ + t.heading.dz * from
        Gizmos.cuboid(box(ax, az, t.endX, t.endZ, t.y), style).setAlwaysOnTop()

        val side = t.connectorHeading
        if (connector && side != null && t.connector > 0) {
            val sx = t.entryX + side.dx
            val sz = t.entryZ + side.dz
            Gizmos.cuboid(box(sx, sz, t.originX, t.originZ, t.y), GizmoStyle.stroke(opaque(color), CONNECTOR_STROKE))
                .setAlwaysOnTop()
        }
    }

    private fun box(x1: Int, z1: Int, x2: Int, z2: Int, y: Int): AABB = AABB(
        min(x1, x2) - INFLATE,
        y - INFLATE,
        min(z1, z2) - INFLATE,
        max(x1, x2) + 1 + INFLATE,
        y + 2 + INFLATE,
        max(z1, z2) + 1 + INFLATE,
    )

    private fun marker(packed: Long, style: GizmoStyle) {
        val x = TunnelSearch.unpackX(packed).toDouble()
        val y = TunnelSearch.unpackY(packed).toDouble()
        val z = TunnelSearch.unpackZ(packed).toDouble()
        Gizmos.cuboid(AABB(x + GEM_INSET, y + GEM_INSET, z + GEM_INSET, x + 1 - GEM_INSET, y + 1 - GEM_INSET, z + 1 - GEM_INSET), style)
            .setAlwaysOnTop()
    }

    /** A tall line straight up from where the next tunnel starts, and a label with the distance and gem count. */
    private fun beam(client: Minecraft, t: Tunnel, color: Int) {
        val player = client.player ?: return
        val x = t.originX + 0.5
        val z = t.originZ + 0.5
        Gizmos.line(Vec3(x, t.y.toDouble(), z), Vec3(x, t.y + BEAM_HEIGHT, z), opaque(color), BEAM_WIDTH)
            .setAlwaysOnTop()

        val dx = x - player.x
        val dy = t.y - player.y
        val dz = z - player.z
        val distance = Math.round(sqrt(dx * dx + dy * dy + dz * dz))
        val label = Component.translatable("hex.scatha.label", distance, t.gems.size).string
        Gizmos.billboardText(label, Vec3(x, t.y + LABEL_LIFT, z), TextGizmo.Style.whiteAndCentered()).setAlwaysOnTop()
    }

    private fun color(spec: String, fallback: Int): Int =
        ColorValue.resolve(spec, fallback, ScathaConfig.settings.chromaSeconds)

    private fun opaque(color: Int): Int = ColorValue.withAlpha(color, 0xFF)

    private const val INFLATE = 0.01
    private const val GEM_INSET = 0.08
    private const val GEM_FILL_ALPHA = 0x60
    private const val PATH_STROKE = 3f
    private const val CONNECTOR_STROKE = 2f
    private const val GEM_STROKE = 2.5f
    private const val BEAM_WIDTH = 4f
    private const val BEAM_HEIGHT = 48.0
    private const val LABEL_LIFT = 2.6

    private const val DEFAULT_PATH = 0xFF55FFFF.toInt()
    private const val DEFAULT_BEACON = 0xFFFFAA00.toInt()
    private const val DEFAULT_GEM = 0xFFFF5555.toInt()
}
