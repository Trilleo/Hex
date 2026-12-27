package net.trilleo.worldcache

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * One layer's records for one server, as they are written to disk.
 *
 * The format is a gzipped stream: a header naming what the file describes, then every section as its key and its
 * 1 or 4096 bytes. Gzip does most of the work — a floor of stone is long runs of one byte — so a whole Crystal
 * Hollows floor saves to a megabyte or two.
 *
 * The header is what makes a file safe to load: [layerVersion] changes whenever a layer changes what its classes
 * mean, so a file classified by an older build is thrown away rather than misread, and [island] guards against a
 * server id Hypixel has since handed to a different island.
 *
 * Pure Kotlin, unit tested.
 */
class CacheFile(
    val layerId: String,
    val layerVersion: Int,
    val island: String,
    val server: String,
    val savedAtMillis: Long,
    val sections: Map<Long, ByteArray>,
) {

    fun write(out: OutputStream) {
        DataOutputStream(GZIPOutputStream(out)).use { data ->
            data.writeInt(MAGIC)
            data.writeInt(FORMAT)
            data.writeUTF(layerId)
            data.writeInt(layerVersion)
            data.writeUTF(island)
            data.writeUTF(server)
            data.writeLong(savedAtMillis)
            data.writeInt(sections.size)
            for ((key, bytes) in sections) {
                data.writeLong(key)
                data.writeShort(bytes.size)
                data.write(bytes)
            }
        }
    }

    companion object {
        /** `HXWC` — Hex world cache. */
        private const val MAGIC = 0x48585743
        private const val FORMAT = 1

        /** No island has anywhere near this many sections in the height a layer records. */
        private const val MAX_SECTIONS = 1_000_000

        /**
         * Reads a file written by [write]. Throws [IOException] on anything malformed — a truncated file from a
         * crash, another program's file, a newer format — and the caller deletes it.
         */
        fun read(input: InputStream): CacheFile {
            DataInputStream(GZIPInputStream(input)).use { data ->
                if (data.readInt() != MAGIC) throw IOException("not a Hex world cache")
                val format = data.readInt()
                if (format != FORMAT) throw IOException("unknown world cache format $format")
                val layerId = data.readUTF()
                val layerVersion = data.readInt()
                val island = data.readUTF()
                val server = data.readUTF()
                val savedAt = data.readLong()
                val count = data.readInt()
                if (count < 0 || count > MAX_SECTIONS) throw IOException("bad section count $count")
                val sections = HashMap<Long, ByteArray>(count * 2)
                repeat(count) {
                    val key = data.readLong()
                    val size = data.readUnsignedShort()
                    if (size != 1 && size != SectionStore.SECTION_BLOCKS) throw IOException("bad section size $size")
                    val bytes = ByteArray(size)
                    data.readFully(bytes)
                    sections[key] = bytes
                }
                return CacheFile(layerId, layerVersion, island, server, savedAt, sections)
            }
        }
    }
}

/**
 * Decides whether saved records describe the lobby the player is in now.
 *
 * Hypixel reuses server ids: `mini123A` this afternoon may be a different Crystal Hollows tonight, with its
 * gemstones somewhere else entirely. So a saved file is never trusted on its id alone — every section the client
 * reads fresh is compared against the saved copy, and once enough blocks have been compared, a lobby that does not
 * match is caught and its saved records thrown out.
 *
 * **What counts as a mismatch is one-sided on purpose.** Mining turns solid into open, so a block saved solid and
 * now open is the lobby carrying on without us, not evidence of a different one. What mining cannot do is the
 * reverse — fill an open space back in — or turn one solid class into another. Those are what is counted.
 *
 * The defaults suit a layer that records solid ground, where any two lobbies agree on nearly every block. A layer that
 * records only rare blocks, and calls everything else open, has far less to compare and far more disagreement between
 * two lobbies, so it asks for a lower [minCompared] and a higher [maxMismatch].
 *
 * Such a layer also needs a [maxMined]. In solid ground a block that went away was mined, but where only rare blocks are
 * recorded, a whole structure that is not there looks just the same as one that was mined out. So when more than that
 * share is gone, the check waits for more evidence, and says no if there is [PATIENCE] times as much and it still is.
 *
 * Pure Kotlin, unit tested.
 */
class LobbyCheck(
    private val minCompared: Long = MIN_COMPARED,
    private val maxMismatch: Double = MAX_MISMATCH,
    private val maxMined: Double = 1.0,
    private val isOpen: (Int) -> Boolean,
) {

    var compared: Long = 0
        private set
    var mismatched: Long = 0
        private set
    var mined: Long = 0
        private set

    /** Adds one section's worth of evidence: [saved] as it was on disk, [live] as the world has it now. */
    fun compare(saved: ByteArray, live: ByteArray) {
        for (i in 0 until SectionStore.SECTION_BLOCKS) {
            val before = (if (saved.size == 1) saved[0] else saved[i]).toInt() and 0xFF
            val now = (if (live.size == 1) live[0] else live[i]).toInt() and 0xFF
            if (before == BlockGrid.UNKNOWN || now == BlockGrid.UNKNOWN) continue
            val wasOpen = isOpen(before)
            val isOpenNow = isOpen(now)
            if (wasOpen && isOpenNow) continue
            compared++
            when {
                wasOpen -> mismatched++ // filled back in: mining never does that
                isOpenNow -> mined++ // mined out since the save: expected, up to a point
                before != now -> mismatched++
            }
        }
    }

    /** Null while there is too little evidence to say; otherwise whether this is the same lobby. */
    fun verdict(): Boolean? {
        if (compared < minCompared) return null
        if (mismatched.toDouble() / compared > maxMismatch) return false
        if (mined.toDouble() / compared <= maxMined) return true
        return if (compared >= minCompared * PATIENCE) false else null
    }

    companion object {
        /** Two sections' worth of solid blocks: enough that a few placed blocks cannot sway it either way. */
        const val MIN_COMPARED: Long = 8192

        /** Two lobbies share stone almost everywhere, so even a different layout differs by only a few percent. */
        const val MAX_MISMATCH: Double = 0.01

        /** How many times [minCompared] to look at before giving up on a lobby with too much of it gone. */
        const val PATIENCE: Int = 8
    }
}
