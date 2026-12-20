package net.trilleo.ring

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.hypot

/**
 * The ring's angles, kept free of any Minecraft type so they can be tested on their own.
 *
 * Every angle here is measured in radians **clockwise from straight up**, in screen coordinates where `y` grows
 * downwards. Slice 0 is centred on the top, and the rest follow clockwise, which is the order the editor lists
 * them in — so "the first slice" is always the one at twelve o'clock.
 */
object RingGeometry {

    private const val TAU = 2.0 * PI

    /** The angle of the point ([x], [y]) relative to the centre, in `[0, 2π)`. */
    fun angleOf(x: Double, y: Double): Double {
        val a = atan2(x, -y)
        return if (a < 0) a + TAU else a
    }

    /** The angle at the middle of slice [index] of [count]. */
    fun centreOf(index: Int, count: Int): Double = TAU * index / count

    /**
     * The slice the pointer at ([x], [y]) is over, or -1 when it is inside [deadZone] or there are no slices.
     *
     * Each slice owns the wedge centred on [centreOf], so with four slices the top one owns everything from
     * -45° to 45°: a flick roughly upwards picks it, whichever side of vertical it lands.
     */
    fun sliceAt(x: Double, y: Double, count: Int, deadZone: Double): Int {
        if (count <= 0) return -1
        if (hypot(x, y) < deadZone) return -1
        val span = TAU / count
        val shifted = (angleOf(x, y) + span / 2) % TAU
        return floor(shifted / span).toInt().coerceIn(0, count - 1)
    }

    /**
     * Pulls ([x], [y]) back onto a circle of [radius] if it has gone past it, so the pointer never wanders off
     * where moving back takes as long as moving out did.
     */
    fun clamp(x: Double, y: Double, radius: Double): Pair<Double, Double> {
        val d = hypot(x, y)
        if (d <= radius || d == 0.0) return x to y
        val k = radius / d
        return x * k to y * k
    }
}
