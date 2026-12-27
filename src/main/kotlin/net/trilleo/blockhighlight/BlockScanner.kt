package net.trilleo.blockhighlight

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet
import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.ChunkPos
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.chunk.LevelChunk
import net.trilleo.blockhighlight.cluster.Cluster
import net.trilleo.blockhighlight.cluster.ClusterIndex
import net.trilleo.blockhighlight.cluster.Mesh
import net.trilleo.blockhighlight.model.BlockLook
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.worldcache.loadedChunk
import java.util.*
import java.util.function.Predicate

/**
 * Finds every block the rules ask for in the chunks the client has loaded, and keeps that answer current.
 *
 * ### Finding
 *
 * A chunk is scanned once when it arrives and then only touched again where a block in it changes. A scan
 * asks each 16³ section's palette whether it *could* hold a wanted block before looking at any block in it
 * ([net.minecraft.world.level.chunk.LevelChunkSection.maybeHas]), and the answer is almost always no — so a
 * full render distance of chunks costs a few milliseconds spread over a handful of ticks, nearest first, rather
 * than one long freeze when a rule is switched on.
 *
 * ### Keeping it current
 *
 * Every block change the client applies passes through [onBlockChanged] (see
 * [net.trilleo.mixin.ClientLevelMixin]). The changed block and its six neighbours are re-judged on the next
 * tick — the neighbours because breaking a block can expose the one behind it.
 *
 * ### Clusters
 *
 * While some rule is drawn merged, every match that comes or goes is passed on to [clusters], which sorts them into veins.
 * No rule drawn that way, nothing passed on. What is drawn of all this is up to [BlockMarks].
 *
 * ### Visible only, unless a rule says otherwise
 *
 * A block counts only when one of its faces is open — next to air, water, glass, a slab, anything that does not
 * fill its cube — so a vein buried in stone is not outlined. A neighbour that is itself a wanted block does not
 * count as open, which keeps a buried cluster of gemstone glass buried even though glass does not fill its cube.
 * A rule with [BlockRule.seeThrough] skips this check entirely; that is X-ray, and the editor says so.
 *
 * Everything here runs on the client thread: chunk packets, block updates and the tick all arrive there.
 */
object BlockScanner {

    /** The level the current results belong to. A different one means a server switch, so start over. */
    private var level: ClientLevel? = null

    /** A fingerprint of everything that decides *what* matches — see [signatureOf]. */
    private var signature: Int = 0
    private var hasSignature: Boolean = false

    /** Which rule claims each wanted block. The first rule in the list wins a block two rules name. */
    private val lookup = IdentityHashMap<Block, BlockRule>()

    private val wanted = Predicate<BlockState> { lookup.containsKey(it.block) }

    /** Chunk key → (block position → rule) for every match found, visible or not as each rule asks. */
    private val hits = Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<BlockRule>>()

    /** Chunks waiting for their first scan, in the order they should get it. */
    private val queue = LongLinkedOpenHashSet()

    /** Block positions to re-judge on the next tick. */
    private val dirty = LongOpenHashSet()

    /** The loaded chunks that ran into [MAX_HITS_PER_CHUNK]. */
    private val cappedChunks = LongOpenHashSet()

    /** Whether some chunk holds more matches than are kept, so the list can say not everything is shown. */
    val capped: Boolean get() = !cappedChunks.isEmpty()

    /** The matches of the rules that are drawn merged, sorted into veins. Empty while there is no such rule. */
    private val clusters = ClusterIndex()

    /** A fingerprint of everything that decides how matches are sorted into [clusters], or null while they are not. */
    private var clusterKey: Int? = null

    /** Blocks that changed since the last tick, whose surroundings may look different now. */
    private val changed = LongOpenHashSet()

    private var sinceSelect: Int = 0
    private var selectDue: Boolean = false

    private val cursor = BlockPos.MutableBlockPos()

    /** Drops everything. The next tick starts again from whatever level is loaded then. */
    fun reset() {
        level = null
        hasSignature = false
        lookup.clear()
        clearResults()
    }

    private fun clearResults() {
        hits.clear()
        queue.clear()
        dirty.clear()
        changed.clear()
        cappedChunks.clear()
        clusters.reset()
        clusterKey = null
        BlockMarks.clear()
        BlockAlerts.clear()
        selectDue = true
    }

    // ---- tick --------------------------------------------------------------------------------------------

