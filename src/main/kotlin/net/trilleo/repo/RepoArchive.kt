package net.trilleo.repo

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * One repository as it stood at one commit, cut down to the files Hex reads.
 *
 * @property commit the full commit hash.
 * @property files path to content.
 * @property outdated stored by a build that kept less of it. Good to read until there is a full copy, and nothing to
 *   build one on.
 */
class RepoSnapshot(val commit: String, val files: Map<String, ByteArray>, val outdated: Boolean = false) {
    fun text(path: String): String? = files[path]?.let { String(it, Charsets.UTF_8) }
}

/**
 * Reading what GitHub sends and what Hex keeps, both of which are zips.
 *
 * What is kept is one zip per repository rather than nine thousand loose files: it is written in one go and moved into
 * place, so a crash leaves the last good copy, and a name out of an archive is never used as a path on this computer.
 *
 * No part of the game is touched here, so all of it is unit tested.
 */
object RepoArchive {
    /**
     * Raised whenever [RepoSource.wants] or [RepoSource.slim] changes what a stored copy holds.
     *
     * 2: items with their recipes, their looks and their lore.
     */
    const val FORMAT = 2

    private const val META = ".hex.json"

    // Several times what either repository holds today. They are here so that an archive that is not what it claims
    // to be runs into a wall instead of into the player's memory.
    private const val MOST_ENTRIES = 200_000
    private const val LARGEST_FILE = 8L * 1024 * 1024
    private const val LARGEST_TOTAL = 128L * 1024 * 1024

    /**
     * Reads a GitHub source archive as it arrives, keeping only what [source] wants.
     *
     * GitHub puts everything inside one folder named after the commit, which is taken off.
     */
    fun unpack(input: InputStream, source: RepoSource): Map<String, ByteArray> {
        val files = HashMap<String, ByteArray>()
        var total = 0L
        each(input) { entry, zip ->
            val path = entry.name.substringAfter('/', "")
            if (path.isEmpty() || !source.wants(path)) return@each
            val content = content(zip)
            total += content.size
            if (total > LARGEST_TOTAL) throw IOException("the archive is far larger than it should be")
            files[path] = source.slim(path, content)
        }
        if (files.isEmpty()) throw IOException("the archive holds nothing Hex knows")
        return files
    }

    /** Reads a stored copy, or returns null when it was stored by a newer build than this. */
    fun read(file: Path): RepoSnapshot? {
        val files = HashMap<String, ByteArray>()
        var meta: JsonObject? = null
        Files.newInputStream(file).buffered().use { input ->
            each(input) { entry, zip ->
                val content = content(zip)
                if (entry.name == META) meta = JsonParser.parseString(String(content, Charsets.UTF_8)).asJsonObject
                else files[entry.name] = content
            }
        }
        val header = meta ?: throw IOException("not a stored repository")
        val format = header["format"]?.asInt ?: return null
        if (format > FORMAT) return null
        return RepoSnapshot(header["commit"].asString, files, outdated = format < FORMAT)
    }

    /** Writes [snapshot] to [file], which must be somewhere that nothing reads until this has returned. */
    fun write(file: Path, snapshot: RepoSnapshot) {
        Files.createDirectories(file.parent)
        ZipOutputStream(Files.newOutputStream(file).buffered()).use { zip ->
            val meta = JsonObject()
            meta.addProperty("format", FORMAT)
            meta.addProperty("commit", snapshot.commit)
            zip.putNextEntry(ZipEntry(META))
            zip.write(meta.toString().toByteArray(Charsets.UTF_8))
            snapshot.files.toSortedMap().forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content)
            }
        }
    }

    private inline fun each(input: InputStream, use: (ZipEntry, ZipInputStream) -> Unit) {
        // Not closed here: closing it closes the connection underneath, which is the caller's.
        val zip = ZipInputStream(input)
        var entries = 0
        while (true) {
            val entry = zip.nextEntry ?: break
            if (++entries > MOST_ENTRIES) throw IOException("the archive has far more files than it should")
            if (!entry.isDirectory) use(entry, zip)
        }
    }

    /** One entry's bytes. The size an entry claims is not looked at, since it can claim anything. */
    private fun content(zip: ZipInputStream): ByteArray {
        val content = zip.readNBytes(LARGEST_FILE.toInt() + 1)
        if (content.size > LARGEST_FILE) throw IOException("a file in the archive is far larger than it should be")
        return content
    }
}
