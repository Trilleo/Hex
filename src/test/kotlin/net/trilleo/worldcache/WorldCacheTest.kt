package net.trilleo.worldcache

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class WorldCacheTest {

    private fun uniform(value: Int) = ByteArray(SectionStore.SECTION_BLOCKS) { value.toByte() }

    @Test
    fun `section keys round-trip negative coordinates`() {
        for ((x, y, z) in listOf(Triple(0, 0, 0), Triple(-1, -4, -1), Triple(51, 3, -52), Triple(-2_000_000, 19, 1_999_999))) {
            val key = SectionStore.keyOf(x, y, z)
            assertEquals(x, SectionStore.sectionX(key))
            assertEquals(y, SectionStore.sectionY(key))
            assertEquals(z, SectionStore.sectionZ(key))
        }
    }

    @Test
    fun `unknown until a section is stored, and a lone block write does not invent one`() {
        val store = SectionStore()
        assertEquals(BlockGrid.UNKNOWN, store.classAt(5, 5, 5))
        assertFalse(store.set(5, 5, 5, 2))
        assertEquals(BlockGrid.UNKNOWN, store.classAt(5, 5, 5))
    }

    @Test
    fun `a uniform section is folded to one byte and expands on a differing write`() {
        val store = SectionStore()
        store.putSection(-1, 2, 0, uniform(2))
        assertEquals(1L, store.approximateBytes)
        assertEquals(2, store.classAt(-16, 32, 0))
        assertEquals(2, store.classAt(-1, 47, 15))

        assertFalse(store.set(-3, 40, 7, 2), "same value is no change")
        assertTrue(store.set(-3, 40, 7, 9))
        assertEquals(SectionStore.SECTION_BLOCKS.toLong(), store.approximateBytes)
        assertEquals(9, store.classAt(-3, 40, 7))
        assertEquals(2, store.classAt(-4, 40, 7))
    }

    @Test
    fun `classes above 127 read back unsigned`() {
        val store = SectionStore()
        store.putSection(0, 0, 0, uniform(200))
        assertEquals(200, store.classAt(1, 1, 1))
    }

    @Test
    fun `a cache file round-trips`() {
        val mixed = uniform(2).also { it[17] = 5 }
        val file = CacheFile(
            "scatha", 3, "crystal hollows", "mini42B", 1234L,
            mapOf(SectionStore.keyOf(1, 2, 3) to byteArrayOf(1), SectionStore.keyOf(-4, 0, 9) to mixed),
        )
        val bytes = ByteArrayOutputStream().also { file.write(it) }.toByteArray()
        val read = CacheFile.read(ByteArrayInputStream(bytes))
        assertEquals("scatha", read.layerId)
        assertEquals(3, read.layerVersion)
        assertEquals("crystal hollows", read.island)
        assertEquals("mini42B", read.server)
        assertEquals(1234L, read.savedAtMillis)
        assertArrayEquals(byteArrayOf(1), read.sections[SectionStore.keyOf(1, 2, 3)])
        assertArrayEquals(mixed, read.sections[SectionStore.keyOf(-4, 0, 9)])
    }

    @Test
    fun `a file that is not a cache is refused`() {
        val junk = ByteArrayOutputStream().also {
            java.util.zip.GZIPOutputStream(it).use { gz -> gz.write(ByteArray(64) { 7 }) }
        }.toByteArray()
        val failed = runCatching { CacheFile.read(ByteArrayInputStream(junk)) }.isFailure
        assertTrue(failed)
    }

    private val open = { c: Int -> c == 1 }

    @Test
    fun `mining since the save is the same lobby`() {
        val check = LobbyCheck(open)
        val saved = uniform(2)
        val live = uniform(2).also { for (i in 0 until 500) it[i] = 1 } // a tunnel dug since
        check.compare(saved, live)
        check.compare(saved, live)
        check.compare(saved, live)
        assertEquals(true, check.verdict())
    }

    @Test
    fun `filled-in space or moved gemstones is a different lobby`() {
        val check = LobbyCheck(open)
        val saved = uniform(2).also { for (i in 0 until 400) it[i] = 1 }
        val live = uniform(2).also { for (i in 4000 until 4096) it[i] = 4 }
        check.compare(saved, live)
        check.compare(saved, live)
        check.compare(saved, live)
        assertEquals(false, check.verdict())
    }

    @Test
    fun `too little evidence gives no verdict`() {
        val check = LobbyCheck(open)
        check.compare(uniform(1), uniform(1))
        assertNull(check.verdict())
    }
}
