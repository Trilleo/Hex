package net.trilleo.scatha

import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.util.Notify
import net.trilleo.worldcache.CacheView
import net.trilleo.worldcache.WorldCache
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/**
 * Decides which tunnel to suggest next, notices the player digging it, and notices them finishing it.
 *
 * ### The loop
 *
 *  1. A [TunnelSearch] runs on a worker thread against the live world cache, every few seconds — sooner when there
 *     is no suggestion. Its best result becomes the [target].
 *  2. When the player steps into the target's cut, it becomes the tunnel being dug, [digging], and a search for the
 *     one after it starts straight away, so the next suggestion is ready by the time this one is done.
 *  3. When the far end of the dug tunnel is open, it is done: the next target is announced.
 *
 * ### Staying put
 *
 * A suggestion that keeps jumping as the player walks is worse than none, so the target only changes when it stops
 * qualifying — someone dug into it, a gemstone turned up — or when a search finds one clearly better
 * ([SWITCH_MARGIN]). The player can always move on with skip, and a skipped tunnel is not suggested again in this
 * lobby.
 */
object ScathaPlanner {

    private lateinit var view: CacheView

    /** The suggested next tunnel, or null. */
    @Volatile
    var target: Tunnel? = null
        private set

    /** The tunnel the player is digging now, or null. */
    var digging: Tunnel? = null
        private set

    /** How far along [digging] the player has got, in blocks. */
    var progress: Int = 0
        private set

    /** Gemstones in line ahead of the player, packed with [TunnelSearch.pack]. */
    var gemsAhead: LongArray = LongArray(0)
        private set
    var gemsAheadCount: Int = 0
        private set

    /** Tunnels the player skipped in this lobby. */
    private val skipped = ArrayList<Tunnel>()