    fun tick(client: Minecraft) {
        val level = client.level
        val player = client.player
        if (level == null || player == null) {
            if (this.level != null) reset()
            return
        }
        if (level !== this.level) {
            // Hypixel moves a player between servers with a respawn, not a reconnect, so a new level object
            // is the only sign the old results describe a world that is gone.
            reset()
            this.level = level
        }

        val live = liveRules()
        val sig = signatureOf(live)
        if (!hasSignature || sig != signature) {
            signature = sig
            hasSignature = true
            rebuildLookup(live)
            clearResults()
            if (lookup.isNotEmpty()) enqueueLoaded(client, level, player)
        }
        if (lookup.isEmpty()) return

        processDirty(level)
        processQueue(level)
        sortClusters(live)

        if (selectDue || ++sinceSelect >= SELECT_INTERVAL) {
            selectDue = false
            sinceSelect = 0
            BlockMarks.select(level, player, hits.values, clusters.clusters)
        }
        BlockAlerts.tick(client, level, player)
    }

    /** The rule that found a match at [pos], or null when there is none. */
    fun hitAt(pos: Long): BlockRule? =
        hits.get(ChunkPos.pack(BlockPos.getX(pos) shr 4, BlockPos.getZ(pos) shr 4))?.get(pos)

    // ---- clusters ----------------------------------------------------------------------------------------

    /** Brings [clusters] up to date, or starts them over when a setting that decides on them changed. */
    private fun sortClusters(live: List<BlockRule>) {
        val settings = BlockHighlightConfig.settings
        val merged = live.filter { lookOf(it) != BlockLook.BLOCKS }
        if (merged.isEmpty()) {
            if (clusterKey != null) {
                clusterKey = null
                clusters.reset()
                changed.clear()
                selectDue = true
            }
            return
        }
        // Not the look itself: a dot and an outline are made from the same clusters.
        val key = Objects.hash(merged.map { it.id }, settings.clusterReach, settings.clusterSpan)
        if (key != clusterKey) {
            clusterKey = key
            clusters.reset(settings.clusterReach, settings.clusterSpan)
            for (map in hits.values) touchAll(map)
            changed.clear()
            selectDue = true
        }
        if (!changed.isEmpty()) {
            val iterator = changed.iterator()
            while (iterator.hasNext()) clusters.reshape(iterator.nextLong())
            changed.clear()
        }
        clusters.refresh { pos -> hitAt(pos)?.takeIf { lookOf(it) != BlockLook.BLOCKS } }
    }

    /** How [rule] is drawn, its own choice or the tab's. */
    fun lookOf(rule: BlockRule): BlockLook = rule.look.or(BlockHighlightConfig.settings.look)

    private fun touchAll(map: Long2ObjectOpenHashMap<BlockRule>) {
        val iterator = map.keys.iterator()
        while (iterator.hasNext()) clusters.touch(iterator.nextLong())
    }

    /** The hull around [cluster], as the world is now. */
    fun hullOf(level: ClientLevel, cluster: Cluster): Mesh = cluster.hull ?: Mesh.hull(cluster.blocks) { x, y, z ->
        lookup[level.getBlockState(cursor.set(x, y, z)).block] === cluster.rule
    }.also { cluster.hull = it }

    /** The rules that can match here and now. */
    private fun liveRules(): List<BlockRule> {
        if (!BlockHighlightConfig.active) return emptyList()
        val settings = BlockHighlightConfig.settings
        if (settings.skyblockOnly && !SkyblockLocation.onSkyblock) return emptyList()
        val here = SkyblockLocation.here
        return settings.rules.filter { rule ->
            rule.enabled && rule.blocks.isNotEmpty() && LocationValue.allows(rule.island, here)
        }
    }

    /**
     * Everything that decides what matches, folded into one number: which rules are live, in what order, what
     * blocks they name and whether they see through walls. Colour and range are not in it — they change what
     * is drawn, not what is found, and a slider dragged across them must not trigger a rescan per frame.
     *
     * The rule objects themselves are in it: another config profile can bring rules with the same ids and blocks, and
     * the matches have to belong to those rather than to the ones they replaced.
     */
    private fun signatureOf(live: List<BlockRule>): Int {
        var h = live.size
        for (rule in live) {
            h = 31 * h + System.identityHashCode(rule)
            h = 31 * h + rule.blocks.hashCode()
            h = 31 * h + rule.seeThrough.hashCode()
        }
        return h
    }

