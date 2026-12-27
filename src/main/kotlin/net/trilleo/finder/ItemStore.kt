package net.trilleo.finder

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.trilleo.finder.model.ItemLedger
import net.trilleo.finder.model.LedgerFile
import net.trilleo.skyblock.SkyblockProfile
import net.trilleo.util.AtomicWrite
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * The ledger of the profile being played, and its file: `config/hex/item-finder/<account>/<profile>.json.gz`.
 *
 * By account as well as by profile, because the members of a co-op share a profile id but not their ender chests.
 *
 * Not in [net.trilleo.config.ConfigRegistry], for the reason the notebook is not: it is a record, and switching to
 * another set of settings must not swap it out. Writes are debounced, off the client thread and atomic, as everywhere.
 *
 * Which profile is being played is not always known when a menu is read, since Hypixel only says so in chat. [edit]
 * holds such a reading until it is, and drops it when the player switched profile in between.
 */
object ItemStore {
    private val LOGGER = LoggerFactory.getLogger("hex/item-finder")

    private val io = Executors.newSingleThreadExecutor { task ->
        Thread(task, "hex-item-finder").apply { isDaemon = true }
    }

    /** What is known of the current profile. Empty while the profile is not known or its file is still being read. */
    var ledger: ItemLedger = ItemLedger()
        private set

    /** Whether [ledger] is a profile's rather than the empty stand-in. */
    var ready: Boolean = false
        private set

    private var file: Path? = null
    private var generation = -1
    private var savedRevision = 0

    /** A newer Hex wrote the file, so this one only adds to it in memory. */
    private var readOnly = false
    private var ticksUntilSave = 0
    private val waiting = ArrayList<(ItemLedger) -> Unit>()

    /** Runs [change] on the profile's ledger, now or as soon as it is there. */
    fun edit(change: (ItemLedger) -> Unit) {
        if (ready) change(ledger) else if (waiting.size < MOST_WAITING) waiting += change
    }

    fun tick(client: Minecraft) {
        if (SkyblockProfile.generation != generation) {
            close()
            generation = SkyblockProfile.generation
        }
        val profile = SkyblockProfile.id
        if (profile != null) {
            val account = client.user.profileId.toString().replace("-", "")
            val wanted = root().resolve(account).resolve("$profile.json.gz")
            if (wanted != file) {
                if (file != null) close()
                open(client, wanted)
            }
        }
        if (ready && ledger.revision != savedRevision && --ticksUntilSave <= 0) flush()
    }

    private fun open(client: Minecraft, path: Path) {
        file = path
        val opened = generation
        io.execute {
            var tooNew = false
            val places = try {
                if (Files.exists(path)) Files.newInputStream(path).use(LedgerFile::read) else emptyList()
            } catch (e: LedgerFile.TooNew) {
                LOGGER.warn("Leaving {} alone: {}", path, e.message)
                tooNew = true
                emptyList()
            } catch (e: Exception) {
                LOGGER.error("Could not read {}; setting it aside", path, e)
                runCatching { AtomicWrite.moveOver(path, path.resolveSibling("${path.fileName}.broken")) }
                emptyList()
            }
            client.execute {
                // The player may have moved on to another profile while the file was being read.
                if (file != path || generation != opened) return@execute
                ledger = ItemLedger(places)
                savedRevision = ledger.revision
                readOnly = tooNew
                ready = true
                waiting.forEach { it(ledger) }
                waiting.clear()
            }
        }
    }

    /** Saves and lets go of the current profile. */
    fun close() {
        flush()
        waiting.clear()
        ledger = ItemLedger()
        ready = false
        readOnly = false
        savedRevision = 0
        file = null
    }

    /** Writes whatever is not saved yet. */
    fun flush() {
        ticksUntilSave = SAVE_TICKS
        val path = file ?: return
        if (!ready || readOnly || ledger.revision == savedRevision) return
        savedRevision = ledger.revision
        val places = ledger.all()
        val job = Runnable {
            runCatching {
                Files.createDirectories(path.parent)
                val temp = path.resolveSibling("${path.fileName}.tmp")
                Files.newOutputStream(temp).use { LedgerFile.write(places, it) }
                AtomicWrite.moveOver(temp, path)
            }.onFailure { LOGGER.error("Could not save {}", path, it) }
        }
        // Once the game is closing the thread no longer takes work, and the save still has to happen.
        runCatching { io.execute(job) }.onFailure { job.run() }
    }

    fun shutdown() {
        flush()
        io.shutdown()
        runCatching { io.awaitTermination(SHUTDOWN_SECONDS, TimeUnit.SECONDS) }
    }

    private fun root(): Path = FabricLoader.getInstance().configDir.resolve("hex").resolve("item-finder")

    /** Five seconds, so a row of chests opened one after another is saved once or twice rather than each time. */
    private const val SAVE_TICKS = 100
    private const val SHUTDOWN_SECONDS = 3L

    /** Far more than is read in the moments before the profile is known. */
    private const val MOST_WAITING = 200
}
