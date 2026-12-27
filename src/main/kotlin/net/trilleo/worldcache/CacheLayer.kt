package net.trilleo.worldcache

import it.unimi.dsi.fastutil.longs.LongOpenHashSet
import net.minecraft.world.level.block.state.BlockState
import java.util.*

/**
 * What one feature wants remembered about the world: which blocks, at which heights, sorted into which classes.
 *
 * A feature describes a layer and registers it with [WorldCache.register]; from then on the cache records every
 * section in [minY]..[maxY] of every chunk the client sees while [active] says so, keeps it current as blocks
 * change, keeps it after the chunk unloads, and — with [persist] — saves it per server and loads it back on the
 * next visit. The feature reads it through the [CacheView] it gets back.
 *
 * **Classes, not block states.** A layer folds each block into a small integer, 1–255, of its own choosing — "hard
 * stone", "gemstone", "air" — and the cache stores only that, one byte a block. That is what makes a whole island
 * affordable, and it is also the right shape for the reader: a search wants "can I mine this", not which of a
 * dozen stained glass colours it is. Class 0 is reserved for [BlockGrid.UNKNOWN].
 *
 * @param id stable name, used for the save folder. Changing it orphans every saved file.
 * @param version bump whenever [classify] changes what a class means; saved files of another version are dropped.
 * @param minY lowest block height to record. Whole 16-high sections are recorded, so this is rounded down to one.
 * @param maxY highest block height to record, rounded up to the end of its section.
 * @param persist save per server and load back on return.
 * @param active whether to record right now — typically "on the right island and the feature is on". Checked every
 *   tick; recording starts with every loaded chunk the moment this turns true.
 * @param isOpen which classes are empty space (air, and anything else a player walks through). Used to tell a
 *   lobby whose blocks were since mined from a different lobby altogether — see [LobbyCheck].
 * @param classify the class of a block state, 1–255. Called once per distinct state and remembered, so it may be slow.
 * @param trackChanges keep a list of which sections changed, for a reader that works through them one at a time with
 *   [CacheView.takeChanged]. Only for a layer whose reader does take them; the list grows until it does.
 * @param newCheck how a saved lobby is told from another one with the same server id. See [LobbyCheck].
 * @param alike whether the section with this key looks the same in every lobby, and so says nothing about which one it is.
 */
class CacheLayer(
    val id: String,
    val version: Int,
    val minY: Int,
    val maxY: Int,
    val persist: Boolean,
    val active: () -> Boolean,
    val isOpen: (Int) -> Boolean,
    private val classify: (BlockState) -> Int,
    val trackChanges: Boolean = false,
    val newCheck: () -> LobbyCheck = { LobbyCheck(isOpen = isOpen) },
    val alike: (Long) -> Boolean = { false },
) {
    init {
        require(id.matches(Regex("[a-z0-9_]+"))) { "layer id must be [a-z0-9_]+: $id" }
        require(maxY >= minY) { "maxY below minY" }
    }

    val minSectionY: Int = minY shr 4
    val maxSectionY: Int = maxY shr 4

    private val memo = IdentityHashMap<BlockState, Int>()

    /** [classify], remembered per state. Client thread only. */
    fun classOf(state: BlockState): Int = memo.getOrPut(state) {
        classify(state).also { require(it in 1..255) { "layer $id classified $state as $it, outside 1..255" } }
    }
}

/**
 * A feature's handle on its layer: the recorded blocks to read, and enough about them to know when to read again.
 */
class CacheView internal constructor(val layer: CacheLayer, internal val store: SectionStore) : SectionGrid {

    /** Bumped on every change to the records — a block, a section, a load or a clear. Poll it to know when to redo work. */
    @Volatile
    var revision: Long = 0
        internal set

    /** Bumped when every record is forgotten at once, for another lobby or because the player asked. */
    @Volatile
    var generation: Int = 0
        internal set

    /**
     * Whether what was loaded from disk is of this lobby. Null while there is too little to compare, and when nothing was
     * loaded at all.
     */
    var sameLobby: Boolean? = null
        internal set

    /** Sections that came from disk and have not been read fresh yet. Client thread only. */
    internal val fromDisk = LongOpenHashSet()

    private val changed = LongOpenHashSet()

    override fun classAt(x: Int, y: Int, z: Int): Int = store.classAt(x, y, z)

    override fun section(key: Long): ByteArray? = store.section(key)

    /** The keys of every section with a record. */
    fun sectionKeys(): LongArray = store.keys()

    /**
     * The sections whose records changed since this was last called, for a layer with [CacheLayer.trackChanges]. Client
     * thread only.
     */
    fun takeChanged(): LongArray {
        if (changed.isEmpty()) return NONE
        return changed.toLongArray().also { changed.clear() }
    }

    /**
     * Whether what is recorded for the section at [key] can be believed: it was seen on this visit, or it was loaded from
     * disk and the lobby has since proved to be the saved one. Client thread only.
     */
    fun trusted(key: Long): Boolean = sameLobby == true || key !in fromDisk

    internal fun touch(key: Long) {
        if (layer.trackChanges) changed.add(key)
    }

    internal fun forget() {
        changed.clear()
        fromDisk.clear()
        sameLobby = null
        generation++
        revision++
    }

    /** How many 16³ sections are recorded. */
    val sectionCount: Int get() = store.sectionCount

    /** Roughly how much memory the records take. */
    val approximateBytes: Long get() = store.approximateBytes

    private companion object {
        val NONE = LongArray(0)
    }
}
