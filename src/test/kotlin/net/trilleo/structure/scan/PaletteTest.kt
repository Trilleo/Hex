package net.trilleo.structure.scan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class PaletteTest {

    @Test
    fun `every block belongs to one class, and every name leads back to it`() {
        val ids = Palette.entries.flatMap { it.ids }
        assertEquals(ids.size, ids.toSet().size, ids.groupBy { it }.filter { it.value.size > 1 }.keys.toString())
        assertEquals(Palette.entries.size, Palette.entries.map { it.name }.toSet().size)
        for (entry in Palette.entries) {
            val type = Palette.named(entry.name)!!
            assertEquals(entry.name, Palette.entry(type)!!.name)
            assertTrue(type in 2 until Palette.size)
            for (id in entry.ids) assertEquals(type, Palette.classOf(id))
        }
    }

    @Test
    fun `the ground is one class, ores that look like decoration included`() {
        for (id in listOf("air", "stone", "dirt", "water", "gray_wool", "light_blue_wool", "cyan_terracotta", "prismarine", "polished_diorite")) {
            assertEquals(Palette.PLAIN, Palette.classOf(id), id)
        }
        assertFalse(Palette.isBuilt(Palette.PLAIN))
        assertNull(Palette.entry(Palette.PLAIN))
        assertNull(Palette.entry(Palette.UNKNOWN))
    }

    @Test
    fun `the Hollows are laid out as Hypixel has them`() {
        assertEquals(Zone.CRYSTAL_NUCLEUS, Hollows.zoneAt(513, 106, 551))
        assertEquals(Zone.JUNGLE, Hollows.zoneAt(300, 100, 300))
        assertEquals(Zone.MITHRIL_DEPOSITS, Hollows.zoneAt(700, 100, 300))
        assertEquals(Zone.GOBLIN_HOLDOUT, Hollows.zoneAt(300, 100, 700))
        assertEquals(Zone.PRECURSOR_REMNANTS, Hollows.zoneAt(700, 100, 700))
        assertEquals(Zone.MAGMA_FIELDS, Hollows.zoneAt(700, 40, 700))
        assertEquals(0, Hollows.columnIndex(202 shr 4, 202 shr 4))
        assertEquals(Hollows.CHUNKS * Hollows.CHUNKS - 1, Hollows.columnIndex(823 shr 4, 823 shr 4))
        assertEquals(-1, Hollows.columnIndex(0, 40))
    }
}
