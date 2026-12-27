package net.trilleo.structure.scan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LedgerTest {

    private fun sighting(kind: StructureKind, x: Int, z: Int, weight: Int = 1, lasting: Boolean = true) =
        Sighting(Subject.Known(kind), Spot(x, 100, z), weight, lasting)

    private fun unknown(x: Int, z: Int) = Sighting(Subject.Unknown, Spot(x, 100, z), 100, lasting = false)

    @Test
    fun `a structure is new once`() {
        val ledger = Ledger()
        val seen = listOf(sighting(StructureKind.ODAWA, 300, 300))
        assertEquals(1, ledger.see(seen).size)
        assertEquals(0, ledger.see(seen).size)
        assertEquals(1, ledger.finds.size)
    }

    @Test
    fun `whoever lives there confirms it, and marks the exact spot when they stay put`() {
        val ledger = Ledger()
        ledger.see(listOf(sighting(StructureKind.ODAWA, 300, 300)))
        val find = ledger.finds.single()
        assertFalse(find.confirmed)

        assertNull(ledger.meet(StructureKind.ODAWA, Spot(310, 98, 305), Source.RESIDENT))
        assertTrue(find.confirmed)
        assertEquals(Spot(310, 98, 305), find.spot)

        ledger.see(listOf(sighting(StructureKind.ODAWA, 300, 300)))
        assertEquals(Spot(310, 98, 305), find.spot, "blocks do not outrank a resident")
        assertSame(find, ledger.finds.single())
    }

    @Test
    fun `one who roams does not drag the mark around, and is replaced by the blocks`() {
        val ledger = Ledger()
        assertNotNull(ledger.meet(StructureKind.KEY_GUARDIAN, Spot(300, 100, 300), Source.ROAMER))
        assertNull(ledger.meet(StructureKind.KEY_GUARDIAN, Spot(306, 100, 300), Source.ROAMER))
        assertEquals(Spot(300, 100, 300), ledger.finds.single().spot)
        assertEquals(0, ledger.see(listOf(sighting(StructureKind.KEY_GUARDIAN, 310, 305))).size)
        assertEquals(Spot(310, 100, 305), ledger.finds.single().spot)
        assertTrue(ledger.finds.single().confirmed)
    }

    @Test
    fun `there are never more than a lobby can have, and the best supported win`() {
        val ledger = Ledger()
        ledger.see(
            listOf(
                sighting(StructureKind.KEY_GUARDIAN, 220, 220, weight = 1),
                sighting(StructureKind.KEY_GUARDIAN, 300, 300, weight = 5),
                sighting(StructureKind.KEY_GUARDIAN, 400, 400, weight = 3),
            ),
        )
        assertEquals(setOf(300, 400), ledger.finds.map { it.spot.x }.toSet())
    }

    @Test
    fun `a mob in a place of its own unseats a sighting that was never confirmed`() {
        val ledger = Ledger()
        ledger.see(listOf(sighting(StructureKind.CORLEONE, 600, 200), sighting(StructureKind.CORLEONE, 700, 300)))
        assertNotNull(ledger.meet(StructureKind.CORLEONE, Spot(800, 100, 450), Source.ROAMER))
        assertEquals(2, ledger.finds.size)
        assertTrue(ledger.finds.any { it.spot.x == 800 })

        ledger.finds.forEach { it.confirmed = true }
        assertNull(ledger.meet(StructureKind.CORLEONE, Spot(550, 100, 100), Source.ROAMER), "both are certain by now")
    }

    @Test
    fun `where a lobby has one, two spots are the same one`() {
        val ledger = Ledger()
        assertNotNull(ledger.meet(StructureKind.JUNGLE_TEMPLE, Spot(300, 80, 300), Source.AREA))
        assertEquals(0, ledger.see(listOf(sighting(StructureKind.JUNGLE_TEMPLE, 420, 420))).size)
        assertEquals(Spot(420, 100, 420), ledger.finds.single().spot)
    }

    @Test
    fun `a signature stays when its blocks go, a mined out grotto does not unless the player was there`() {
        val ledger = Ledger()
        ledger.see(
            listOf(
                sighting(StructureKind.XALX, 300, 700),
                sighting(StructureKind.FAIRY_GROTTO, 300, 300, lasting = false),
                sighting(StructureKind.FAIRY_GROTTO, 700, 300, lasting = false),
            ),
        )
        assertEquals(1, ledger.arrive(Spot(702, 101, 300)).size)
        assertEquals(0, ledger.arrive(Spot(702, 101, 300)).size, "only the first time")
        ledger.see(emptyList())
        assertEquals(setOf(300, 700), ledger.finds.map { it.spot.x }.toSet())
        assertEquals(2, ledger.finds.size)
    }

    @Test
    fun `an unknown structure gives way to a name`() {
        val ledger = Ledger()
        assertEquals(1, ledger.see(listOf(unknown(300, 300))).size)
        ledger.meet(StructureKind.ODAWA, Spot(310, 100, 300), Source.RESIDENT)
        assertEquals(listOf<Subject>(Subject.Known(StructureKind.ODAWA)), ledger.finds.map { it.subject })
        assertEquals(0, ledger.see(listOf(unknown(300, 300))).size, "and does not come back")
        assertEquals(1, ledger.claimed().size)
    }

    @Test
    fun `coming back to a lobby brings back where the player had been`() {
        val before = Ledger()
        before.see(listOf(sighting(StructureKind.ODAWA, 300, 300), sighting(StructureKind.XALX, 300, 700)))
        before.meet(StructureKind.THREE_BEARS, Spot(400, 100, 800), Source.RESIDENT)
        before.arrive(Spot(300, 100, 300))
        before.finds.first { it.subject == Subject.Known(StructureKind.XALX) }.hidden = true

        val now = Ledger()
        now.see(listOf(sighting(StructureKind.ODAWA, 300, 300), sighting(StructureKind.XALX, 300, 700)))
        now.recall(before)
        assertEquals(3, now.finds.size)
        assertTrue(now.finds.first { it.subject == Subject.Known(StructureKind.ODAWA) }.visited)
        assertTrue(now.finds.first { it.subject == Subject.Known(StructureKind.XALX) }.hidden)
        assertEquals(3, now.finds.map { it.id }.toSet().size, "every find keeps a number of its own")
    }

    @Test
    fun `naming an unknown structure replaces it`() {
        val ledger = Ledger()
        ledger.see(listOf(unknown(300, 300)))
        ledger.adopt(Subject.Taught("a"), Spot(302, 100, 300))
        val find = ledger.finds.single()
        assertEquals(Subject.Taught("a"), find.subject)
        assertTrue(find.visited && find.confirmed)
        ledger.see(listOf(Sighting(Subject.Taught("a"), Spot(302, 100, 300), 1, lasting = false)))
        assertSame(find, ledger.finds.single())
        ledger.forget(Subject.Taught("a"))
        assertTrue(ledger.finds.isEmpty())
    }
}
