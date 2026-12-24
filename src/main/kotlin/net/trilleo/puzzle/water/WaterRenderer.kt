package net.trilleo.puzzle.water

import net.minecraft.client.Minecraft
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.gizmos.TextGizmo
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.trilleo.color.ColorValue
import net.trilleo.puzzle.PuzzleConfig
import net.trilleo.skyblock.ServerClock
import java.util.*

/**
 * Marks the levers: which to click, which is next, and how long until then.
 *
 * Emitted every tick as gizmos, like the mod's other world drawing. Drawn on top of everything, because the player
 * turns between levers on opposite walls and must be able to find the next one at a glance. The levers themselves are
 * in plain sight, so nothing is shown that could not be seen anyway.
 */
object WaterRenderer {

    fun tick(client: Minecraft) {
        val session = WaterRoom.session ?: return
        val guide = session.guide ?: return
        if (client.level == null || guide.steps.isEmpty()) return
        val s = PuzzleConfig.settings
        val now = ServerClock.now
        val ready = color(s.readyColor, DEFAULT_READY)
        val wait = color(s.waitColor, DEFAULT_WAIT)
        val later = color(s.laterColor, DEFAULT_LATER)

        val shown = guide.steps.take(maxOf(s.upcoming, guide.setup))
        val labels = LinkedHashMap<WaterLever, ArrayList<String>>()
        val colors = HashMap<WaterLever, Int>()
        shown.forEachIndexed { i, step ->
            val open = i < maxOf(guide.setup, 1)
            labels.getOrPut(step.lever) { ArrayList() } += label(step, i, open, now)
            // A lever that comes up twice keeps the colour of its first turn.
            colors.putIfAbsent(step.lever, if (!open) later else if (step.at <= now) ready else wait)
        }

        client.collectPerTickGizmos().use {
            for ((lever, texts) in labels) {
                val color = colors.getValue(lever)
                val pos = session.posOf(lever)
                val style = GizmoStyle.strokeAndFill(opaque(color), STROKE, ColorValue.withAlpha(color, FILL_ALPHA))
                Gizmos.cuboid(AABB(pos).deflate(INSET), style).setAlwaysOnTop()
                Gizmos.billboardText(
                    texts.joinToString(" · "),
                    Vec3(pos.x + 0.5, pos.y + LABEL_LIFT, pos.z + 0.5),
                    TextGizmo.Style.forColorAndCentered(opaque(color)).withScale(LABEL_SCALE),
                ).setAlwaysOnTop()
            }
            // Not between levers that can be set in any order: there is no "after" among those.
            if (s.showRoute && guide.setup <= 1 && shown.size > 1 && shown[0].lever != shown[1].lever) {
                Gizmos.line(centre(session, shown[0].lever), centre(session, shown[1].lever), opaque(later), ROUTE_WIDTH)
                    .setAlwaysOnTop()
            }
        }
    }

    private fun label(step: WaterStep, index: Int, open: Boolean, now: Int): String = when {
        open && step.at <= now -> Component.translatable("hex.puzzles.water.click").string
        step.at == WaterStep.LATER -> "${index + 1}"
        open -> seconds(step.at - now)
        else -> "${index + 1}: ${seconds(step.at - now)}"
    }

    /** Never below zero: a later step that is overdue still has to wait for the one before it. */
    fun seconds(ticks: Int): String =
        String.format(Locale.ROOT, "%.1fs", maxOf(ticks, 0) / WaterRoom.TICKS_PER_SECOND)

    private fun centre(session: WaterRoom.Session, lever: WaterLever): Vec3 = Vec3.atCenterOf(session.posOf(lever))

    private fun color(spec: String, fallback: Int): Int =
        ColorValue.resolve(spec, fallback, PuzzleConfig.settings.chromaSeconds)

    private fun opaque(color: Int): Int = ColorValue.withAlpha(color, 0xFF)

    private const val INSET = 0.12
    private const val STROKE = 3f
    private const val FILL_ALPHA = 0x50
    private const val ROUTE_WIDTH = 2.5f
    private const val LABEL_LIFT = 1.25
    private const val LABEL_SCALE = 0.55f

    private const val DEFAULT_READY = 0xFF55FF55.toInt()
    private const val DEFAULT_WAIT = 0xFFFFAA00.toInt()
    private const val DEFAULT_LATER = 0xFFAAAAAA.toInt()
}
