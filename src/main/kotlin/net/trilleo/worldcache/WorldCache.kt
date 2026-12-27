package net.trilleo.worldcache

import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.LevelChunk
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.util.AtomicWrite
import org.slf4j.LoggerFactory
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries

/**
 * Remembers the blocks of the world the client has seen, for any feature that asks — after their chunks unload,
 * and from one visit of a server to the next.
 *
 * The client forgets a chunk the moment it leaves render distance. A feature that wants to reason about an area
 * larger than that — where the gemstones are across a whole mining floor, where the tunnels already run — needs a
 * memory of its own, and every such feature would otherwise build the same one. This is that memory, built once:
 * a feature describes what it wants as a [CacheLayer], registers it, and reads the [CacheView] it gets back.
 *
 * ### Recording
 *
 * While a layer is [CacheLayer.active], every chunk the client receives is queued and read — the layer's heights
 * only, one byte a block — within a small time budget each tick, nearest chunks being simply the ones that arrive
 * first. Every block change the client applies after that is written through as it happens (see
 * [net.trilleo.mixin.ClientLevelMixin]). A chunk that unloads keeps its records; one that comes back is read again,
 * and the fresh read wins.
 *
 * ### Persistence
 *
 * A layer that asks to persist is saved per server — keyed by the server id `/locraw` gives, see
 * [SkyblockLocation.server] — when the player leaves, and every couple of minutes while records are changing. On
 * the next visit to the same server id the file is loaded back behind whatever the client has already read. Saving
 * and loading run on a worker thread; only the copy and the merge touch the client thread.
 *
 * Saved records are never trusted on the server id alone: Hypixel hands ids out again. [LobbyCheck] compares each
 * section read fresh against its saved copy, and a lobby that turns out to be a different one has its saved records
 * dropped and its file deleted. Files older than the player's keep time are deleted at startup.
 *
 * Owned by [net.trilleo.feature.Features] and ticked outside any feature's switch, like the sidebar and the player
 * list: it is shared state, and one feature being off must not stop it recording for another.
 */
object WorldCache {

    private val LOGGER = LoggerFactory.getLogger("hex/world-cache")

    private class LayerState(val layer: CacheLayer) {
        val store = SectionStore()
        val view = CacheView(layer, store)

        /** Chunks waiting to be read, by Minecraft's chunk key. */
        val queue = LongLinkedOpenHashSet()
        var recording = false

        /** The server these records belong to, once known. Null records are memory only. */
        var server: String? = null
        var island: String = ""

        /** Sections that came from disk and have not been read fresh yet. */
        val fromDisk: LongOpenHashSet get() = view.fromDisk
        var check = layer.newCheck()
        var checked = false

        var dirty = false
        var ticksSinceSave = 0

        fun changed() {
            view.revision++
            dirty = true
        }
    }

    private val layers = ArrayList<LayerState>()

    private var level: ClientLevel? = null

    /**
     * [SkyblockLocation.serverEpoch] when the current level arrived. A server id read before then may be the last
     * server's — `/locraw` answers a few ticks after a switch — so a layer only binds to one heard after it.
     */
    private var levelEpoch: Int = 0

    /** Loads finished on the worker, waiting to be merged on the client thread. */
    private val loaded = ConcurrentLinkedQueue<Pair<LayerState, CacheFile>>()

