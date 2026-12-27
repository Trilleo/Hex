package net.trilleo.blockhighlight

import net.minecraft.client.Minecraft
import net.minecraft.gizmos.Gizmo
import net.minecraft.gizmos.GizmoPrimitives
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.TextGizmo
import net.minecraft.world.phys.Vec3
import net.trilleo.blockhighlight.cluster.Mesh
import net.trilleo.color.ColorValue
import org.joml.Vector3f
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Draws [mesh] with its corner at [origin]. */
class MeshGizmo(private val mesh: Mesh, private val origin: Vec3, private val style: GizmoStyle) : Gizmo {

    override fun emit(primitives: GizmoPrimitives, alphaMultiplier: Float) {
        if (style.hasFill()) {
            val color = style.multipliedFill(alphaMultiplier)
            val faces = mesh.faces
            for (i in faces.indices step 4) {
                primitives.addQuad(at(faces[i]), at(faces[i + 1]), at(faces[i + 2]), at(faces[i + 3]), color)
            }
        }
        if (style.hasStroke()) {
            val color = style.multipliedStroke(alphaMultiplier)
            val lines = mesh.lines
            for (i in lines.indices step 2) {
                primitives.addLine(at(lines[i]), at(lines[i + 1]), color, style.strokeWidth())
            }
        }
    }

    private fun at(point: Vec3): Vec3 = if (origin === Vec3.ZERO) point else point.add(origin)
}

/**
 * A round dot that faces the player and looks the same size from far away as from near, with a [label] above it.
 *
 * Gizmos are asked for their shapes once per frame, after the camera has moved, which is why the dot can be turned here and
 * does not lag behind as one placed by the tick would.
 *
 * @property face the way the surface under [spot] looks, or zero when there is none. The dot is held up from it just enough to
 *   rest on it, or the ground would cover the lower half of a dot seen from far away.
 * @property lift how far the dot is brought forward from [spot], in blocks. Without it, blocks that stick out of the vein
 *   would cut into the dot.
 */
class DotGizmo(
    private val spot: Vec3,
    private val face: Vec3,
    private val color: Int,
    private val size: Double,
    private val lift: Double,
    private val label: String?,
) : Gizmo {

    override fun emit(primitives: GizmoPrimitives, alphaMultiplier: Float) {
        val camera = Minecraft.getInstance().gameRenderer.gameRenderState().levelRenderState.cameraRenderState
        val toCamera = camera.pos.subtract(spot)
        val distance = toCamera.length()
        if (!camera.initialized || distance < CLOSEST) return
        val forward = toCamera.scale(1 / distance)
        val right = Vec3(camera.orientation.transform(Vector3f(1f, 0f, 0f)))
        val up = Vec3(camera.orientation.transform(Vector3f(0f, 1f, 0f)))

        val alpha = ((color ushr 24) * alphaMultiplier).toInt()
        val fill = ColorValue.withAlpha(color, alpha)
        val edge = ColorValue.withAlpha(EDGE, alpha)
        val scale = max(distance, NEAR)
        val radius = scale * RADIUS * size
        val rim = radius + scale * RIM
        val tilt = face.dot(forward)
        val centre = spot.add(face.scale(rim * sqrt(max(0.0, 1 - tilt * tilt)))).add(forward.scale(min(lift, distance / 4)))
        val inner = circle(centre, right, up, radius)
        val outer = circle(centre, right, up, rim)
        for (i in 1 until CORNERS - 1 step 2) primitives.addQuad(inner[0], inner[i], inner[i + 1], inner[i + 2], fill)
        // Around the dot rather than behind it, where it would darken one that is faded.
        for (i in 0 until CORNERS) {
            val next = (i + 1) % CORNERS
            primitives.addQuad(inner[i], outer[i], outer[next], inner[next], edge)
        }

        if (label == null) return
        val text = (scale * TEXT).toFloat()
        val pixel = text * PIXEL
        val top = centre.add(up.scale(rim + pixel * TEXT_HEIGHT))
        // Drawn twice, as the game does for text on the screen: a shadow is what keeps it readable on a bright wall.
        val shadow = top.add(right.scale(pixel)).subtract(up.scale(pixel))
        primitives.addText(shadow, label, TextGizmo.Style.forColorAndCentered(edge).withScale(text))
        primitives.addText(
            top.add(forward.scale(distance * STEP)),
            label,
            TextGizmo.Style.forColorAndCentered(ColorValue.withAlpha(WHITE, alpha)).withScale(text),
        )
    }

    private fun circle(centre: Vec3, right: Vec3, up: Vec3, radius: Double): Array<Vec3> =
        Array(CORNERS) { centre.add(right.scale(COS[it] * radius)).add(up.scale(SIN[it] * radius)) }

    private companion object {
        const val CORNERS = 16
        val COS = DoubleArray(CORNERS) { cos(2 * PI * it / CORNERS) }
        val SIN = DoubleArray(CORNERS) { sin(2 * PI * it / CORNERS) }

        /** A dark rim, so that a dot is seen on a wall of its own colour. */
        const val EDGE = 0xFF101010.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()

        /** Sizes are for each block of distance, so that they come out the same on the screen. */
        const val RADIUS = 0.009
        const val RIM = 0.003
        const val TEXT = 0.045

        /** How much nearer than its shadow the text is, so that the two are always drawn in this order. */
        const val STEP = 0.004

        /** One pixel of the font at a scale of 1, in blocks. */
        const val PIXEL = 1 / 16.0
        const val TEXT_HEIGHT = 9.0

        /** Nearer than this a dot grows like anything else does. */
        const val NEAR = 8.0
        const val CLOSEST = 0.05
    }
}
