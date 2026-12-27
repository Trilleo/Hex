package net.trilleo.worldcache

import java.util.concurrent.ConcurrentHashMap

/**
 * The blocks of one cache layer, held as one byte per block in 16³ sections.
 *
 * ### Shape
 *
 * A section is 4096 bytes, indexed `(y * 16 + z) * 16 + x` in section-local coordinates — or, when every block in
 * it has the same class, a single byte. Most of a mining island's sections are solid stone or solid bedrock, so the
 * uniform form is what keeps a whole Crystal Hollows floor in a few megabytes rather than tens of them. A uniform
 * section is expanded on its first differing write.
 *
 * ### Threads
 *
 * Written on the client thread only. Read from anywhere: the map is concurrent, and a section's bytes are replaced
 * wholesale when one expands, so a reader on a worker thread sees either the old answer or the new one — never a
 * torn one. That is what lets a feature run a search off the client thread straight against the live cache.
 *
 * Pure Kotlin with no Minecraft types, so it is unit tested directly.
 */
class SectionStore : SectionGrid {

    private val sections = ConcurrentHashMap<Long, ByteArray>()

    /** How many sections hold a record. */
    val sectionCount: Int get() = sections.size

    /** Roughly how many bytes the records take, not counting the map's own overhead. */
    val approximateBytes: Long get() = sections.values.sumOf { it.size.toLong() }

    override fun classAt(x: Int, y: Int, z: Int): Int {
        val section = sections[keyOf(x shr 4, y shr 4, z shr 4)] ?: return BlockGrid.UNKNOWN
        return if (section.size == 1) section[0].toInt() and 0xFF else section[indexOf(x, y, z)].toInt() and 0xFF
    }

    /** Whether the section holding x, y, z has a record. */
    fun knows(x: Int, y: Int, z: Int): Boolean = sections.containsKey(keyOf(x shr 4, y shr 4, z shr 4))

    /**
     * Records one block's class. Does nothing when the section has no record yet: a single block is not a section,
     * and inventing the other 4095 as unknown would make the section look seen when it was not.
     */
    fun set(x: Int, y: Int, z: Int, value: Int): Boolean {
        val key = keyOf(x shr 4, y shr 4, z shr 4)
        val section = sections[key] ?: return false
        val byte = value.toByte()
        if (section.size == 1) {
            if (section[0] == byte) return false
            // Expanded into a fresh array and swapped in, so a concurrent reader never sees half a section.
            val expanded = ByteArray(SECTION_BLOCKS) { section[0] }
            expanded[indexOf(x, y, z)] = byte
            sections[key] = expanded
            return true
        }
        val index = indexOf(x, y, z)
        if (section[index] == byte) return false
        section[index] = byte
        return true
    }

    /**
     * Stores a whole section, read fresh from the world. [blocks] must be 4096 bytes in this store's index order; it
     * is kept as given, or folded to one byte when every block in it agrees. Returns what was there before.
     */
    fun putSection(sectionX: Int, sectionY: Int, sectionZ: Int, blocks: ByteArray): ByteArray? {
        require(blocks.size == SECTION_BLOCKS) { "a section is $SECTION_BLOCKS blocks, not ${blocks.size}" }
        return sections.put(keyOf(sectionX, sectionY, sectionZ), compact(blocks))
    }

    /** Stores a section exactly as a saved file holds it — already compacted, by [key]. */
    fun putRaw(key: Long, blocks: ByteArray) {
        require(blocks.size == 1 || blocks.size == SECTION_BLOCKS) { "bad section size ${blocks.size}" }
        sections[key] = blocks
    }

    /** The stored bytes of the section at [key] — 1 or 4096 of them — or null. Never modify what this returns. */
    fun rawSection(key: Long): ByteArray? = sections[key]

    override fun section(key: Long): ByteArray? = sections[key]

    fun removeSection(key: Long): ByteArray? = sections.remove(key)

    fun containsSection(key: Long): Boolean = sections.containsKey(key)

    /** Every section key with a record, as a snapshot. */
    fun keys(): LongArray = sections.keys.toLongArray()

    /** A deep copy of every section, for writing to disk off the client thread while the store keeps changing. */
    fun snapshot(): Map<Long, ByteArray> {
        val copy = HashMap<Long, ByteArray>(sections.size * 2)
        for ((key, value) in sections) copy[key] = value.copyOf()
        return copy
    }

    fun clear() = sections.clear()

    companion object {
        const val SECTION_BLOCKS: Int = 4096

        /**
         * A section's key: x and z in 22 bits each, y in 20, all signed. The cache's own packing rather than
         * Minecraft's `SectionPos.asLong`, so this class and the file format stay free of Minecraft types — and a
         * saved file stays readable whatever vanilla does to its own packing.
         */
        fun keyOf(sectionX: Int, sectionY: Int, sectionZ: Int): Long =
            ((sectionX.toLong() and 0x3FFFFF) shl 42) or
                ((sectionZ.toLong() and 0x3FFFFF) shl 20) or
                (sectionY.toLong() and 0xFFFFF)

        fun sectionX(key: Long): Int = (key shr 42).toInt().let { signExtend(it, 22) }

        fun sectionZ(key: Long): Int = ((key shr 20) and 0x3FFFFF).toInt().let { signExtend(it, 22) }

        fun sectionY(key: Long): Int = (key and 0xFFFFF).toInt().let { signExtend(it, 20) }

        private fun signExtend(value: Int, bits: Int): Int {
            val shift = 32 - bits
            return (value shl shift) shr shift
        }

        /** Where a block sits inside its section's 4096 bytes. */
        fun indexOf(x: Int, y: Int, z: Int): Int = ((y and 15) shl 8) or ((z and 15) shl 4) or (x and 15)

        /** [blocks] as one byte when every block agrees, otherwise unchanged. */
        fun compact(blocks: ByteArray): ByteArray {
            val first = blocks[0]
            for (i in 1 until blocks.size) if (blocks[i] != first) return blocks
            return byteArrayOf(first)
        }
    }
}