    private val worker: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "hex-world-cache").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }

    /** Settings the cache reads, supplied by [WorldCacheFeature] so this stays free of any config type. */
    var persistEnabled: () -> Boolean = { true }
    var keepMillis: () -> Long = { 6L * 60 * 60 * 1000 }

    /**
     * Registers a layer and returns the view to read it through. Call once, from a feature's `onInit`; ids must be
     * unique.
     */
    fun register(layer: CacheLayer): CacheView {
        require(layers.none { it.layer.id == layer.id }) { "world cache layer ${layer.id} registered twice" }
        val state = LayerState(layer)
        layers += state
        return state.view
    }

    /** Every registered layer's view, for the status command. */
    fun views(): List<CacheView> = layers.map { it.view }

    /** The server a layer's records are bound to, or null while memory only. */
    fun serverOf(view: CacheView): String? = layers.firstOrNull { it.view === view }?.server

    // ---- tick ----------------------------------------------------------------------------------------------

    fun tick(client: Minecraft) {
        drainLoads()

        val level = client.level
        if (level !== this.level) {
            // A new level object is a new server on Hypixel — a respawn, not a reconnect. Whatever we hold belongs
            // to the old one: save it under the old id and start empty.
            layers.forEach { finish(it) }
            this.level = level
            levelEpoch = SkyblockLocation.serverEpoch
        }
        if (level == null) return

        val deadline = System.nanoTime() + BUDGET_NANOS
        for (state in layers) {
            val active = runCatching { state.layer.active() }.getOrDefault(false)
            if (active && !state.recording) {
                state.recording = true
                enqueueLoaded(client, level, state)
            } else if (!active && state.recording) {
                state.recording = false
                state.queue.clear()
                save(state)
            }
            if (!state.recording) continue

            bind(state)
            processQueue(level, state, deadline)

            if (state.dirty && ++state.ticksSinceSave >= SAVE_INTERVAL_TICKS) save(state)
        }
    }

    /** Ties a recording layer to the server it is on, and asks for that server's saved records once. */
    private fun bind(state: LayerState) {
        if (SkyblockLocation.serverEpoch == levelEpoch) return
        val server = SkyblockLocation.server ?: return
        if (state.server == server) return
        if (state.server != null) {
            // Moved server without a new level — rare, but the records so far are the old server's. Start over;
            // the next tick re-reads what is loaded and binds afresh.
            finish(state)
            return
        }
        state.server = server
        state.island = SkyblockLocation.current.orEmpty()
        if (state.layer.persist && persistEnabled()) {
            val path = fileFor(state.layer, server)
            val island = state.island
            val keep = keepMillis()
            worker.execute { load(state, path, island, keep) }
        }
    }

    private fun enqueueLoaded(client: Minecraft, level: ClientLevel, state: LayerState) {
        val player = client.player ?: return
        val radius = client.options.renderDistance().get() + 2
        val cx = player.blockPosition().x shr 4
        val cz = player.blockPosition().z shr 4
        val found = ArrayList<Long>()
        for (dx in -radius..radius) for (dz in -radius..radius) {
            if (level.loadedChunk(cx + dx, cz + dz) != null) found += ChunkPos.pack(cx + dx, cz + dz)
        }
        found.sortBy { key ->
            val pos = ChunkPos.unpack(key)
            val dx = pos.x() - cx
            val dz = pos.z() - cz
            dx * dx + dz * dz
        }
        found.forEach { state.queue.add(it) }
    }

    private fun processQueue(level: ClientLevel, state: LayerState, deadline: Long) {
        // Always at least one chunk per layer per tick, so a busy tick cannot starve the queue forever.
        var first = true
        while (state.queue.isNotEmpty() && (first || System.nanoTime() < deadline)) {
            first = false
            val key = state.queue.removeFirstLong()
            val cx = ChunkPos.getX(key)
            val cz = ChunkPos.getZ(key)
            level.loadedChunk(cx, cz)?.let { read(state, it) }
        }
    }

    /** Reads every section of [chunk] in the layer's heights into the store. */
    private fun read(state: LayerState, chunk: LevelChunk) {
        val layer = state.layer
        val sections = chunk.sections
        val cx = chunk.pos.x()
        val cz = chunk.pos.z()
        for (index in sections.indices) {
            val sectionY = chunk.getSectionYFromSectionIndex(index)
            if (sectionY < layer.minSectionY || sectionY > layer.maxSectionY) continue
            val section = sections[index]
            val blocks = ByteArray(SectionStore.SECTION_BLOCKS)
            if (section.hasOnlyAir()) {
                blocks.fill(layer.classOf(AIR).toByte())
            } else {
                var i = 0
                for (y in 0 until 16) for (z in 0 until 16) for (x in 0 until 16) {
                    blocks[i++] = layer.classOf(section.getBlockState(x, y, z)).toByte()
                }
            }
            val previous = state.store.putSection(cx, sectionY, cz, blocks)
            val key = SectionStore.keyOf(cx, sectionY, cz)
            if (previous == null || !previous.contentEquals(state.store.rawSection(key))) state.view.touch(key)
            if (state.fromDisk.remove(key) && previous != null && !state.checked && !layer.alike(key)) {
                state.check.compare(previous, state.store.rawSection(key) ?: blocks)
                judgeLobby(state)
            }
        }
        state.changed()
    }

    /** Acts on the lobby check once it has an answer: keep the saved records, or drop them as another lobby's. */
    private fun judgeLobby(state: LayerState) {
        when (state.check.verdict()) {
            null -> return
            true -> {
                state.checked = true
                state.view.sameLobby = true
            }

            false -> {
                LOGGER.info(
                    "Saved {} records for {} do not match this lobby ({} of {} blocks differ); dropping them",
                    state.layer.id, state.server, state.check.mismatched, state.check.compared,
                )
                val stale = state.fromDisk.toLongArray()
                stale.forEach {
                    state.store.removeSection(it)
                    state.view.touch(it)
                }
                state.fromDisk.clear()
                state.checked = true
                state.view.sameLobby = false
                state.changed()
                state.server?.let { server ->
                    val path = fileFor(state.layer, server)
                    worker.execute { runCatching { Files.deleteIfExists(path) } }
                }
            }
        }
    }

    // ---- events ------------------------------------------------------------------------------------------------

    fun onChunkLoad(level: ClientLevel, chunk: LevelChunk) {
        if (level !== this.level) return
        val key = chunk.pos.pack()
        for (state in layers) if (state.recording) state.queue.add(key)
    }

    /**
     * A block changed. Called from [net.trilleo.mixin.ClientLevelMixin] for every change the client applies, so it
     * returns at once unless a recording layer covers this height.
     */
    fun onBlockChanged(level: ClientLevel, pos: BlockPos, state: BlockState) {
        if (level !== this.level) return
        val y = pos.y
        for (layerState in layers) {
            if (!layerState.recording) continue
            val layer = layerState.layer
            if ((y shr 4) < layer.minSectionY || (y shr 4) > layer.maxSectionY) continue
            if (layerState.store.set(pos.x, y, pos.z, layer.classOf(state))) {
                layerState.view.touch(SectionStore.keyOf(pos.x shr 4, y shr 4, pos.z shr 4))
                layerState.changed()
            }
        }
    }

    // ---- persistence -------------------------------------------------------------------------------------------

    /** Saves a layer's records (if it persists and anything changed) and forgets them. */
    private fun finish(state: LayerState) {
        save(state)
        state.store.clear()
        state.queue.clear()
        state.recording = false
        state.server = null
        state.island = ""
        state.check = state.layer.newCheck()
        state.checked = false
        state.dirty = false
        state.view.forget()
    }

    private fun save(state: LayerState) {
        state.ticksSinceSave = 0
        if (!state.dirty) return
        // Records nobody has vouched for yet may be another lobby's. Saved together with this one's, they would be
        // vouched for by them next time, so the file is left as it is until the check has an answer.
        if (!state.checked && state.fromDisk.isNotEmpty()) return
        state.dirty = false
        val server = state.server ?: return
        if (!state.layer.persist || !persistEnabled() || state.store.sectionCount == 0) return
        // Sections still only from disk have passed the check by now, so they are as good as anything the client read
        // and are saved alongside.
        val file = CacheFile(
            state.layer.id,
            state.layer.version,
            state.island,
            server,
            System.currentTimeMillis(),
            state.store.snapshot(),
        )
        val path = fileFor(state.layer, server)
        worker.execute {
            runCatching {
                Files.createDirectories(path.parent)
                val temp = path.resolveSibling("${path.fileName}.tmp")
                Files.newOutputStream(temp).use { file.write(it) }
                AtomicWrite.moveOver(temp, path)
            }.onFailure { LOGGER.warn("Could not save world cache {}", path, it) }
        }
    }

    /** Worker thread: reads one saved file and hands it to the client thread. */
    private fun load(state: LayerState, path: Path, island: String, keepMillis: Long) {
        if (!path.isRegularFile()) return
        val file = runCatching { Files.newInputStream(path).use { CacheFile.read(it) } }.getOrElse {
            LOGGER.warn("Unreadable world cache {}; deleting it", path, it)
            runCatching { Files.deleteIfExists(path) }
            return
        }
        val stale = System.currentTimeMillis() - file.savedAtMillis > keepMillis
        val wrong = file.layerId != state.layer.id || file.layerVersion != state.layer.version ||
            (island.isNotEmpty() && file.island.isNotEmpty() && file.island != island)
        if (stale || wrong) {
            runCatching { Files.deleteIfExists(path) }
            return
        }
        loaded.add(state to file)
    }

    /** Client thread: merges finished loads behind whatever has been read fresh. */
    private fun drainLoads() {
        while (true) {
            val (state, file) = loaded.poll() ?: return
            // The player may have moved on while the file was read.
            if (state.server != file.server) continue
            var added = 0
            for ((key, bytes) in file.sections) {
                val live = state.store.rawSection(key)
                if (live == null) {
                    state.store.putRaw(key, bytes)
                    state.fromDisk.add(key)
                    state.view.touch(key)
                    added++
                } else if (!state.checked && !state.layer.alike(key)) {
                    // Already read fresh before the file arrived: that is free evidence for the lobby check.
                    state.check.compare(bytes, live)
                }
            }
            if (added > 0) state.view.revision++
            LOGGER.info("Loaded {} saved sections of {} for {}", added, state.layer.id, file.server)
            judgeLobby(state)
        }
    }

    /** Deletes saved files older than the keep time. Run once at startup, off the client thread. */
    fun purgeExpired() {
        val keep = keepMillis()
        worker.execute {
            runCatching {
                val root = root()
                if (!Files.isDirectory(root)) return@runCatching
                val cutoff = System.currentTimeMillis() - keep
                root.listDirectoryEntries().filter { Files.isDirectory(it) }.forEach { dir ->
                    dir.listDirectoryEntries().forEach { file ->
                        if (Files.getLastModifiedTime(file).toMillis() < cutoff) Files.deleteIfExists(file)
                    }
                }
            }.onFailure { LOGGER.warn("Could not clean up the world cache", it) }
        }
    }

    /** Forgets every record in memory and deletes every saved file. Recording carries on from what is loaded now. */
    fun clearAll(client: Minecraft) {
        layers.forEach { state ->
            state.dirty = false
            finish(state)
        }
        level = null
        worker.execute {
            runCatching {
                val root = root()
                if (Files.isDirectory(root)) {
                    Files.walk(root).use { paths ->
                        paths.sorted(Comparator.reverseOrder()).forEach { Files.deleteIfExists(it) }
                    }
                }
            }.onFailure { LOGGER.warn("Could not delete the world cache", it) }
        }
        // Picked up again on the next tick, as if the level had just been joined.
        tick(client)
    }

    /** How many files and bytes are saved on disk. Reads the disk, so call it from a command, not a tick. */
    fun diskUsage(): Pair<Int, Long> = runCatching {
        val root = root()
        if (!Files.isDirectory(root)) return@runCatching 0 to 0L
        Files.walk(root).use { paths ->
            val files = paths.filter { Files.isRegularFile(it) }.toList()
            files.size to files.sumOf { Files.size(it) }
        }
    }.getOrDefault(0 to 0L)

    /** Saves everything and lets the worker finish. Called when the client stops. */
    fun shutdown() {
        layers.forEach { save(it) }
        worker.shutdown()
        runCatching { worker.awaitTermination(5, TimeUnit.SECONDS) }
    }

    fun root(): Path = FabricLoader.getInstance().configDir.resolve("hex").resolve("world-cache")

    private fun fileFor(layer: CacheLayer, server: String): Path =
        root().resolve(layer.id).resolve("${server.filter { it.isLetterOrDigit() || it == '-' || it == '_' }}.bin.gz")

    private val AIR: BlockState = net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()

    /** How long one tick may spend reading chunks, across every layer. */
    private const val BUDGET_NANOS = 2_000_000L

    /** Two minutes between saves while records keep changing; leaving the server always saves. */
    private const val SAVE_INTERVAL_TICKS = 20 * 120
}
