package net.trilleo.ring

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.math.PI

/** Which slice a flick lands on, and the pointer clamp. */
class RingGeometryTest {

    @Test
    fun `straight up is slice zero and slices follow clockwise`() {
        assertEquals(0, RingGeometry.sliceAt(0.0, -50.0, 4, 10.0))
        assertEquals(1, RingGeometry.sliceAt(50.0, 0.0, 4, 10.0))
        assertEquals(2, RingGeometry.sliceAt(0.0, 50.0, 4, 10.0))
        assertEquals(3, RingGeometry.sliceAt(-50.0, 0.0, 4, 10.0))
    }

    @Test
    fun `a slice owns the wedge either side of its centre`() {
        // 40 degrees left of vertical is still the top slice of four.
        assertEquals(0, RingGeometry.sliceAt(-32.0, -38.0, 4, 10.0))
        assertEquals(0, RingGeometry.sliceAt(32.0, -38.0, 4, 10.0))
    }

    @Test
    fun `inside the dead zone nothing is picked`() {
        assertEquals(-1, RingGeometry.sliceAt(3.0, -4.0, 6, 10.0))
        assertEquals(-1, RingGeometry.sliceAt(0.0, -50.0, 0, 10.0))
    }

    @Test
    fun `one slice owns the whole ring`() {
        assertEquals(0, RingGeometry.sliceAt(0.0, 50.0, 1, 10.0))
        assertEquals(0, RingGeometry.sliceAt(-50.0, 1.0, 1, 10.0))
    }

    @Test
    fun `angles are clockwise from the top`() {
        assertEquals(0.0, RingGeometry.angleOf(0.0, -1.0), 1e-9)
        assertEquals(PI / 2, RingGeometry.angleOf(1.0, 0.0), 1e-9)
        assertEquals(3 * PI / 2, RingGeometry.angleOf(-1.0, 0.0), 1e-9)
    }

    @Test
    fun `the pointer is clamped onto the circle`() {
        val (x, y) = RingGeometry.clamp(300.0, 400.0, 50.0)
        assertEquals(30.0, x, 1e-9)
        assertEquals(40.0, y, 1e-9)
        assertEquals(3.0 to 4.0, RingGeometry.clamp(3.0, 4.0, 50.0))
    }
}
