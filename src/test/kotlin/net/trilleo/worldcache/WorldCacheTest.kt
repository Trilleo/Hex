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
        val check = LobbyCheck(isOpen = open)
        val saved = uniform(2)
        val live = uniform(2).also { for (i in 0 until 500) it[i] = 1 } // a tunnel dug since
        check.compare(saved, live)
        check.compare(saved, live)
        check.compare(saved, live)
        assertEquals(true, check.verdict())
    }

    @Test
    fun `filled-in space or moved gemstones is a different lobby`() {
        val check = LobbyCheck(isOpen = open)
        val saved = uniform(2).also { for (i in 0 until 400) it[i] = 1 }
        val live = uniform(2).also { for (i in 4000 until 4096) it[i] = 4 }
        check.compare(saved, live)
        check.compare(saved, live)
        check.compare(saved, live)
        assertEquals(false, check.verdict())
    }

    @Test
    fun `too little evidence gives no verdict`() {
        val check = LobbyCheck(isOpen = open)
        check.compare(uniform(1), uniform(1))
        assertNull(check.verdict())
    }

    @Test
    fun `a layer of rare blocks can ask for less evidence and allow more differences`() {
        val open = { c: Int -> c == 1 }
        fun section(from: Int, count: Int) = ByteArray(SectionStore.SECTION_BLOCKS) { if (it in from until from + count) 7 else 1 }

        val same = LobbyCheck(minCompared = 1024, maxMismatch = 0.1, isOpen = open)
        same.compare(section(0, 500), section(0, 500))
        assertNull(same.verdict(), "too little so far")
        same.compare(section(0, 600), section(0, 590))
        assertEquals(true, same.verdict())

        val other = LobbyCheck(minCompared = 1024, maxMismatch = 0.1, isOpen = open)
        other.compare(section(0, 600), section(2000, 600))
        assertEquals(false, other.verdict(), "as much appeared as went away")
    }

    @Test
    fun `a layer of rare blocks does not take a structure that is missing for one that was mined`() {
        fun section(count: Int) = ByteArray(SectionStore.SECTION_BLOCKS) { if (it < count) 7 else 1 }
        fun check() = LobbyCheck(minCompared = 1024, maxMismatch = 0.1, maxMined = 0.25) { it == 1 }

        val elsewhere = check()
        elsewhere.compare(section(2000), section(0))
        assertNull(elsewhere.verdict(), "all gone, but it may have been mined out")
        repeat(4) { elsewhere.compare(section(2000), section(0)) }
        assertEquals(false, elsewhere.verdict(), "gone everywhere")

        val minedOut = check()
        minedOut.compare(section(2000), section(0))
        repeat(4) { minedOut.compare(section(2000), section(2000)) }
        assertEquals(true, minedOut.verdict(), "one place mined out, the rest as it was")
    }

    private fun view(trackChanges: Boolean) = CacheView(
        CacheLayer(
            id = "test", version = 1, minY = 0, maxY = 15, persist = false, active = { true }, isOpen = { it == 1 },
            classify = { 1 }, trackChanges = trackChanges,
        ),
        SectionStore(),
    )

    @Test
    fun `a view hands out each changed section once, and only when asked to keep track`() {
        val view = view(trackChanges = true)
        view.touch(5)
        view.touch(5)
        view.touch(7)
        assertEquals(setOf(5L, 7L), view.takeChanged().toSet())
        assertEquals(0, view.takeChanged().size)

        val other = view(trackChanges = false)
        other.touch(5)
        assertEquals(0, other.takeChanged().size)
    }

    @Test
    fun `saved sections are not trusted until the lobby has proved to be the same`() {
        val view = view(trackChanges = true)
        view.fromDisk.add(5)
        assertFalse(view.trusted(5))
        assertTrue(view.trusted(7), "read on this visit")
        view.sameLobby = true
        assertTrue(view.trusted(5))

        view.touch(5)
        val generation = view.generation
        view.forget()
        assertEquals(generation + 1, view.generation)
        assertNull(view.sameLobby)
        assertTrue(view.trusted(5))
        assertEquals(0, view.takeChanged().size)
    }
}
