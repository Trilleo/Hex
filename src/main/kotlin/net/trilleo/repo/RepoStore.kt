package net.trilleo.repo

import net.fabricmc.loader.api.FabricLoader
import net.trilleo.util.AtomicWrite
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.FileTime

/**
 * The downloaded repositories on disk: `config/hex/repo/neu.zip` and `skyhanni.zip`.
 *
 * Not a config file and in no profile. Deleting the folder costs nothing but the next download.
 *
 * A file's modification time is when its repository was last seen to be current, which saves keeping a second file in
 * step with it.
 */
internal class RepoStore(private val root: Path) {
    constructor() : this(FabricLoader.getInstance().configDir.resolve("hex").resolve("repo"))

    /** What is stored of [source], or null when that is nothing, or nothing this build can use. */
    fun load(source: RepoSource): RepoSnapshot? {
        val file = file(source)
        if (!Files.exists(file)) return null
        return try {
            RepoArchive.read(file, source)
        } catch (e: Exception) {
            LOGGER.warn("Stored copy of {} is unreadable; it will be downloaded again", source.title, e)
            null
        }
    }

    fun save(source: RepoSource, snapshot: RepoSnapshot) {
        val file = file(source)
        val temp = file.resolveSibling("${file.fileName}.tmp")
        RepoArchive.write(temp, source, snapshot)
        AtomicWrite.moveOver(temp, file)
    }

    /** Notes that what is stored of [source] is still current. */
    fun touch(source: RepoSource) {
        Files.setLastModifiedTime(file(source), FileTime.fromMillis(System.currentTimeMillis()))
    }

    /** When [source] was last seen to be current, in epoch milliseconds, or 0 for never. */
    fun checked(source: RepoSource): Long =
        runCatching { Files.getLastModifiedTime(file(source)).toMillis() }.getOrDefault(0L)

    private fun file(source: RepoSource): Path = root.resolve("${source.fileName}.zip")

    private companion object {
        val LOGGER = LoggerFactory.getLogger("hex/repo")
    }
}