    private val worker: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "hex-scatha-search").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }
    private val result = AtomicReference<Pair<Int, List<Tunnel>>?>(null)

    /** Bumped by [reset], so a search started in the last lobby cannot land in this one. */
    @Volatile
    private var generation = 0

    /** The level the current state belongs to. A new one is a new lobby, even on the same island. */
    private var level: Any? = null

    @Volatile
    private var searching = false
    private var ticksSinceSearch = Int.MAX_VALUE / 2
    private var ticksSinceCheck = 0
    private var announcePending = false
    private var lastRevision = -1L

    fun init(view: CacheView) {
        this.view = view
    }

    /** Whether the finder should be doing anything at all right now. */
    fun live(): Boolean = ScathaConfig.settings.enabled && SkyblockLocation.current == ScathaBlocks.ISLAND

    fun reset() {
        generation++
        target = null
        digging = null
        progress = 0
        gemsAheadCount = 0
        skipped.clear()
        result.set(null)
        ticksSinceSearch = Int.MAX_VALUE / 2
        announcePending = false
    }

    fun tick(client: Minecraft) {
        val player = client.player
        if (!live() || player == null) {
            if (target != null || digging != null || gemsAheadCount > 0) reset()
            return
        }
        if (client.level !== level) {
            reset()
            level = client.level
        }
        val px = Mth.floor(player.x)
        val py = Mth.floor(player.y)
        val pz = Mth.floor(player.z)

        takeResult(client)
        followDigging(client, px, py, pz)

        // Stepped into the suggestion: it is being dug now, and the next one is wanted.
        target?.let { t ->
            if (t.cuts(px, py, pz) || t.cuts(px, py + 1, pz)) {
                digging = t
                progress = 0
                target = null
                requestSearchSoon()
            }
        }

        if (++ticksSinceCheck >= CHECK_INTERVAL_TICKS) {
            ticksSinceCheck = 0
            recheckTarget()
        }

        ticksSinceSearch++
        val due = if (target == null) EMPTY_SEARCH_INTERVAL_TICKS else SEARCH_INTERVAL_TICKS
        if (!searching && ticksSinceSearch >= due && view.revision != lastRevision) launch(px, py, pz)
        else if (!searching && ticksSinceSearch >= STALE_SEARCH_TICKS) launch(px, py, pz)

        scanAhead(player.yRot, px, py, pz)
    }

    // ---- searching -----------------------------------------------------------------------------------------------

    private fun params(): TunnelSearch.Params {
        val s = ScathaConfig.settings
        return TunnelSearch.Params(
            headings = s.axis.headings,
            length = s.tunnelLength,
            maxGems = s.maxGems,
            minY = Int.MIN_VALUE / 2,
            maxY = s.maxY,
            radius = s.searchRadius,
            gemCost = s.gemPenalty,
        )
    }

    private fun launch(px: Int, py: Int, pz: Int) {
        searching = true
        ticksSinceSearch = 0
        lastRevision = view.revision
        val params = params()
        val avoid = ArrayList<Tunnel>(skipped).also { list -> digging?.let { list += it } }
        val grid = view
        val gen = generation
        worker.execute {
            try {
                result.set(gen to TunnelSearch(grid, params).find(px, py, pz, avoid))
            } catch (e: Exception) {
                // A cache that changed under the search, most likely. The next one will do.
                result.set(gen to emptyList())
            } finally {
                searching = false
            }
        }
    }

    private fun requestSearchSoon() {
        ticksSinceSearch = Int.MAX_VALUE / 2
        lastRevision = -1
    }

    private fun takeResult(client: Minecraft) {
        val (gen, found) = result.getAndSet(null) ?: return
        if (gen != generation) return
        val best = found.firstOrNull { t -> skipped.none { it == t } }
        // The search costs the current target's walk from where the player is now; the stored one is from wherever
        // they were when it was found, and comparing against that would favour switching for no reason.
        val current = target?.let { t -> found.firstOrNull { it == t } ?: t }
        target = when {
            best == null -> current
            current == null -> best
            best.efficiency > current.efficiency * SWITCH_MARGIN -> best
            else -> current
        }
        if (announcePending && target != null) {
            announcePending = false
            announce(client, target!!)
        }
    }

    /** Re-costs the target against the cache as it is now, and drops it when it no longer qualifies. */
    private fun recheckTarget() {
        val t = target ?: return
        val fresh = TunnelSearch(view, params()).recheck(t)
        if (fresh == null) {
            target = null
            requestSearchSoon()
        } else {
            target = fresh
        }
    }

    /** Moves on from the current suggestion and does not offer it again in this lobby. */
    fun skip(client: Minecraft) {
        val t = target
        if (t == null) {
            Notify.chat(client, Component.translatable("hex.scatha.none"))
            return
        }
        skipped += t
        if (skipped.size > MAX_SKIPPED) skipped.removeAt(0)
        target = null
        announcePending = true
        requestSearchSoon()
        Notify.chat(client, Component.translatable("hex.scatha.skipped"))
    }

    // ---- digging -------------------------------------------------------------------------------------------------

    private fun followDigging(client: Minecraft, px: Int, py: Int, pz: Int) {
        val t = digging ?: return
        val along = t.alongTunnel(px, pz)
        if (along >= 0 && abs(py - t.y) <= 1) progress = maxOf(progress, along)

        val endOpen = view.classAt(t.endX, t.y, t.endZ) == ScathaClass.OPEN &&
            view.classAt(t.endX, t.y + 1, t.endZ) == ScathaClass.OPEN
        if (endOpen || progress >= t.length) {
            digging = null
            progress = 0
            if (ScathaConfig.settings.announce) {
                val next = target
                if (next != null) announce(client, next) else announcePending = true
            }
            return
        }

        // Wandered off: the player has given up on this one.
        val offLine = if (t.heading.isXAxis) abs(pz - t.originZ) else abs(px - t.originX)
        if (offLine > ABANDON_DISTANCE || abs(py - t.y) > ABANDON_DISTANCE) {
            digging = null
            progress = 0
        }
    }

    private fun announce(client: Minecraft, t: Tunnel) {
        if (!ScathaConfig.settings.announce) return
        val player = client.player ?: return
        val dx = t.originX + 0.5 - player.x
        val dz = t.originZ + 0.5 - player.z
        val distance = Math.round(Math.sqrt(dx * dx + dz * dz)).toInt()
        Notify.chat(
            client,
            Component.translatable(
                "hex.scatha.next",
                distance,
                Component.translatable("hex.scatha.heading.${t.heading.name.lowercase()}"),
                t.gems.size,
            ),
        )
    }

    // ---- ahead ---------------------------------------------------------------------------------------------------

    /**
     * Finds gemstones in line ahead of where the player faces, at feet and head height: through the open tunnel in
     * front if there is one, then on through the rock until the next open space.
     */
    private fun scanAhead(yaw: Float, px: Int, py: Int, pz: Int) {
        if (!ScathaConfig.settings.markGemsAhead) {
            gemsAheadCount = 0
            return
        }
        val heading = Heading.ofYaw(yaw)
        val distance = ScathaConfig.settings.aheadDistance
        if (gemsAhead.size < distance * 2) gemsAhead = LongArray(distance * 2)
        var n = 0
        var inRock = false
        for (i in 1..distance) {
            val x = px + heading.dx * i
            val z = pz + heading.dz * i
            val feet = view.classAt(x, py, z)
            val head = view.classAt(x, py + 1, z)
            val open = feet == ScathaClass.OPEN && head == ScathaClass.OPEN
            if (open && inRock) break
            if (!open) inRock = true
            if (ScathaClass.isGem(feet)) gemsAhead[n++] = TunnelSearch.pack(x, py, z)
            if (ScathaClass.isGem(head)) gemsAhead[n++] = TunnelSearch.pack(x, py + 1, z)
        }
        gemsAheadCount = n
    }

    /** One line of status for `/hexa scatha`. */
    fun status(): Component {
        if (!ScathaConfig.settings.enabled) return Component.translatable("hex.scatha.status.off")
        if (SkyblockLocation.current != ScathaBlocks.ISLAND) return Component.translatable("hex.scatha.status.away")
        val t = target ?: return Component.translatable("hex.scatha.status.searching", view.sectionCount)
        return Component.translatable(
            "hex.scatha.status.target",
            t.startX, t.y, t.startZ,
            Component.translatable("hex.scatha.heading.${t.heading.name.lowercase()}"),
            t.gems.size,
            WorldCache.serverOf(view) ?: "-",
        )
    }

    /** Ticks between target re-checks. Cheap — one tunnel's worth of blocks. */
    private const val CHECK_INTERVAL_TICKS = 20

    /** Between searches when there is a target, and when there is none yet. */
    private const val SEARCH_INTERVAL_TICKS = 100
    private const val EMPTY_SEARCH_INTERVAL_TICKS = 30

    /** Search again after this long even if nothing in the cache changed — the player has walked. */
    private const val STALE_SEARCH_TICKS = 300

    /** A new suggestion has to be this much better to replace the one already shown. */
    private const val SWITCH_MARGIN = 1.25

    /** How far off its line a player may stray before the tunnel being dug is given up on. */
    private const val ABANDON_DISTANCE = 6

    private const val MAX_SKIPPED = 32
}