    private fun rebuildLookup(live: List<BlockRule>) {
        lookup.clear()
        for (rule in live) {
            for (id in rule.blocks) {
                val block = BlockIds.block(id) ?: continue
                lookup.putIfAbsent(block, rule)
            }
        }
    }

    /** Queues every loaded chunk around the player, nearest first. */
    private fun enqueueLoaded(client: Minecraft, level: ClientLevel, player: Player) {
        val radius = client.options.renderDistance().get() + 2
        val cx = player.blockPosition().x shr 4
        val cz = player.blockPosition().z shr 4
        val found = ArrayList<Long>()
        for (dx in -radius..radius) {
            for (dz in -radius..radius) {
                if (level.loadedChunk(cx + dx, cz + dz) != null) found += ChunkPos.pack(cx + dx, cz + dz)
            }
        }
        found.sortBy { key ->
            val pos = ChunkPos.unpack(key)
            val dx = pos.x() - cx
            val dz = pos.z() - cz
            dx * dx + dz * dz
        }
        found.forEach { queue.add(it) }
    }

    // ---- events ------------------------------------------------------------------------------------------

    /** A chunk arrived — new, or re-sent whole. Called from [net.trilleo.feature.Features]. */
    fun onChunkLoad(level: ClientLevel, chunk: LevelChunk) {
        if (level !== this.level || lookup.isEmpty()) return
        val pos = chunk.pos
        queue.add(pos.pack())
        // Blocks on the facing edges of the four neighbours were judged against an unloaded chunk, which reads
        // as air and so counted as an open face. Now that the real blocks are here, judge them again.
        recheckEdge(pos.x() - 1, pos.z(), localX = 15, localZ = -1)
        recheckEdge(pos.x() + 1, pos.z(), localX = 0, localZ = -1)
        recheckEdge(pos.x(), pos.z() - 1, localX = -1, localZ = 15)
        recheckEdge(pos.x(), pos.z() + 1, localX = -1, localZ = 0)
    }

    private fun recheckEdge(cx: Int, cz: Int, localX: Int, localZ: Int) {
        val map = hits.get(ChunkPos.pack(cx, cz)) ?: return
        val iterator = map.keys.iterator()
        while (iterator.hasNext()) {
            val pos = iterator.nextLong()
            if ((localX >= 0 && (BlockPos.getX(pos) and 15) == localX) ||
                (localZ >= 0 && (BlockPos.getZ(pos) and 15) == localZ)
            ) {
                dirty.add(pos)
                if (clusterKey != null) changed.add(pos)
            }
        }
    }

    fun onChunkUnload(level: ClientLevel, chunk: LevelChunk) {
        if (level !== this.level) return
        val key = chunk.pos.pack()
        queue.remove(key)
        cappedChunks.remove(key)
        val old = hits.remove(key) ?: return
        if (clusterKey != null) touchAll(old)
        selectDue = true
    }

    /**
     * A block changed. Called from [net.trilleo.mixin.ClientLevelMixin] for every change the client applies,
     * so this does no work beyond noting the position — and none at all while nothing is being looked for.
     */
    fun onBlockChanged(level: ClientLevel, pos: BlockPos) {
        if (level !== this.level || lookup.isEmpty()) return
        val x = pos.x
        val y = pos.y
        val z = pos.z
        dirty.add(BlockPos.asLong(x, y, z))
        if (clusterKey != null) changed.add(BlockPos.asLong(x, y, z))
        dirty.add(BlockPos.asLong(x + 1, y, z))
        dirty.add(BlockPos.asLong(x - 1, y, z))
        dirty.add(BlockPos.asLong(x, y + 1, z))
        dirty.add(BlockPos.asLong(x, y - 1, z))
        dirty.add(BlockPos.asLong(x, y, z + 1))
        dirty.add(BlockPos.asLong(x, y, z - 1))
    }

    // ---- scanning ----------------------------------------------------------------------------------------

    private fun processDirty(level: ClientLevel) {
        if (dirty.isEmpty()) return
        val positions = dirty.toLongArray()
        dirty.clear()
        for (pos in positions) {
            val x = BlockPos.getX(pos)
            val z = BlockPos.getZ(pos)
            val key = ChunkPos.pack(x shr 4, z shr 4)
            // A chunk still waiting for its scan will see this block then; one not loaded has nothing to see.
            if (key in queue || level.loadedChunk(x shr 4, z shr 4) == null) continue
            judge(level, key, pos, x, BlockPos.getY(pos), z)
        }
        selectDue = true
    }

