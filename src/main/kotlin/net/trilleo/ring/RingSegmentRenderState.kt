package net.trilleo.ring

import com.mojang.blaze3d.vertex.VertexConsumer
import com.mojang.renderpearl.api.pipeline.RenderPipeline
import net.minecraft.client.gui.navigation.ScreenRectangle
import net.minecraft.client.gui.render.TextureSetup
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.renderer.state.gui.GuiElementRenderState
import org.joml.Matrix3x2f
import org.joml.Matrix3x2fc
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * One filled piece of a ring — the area between two radii and two angles — handed to the GUI renderer as quads.
 *
 * The GUI toolkit only draws axis-aligned rectangles, and a ring built from those has either visible steps or
 * overlapping translucent strips that darken where they cross. Submitting the shape directly gives clean edges
 * and an even fill, through the same pipeline [net.minecraft.client.gui.GuiGraphicsExtractor.fill] uses, so it
 * sorts and blends exactly as a vanilla rectangle would.
 *
 * Angles are clockwise from straight up, the convention [RingGeometry] uses.
 */
class RingSegmentRenderState(
    pose: Matrix3x2fc,
    private val cx: Float,
    private val cy: Float,
    private val inner: Float,
    private val outer: Float,
    private val from: Double,
    private val to: Double,
    private val color: Int,
    private val scissor: ScreenRectangle?,
) : GuiElementRenderState {

    /** A copy: the extractor's pose stack is mutated after this is submitted, and drawing happens later. */
    private val pose: Matrix3x2f = Matrix3x2f(pose)

    private val bounds: ScreenRectangle = ScreenRectangle(
        (cx - outer).toInt() - 1,
        (cy - outer).toInt() - 1,
        (outer * 2).toInt() + 2,
        (outer * 2).toInt() + 2,
    ).transformMaxBounds(this.pose).let { if (scissor != null) it.intersection(scissor) ?: it else it }

    override fun buildVertices(consumer: VertexConsumer) {
        // A step of at most ~5 degrees keeps the arc round at any radius this ring is offered at.
        val steps = ceil((to - from) / STEP).toInt().coerceAtLeast(1)
        for (i in 0 until steps) {
            val a0 = from + (to - from) * i / steps
            val a1 = from + (to - from) * (i + 1) / steps
            // Clockwise from up in screen space: x = sin, y = -cos. The winding below matches the one vanilla's
            // rectangles use (inner-start, outer-start, outer-end, inner-end runs the same way round).
            vertex(consumer, a0, inner)
            vertex(consumer, a1, inner)
            vertex(consumer, a1, outer)
            vertex(consumer, a0, outer)
        }
    }

    private fun vertex(consumer: VertexConsumer, angle: Double, radius: Float) {
        val x = cx + (sin(angle) * radius).toFloat()
        val y = cy - (cos(angle) * radius).toFloat()
        consumer.addVertexWith2DPose(pose, x, y).setColor(color)
    }

    override fun pipeline(): RenderPipeline = RenderPipelines.GUI

    override fun textureSetup(): TextureSetup = TextureSetup.noTexture()

    override fun scissorArea(): ScreenRectangle? = scissor

    override fun bounds(): ScreenRectangle = bounds

    private companion object {
        const val STEP = Math.PI / 36
    }
}