    /** Re-decides one position: adds it, keeps it, or drops it. */
    private fun judge(level: ClientLevel, key: Long, pos: Long, x: Int, y: Int, z: Int) {
        val rule = lookup[level.getBlockState(cursor.set(x, y, z)).block]
        val map = hits.get(key)
        val old = map?.get(pos)
        if (rule != null && (rule.seeThrough || exposed(level, x, y, z))) {
            if (rule === old) return
            val target = map ?: Long2ObjectOpenHashMap<BlockRule>().also { hits.put(key, it) }
            if (target.size >= MAX_HITS_PER_CHUNK && old == null) {
                cappedChunks.add(key)
                return
            }
            // Before it is one of the matches, since what matters to the alert is what was there already.
            BlockAlerts.appeared(rule, pos)
            target.put(pos, rule)
        } else {
            if (map == null || old == null) return
            BlockAlerts.vanished(old, pos)
            map.remove(pos)
            if (map.isEmpty()) hits.remove(key)
        }
        if (clusterKey != null) clusters.touch(pos)
    }

    /** Scans queued chunks until the tick's time budget is spent — always at least one. */
    private fun processQueue(level: ClientLevel) {
        if (queue.isEmpty()) return
        val deadline = System.nanoTime() + SCAN_BUDGET_NANOS
        do {
            val key = queue.removeFirstLong()
            val cx = ChunkPos.getX(key)
            val cz = ChunkPos.getZ(key)
            level.loadedChunk(cx, cz)?.let { scan(level, it) }
        } while (queue.isNotEmpty() && System.nanoTime() < deadline)
        selectDue = true
    }

    private fun scan(level: ClientLevel, chunk: LevelChunk) {
        val key = chunk.pos.pack()
        cappedChunks.remove(key)
        hits.remove(key)?.let { if (clusterKey != null) touchAll(it) }
        val minX = chunk.pos.minBlockX
        val minZ = chunk.pos.minBlockZ
        val sections = chunk.sections
        var found: Long2ObjectOpenHashMap<BlockRule>? = null

        sections@ for (index in sections.indices) {
            val section = sections[index]
            // The palette check is the whole reason a scan is cheap: a section without a wanted block in its
            // palette is skipped without reading one of its 4096 blocks.
            if (section.hasOnlyAir() || !section.maybeHas(wanted)) continue
            val baseY = chunk.getSectionYFromSectionIndex(index) shl 4
            for (ly in 0 until 16) {
                for (lz in 0 until 16) {
                    for (lx in 0 until 16) {
                        val rule = lookup[section.getBlockState(lx, ly, lz).block] ?: continue
                        val x = minX + lx
                        val y = baseY + ly
                        val z = minZ + lz
                        if (!rule.seeThrough && !exposed(level, x, y, z)) continue
                        val map = found ?: Long2ObjectOpenHashMap<BlockRule>().also { found = it }
                        map.put(BlockPos.asLong(x, y, z), rule)
                        if (map.size >= MAX_HITS_PER_CHUNK) {
                            cappedChunks.add(key)
                            break@sections
                        }
                    }
                }
            }
        }
        found?.let {
            hits.put(key, it)
            if (clusterKey != null) touchAll(it)
        }
    }

    /** Whether any face of the block at x, y, z is open to the world. */
    private fun exposed(level: ClientLevel, x: Int, y: Int, z: Int): Boolean =
        open(level, x + 1, y, z) || open(level, x - 1, y, z) ||
            open(level, x, y + 1, z) || open(level, x, y - 1, z) ||
            open(level, x, y, z + 1) || open(level, x, y, z - 1)

    private fun open(level: ClientLevel, x: Int, y: Int, z: Int): Boolean {
        val state = level.getBlockState(cursor.set(x, y, z))
        return !state.isSolidRender && !lookup.containsKey(state.block)
    }

    /**
     * How many matches one chunk may hold.
     *
     * Not a limit anyone hunting Mithril will meet — a chunk of it has a few dozen exposed blocks — but a rule
     * for stone would otherwise store hundreds of thousands, and every one of them is walked on each selection.
     */
    private const val MAX_HITS_PER_CHUNK = 1024

    /** Ticks between two selections when nothing changed. Enough to follow a player walking. */
    private const val SELECT_INTERVAL = 5

    /** How long one tick may spend scanning queued chunks. */
    private const val SCAN_BUDGET_NANOS = 3_000_000L
}
