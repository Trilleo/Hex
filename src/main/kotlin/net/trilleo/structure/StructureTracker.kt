package net.trilleo.structure

import net.minecraft.ChatFormatting
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.sound.SoundPlayer
import net.trilleo.structure.scan.Find
import net.trilleo.structure.scan.Hollows
import net.trilleo.structure.scan.HollowsMap
import net.trilleo.structure.scan.Ledger
import net.trilleo.structure.scan.NameTags
import net.trilleo.structure.scan.ScanResult
import net.trilleo.structure.scan.Scanner
import net.trilleo.structure.scan.Signatures
import net.trilleo.structure.scan.Source
import net.trilleo.structure.scan.Spot
import net.trilleo.structure.scan.StructureKind
import net.trilleo.structure.scan.Subject
import net.trilleo.structure.scan.Teaching
import net.trilleo.structure.scan.Zone
import net.trilleo.util.Notify
import net.trilleo.worldcache.CacheView
import net.trilleo.worldcache.WorldCache
import org.slf4j.LoggerFactory
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Keeps track of the structures in the present lobby: hands what the world cache records to the [Scanner], looks at whose
 * names are over their heads and at what the sidebar calls the place, and puts it all into the [ledger].
 *
 * The scanner runs on a thread of its own, one run at a time, whenever something was recorded that matters to it. A saved
 * lobby is only looked at once the world cache is sure that it is this one: hearing about a structure that was in another
 * lobby is worse than hearing about one a few seconds later.
 */
object StructureTracker {

    private val LOGGER = LoggerFactory.getLogger("hex/structures")

    private lateinit var view: CacheView

    var ledger = Ledger()
        private set

    /** The find the player is being guided to, if any. */
    var guiding: Find? = null
        private set

    /** Which chunk columns have been seen. See [ScanResult.explored]. */
    var explored: BooleanArray = BooleanArray(0)
        private set

    /** Bumped whenever [ledger] or [explored] may have changed, for whatever shows them. */
    var revision: Int = 0
        private set

    private val worker: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "hex-structures").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }

    /** A finished run and the number of the lobby and scanner it was for. */
    private val result = AtomicReference<Pair<Int, ScanResult>?>(null)

    @Volatile
    private var scanning = false

    /** Goes up when results still on their way are no longer wanted. */
    private var run = 0

    private var scanner: Scanner? = null
    private var taughtRevision = -1

    /** Sections to look at next. */
    private val due = HashSet<Long>()

    /** Sections from a saved lobby that may not be this one. */
    private val doubtful = HashSet<Long>()
    private var claimed = 0
    private var terrain: Map<Zone, Set<Int>> = emptyMap()

    private var generation = -1
    private var server: String? = null
    private var recalled = false
    private var ticks = 0

    /** What was known about lobbies the player has left, by server id. The oldest goes when there are too many. */
    private val lobbies = LinkedHashMap<String, Ledger>()

    fun init(view: CacheView) {
        this.view = view
    }

    /** Whether the finder should be doing anything at all right now. */
    fun live(): Boolean = StructureConfig.settings.enabled && SkyblockLocation.current == Hollows.ISLAND

    /** What to show the player, nearest first. Put together once a tick; empty anywhere but in the Hollows. */
    var visible: List<Find> = emptyList()
        private set

    /** The kinds the player wants to see of which none has turned up, in the order they are listed everywhere. */
    fun missing(): List<StructureKind> = StructureKind.entries.filter { kind ->
        StructureConfig.settings.style(kind).show && ledger.finds.none { it.subject == Subject.Known(kind) }
    }

    /** How much of the place a [kind] can be in has been seen, from 0 to 1. */
    fun explored(kind: StructureKind): Double = HollowsMap.share(explored, kind.zone)

    fun here(client: Minecraft): Spot? = client.player?.blockPosition()?.let(::spot)

    // ---- tick --------------------------------------------------------------------------------------------------------

    fun tick(client: Minecraft) {
        val level = client.level
        val here = here(client)
        if (!live() || level == null || here == null) {
            visible = emptyList()
            return
        }
        track(client, level, here)
        visible = ledger.finds.filter { StructureNames.wanted(it) && !it.hidden }.sortedBy { it.spot.distanceSq(here) }
    }

    private fun track(client: Minecraft, level: ClientLevel, here: Spot) {
        if (view.generation != generation) newLobby()
        WorldCache.serverOf(view)?.let { server = it }

        takeResult(client)
        if (++ticks % INTERVAL_TICKS != 0) return

        recall()
        val met = ArrayList<Find>()
        lookAround(level, met)
        lookAtSidebar(here, met)
        if (met.isNotEmpty()) {
            revision++
            announce(client, met)
        }
        if (ledger.arrive(here).isNotEmpty()) revision++
        guiding?.let { if (it !in ledger.finds || it.spot.within(here, it.subject.arrival)) guiding = null }
        scan()
    }

    private fun newLobby() {
        val left = server
        if (left != null && ledger.finds.isNotEmpty()) {
            lobbies.remove(left)
            lobbies[left] = ledger
            if (lobbies.size > MOST_LOBBIES) lobbies.remove(lobbies.keys.first())
        }
        generation = view.generation
        server = null
        recalled = false
        ledger = Ledger()
        guiding = null
        explored = BooleanArray(0)
        terrain = emptyMap()
        startOver()
        revision++
    }

    /** Has everything that is recorded looked at again by a new scanner. */
    private fun startOver() {
        run++
        scanner = null
        due.clear()
        doubtful.clear()
    }

    /** Brings back what was known from an earlier visit, once there is no doubt that it is the same lobby. */
    private fun recall() {
        if (recalled || view.sameLobby != true) return
        recalled = true
        val earlier = server?.let { lobbies.remove(it) } ?: return
        ledger.recall(earlier)
        revision++
    }

    // ---- blocks ------------------------------------------------------------------------------------------------------

    private fun scan() {
        if (taughtRevision != TaughtConfig.revision) {
            taughtRevision = TaughtConfig.revision
            startOver()
        }
        val changed = view.takeChanged()
        val scanner = scanner ?: Scanner(view, Signatures.all + TaughtConfig.templates()).also {
            this.scanner = it
            view.sectionKeys().forEach(::sort)
        }
        changed.forEach(::sort)
        val settled = doubtful.filter { view.trusted(it) }
        doubtful.removeAll(settled.toSet())
        due.addAll(settled)

        val claims = ledger.claimed()
        if (scanning || (due.isEmpty() && claims.size == claimed)) return
        scanning = true
        claimed = claims.size
        val keys = due.toLongArray()
        due.clear()
        val run = run
        worker.execute {
            try {
                result.set(run to scanner.update(keys, claims))
            } catch (e: Exception) {
                LOGGER.warn("Could not look for structures", e)
            } finally {
                scanning = false
            }
        }
    }

    private fun sort(key: Long) {
        if (view.trusted(key)) due += key else doubtful += key
    }

    private fun takeResult(client: Minecraft) {
        val (from, found) = result.getAndSet(null) ?: return
        if (from != run) return
        explored = found.explored
        terrain = found.terrain
        val fresh = ledger.see(found.sightings)
        revision++
        announce(client, fresh)
    }

    // ---- everything else ---------------------------------------------------------------------------------------------

    private fun lookAround(level: ClientLevel, met: MutableList<Find>) {
        for (entity in level.entitiesForRendering()) {
            val name = entity.customName?.string ?: continue
            val resident = NameTags.read(name) ?: continue
            val spot = spot(entity.blockPosition())
            val zone = resident.kind.zone
            if (Hollows.inNucleus(spot.x, spot.y, spot.z)) continue
            if (zone != null && !Hollows.near(zone, spot.x, spot.y, spot.z)) continue
            ledger.meet(resident.kind, spot, if (resident.stays) Source.RESIDENT else Source.ROAMER)?.let { met += it }
        }
    }

    /** The sidebar only names the large structures, and lags behind a warp to the Nucleus. */
    private fun lookAtSidebar(here: Spot, met: MutableList<Find>) {
        if (Hollows.inNucleus(here.x, here.y, here.z)) return
        val kind = SkyblockLocation.area?.let { StructureKind.byArea(it) } ?: return
        ledger.meet(kind, here, Source.AREA)?.let { met += it }
    }

    // ---- telling the player ------------------------------------------------------------------------------------------

    /** Unknown structures are left to the map and the waypoints: most of them are not worth being interrupted for. */
    private fun announce(client: Minecraft, fresh: List<Find>) {
        val s = StructureConfig.settings
        val news = fresh.filter {
            StructureNames.wanted(it) && !it.hidden && !it.visited && it.subject != Subject.Unknown && it.source != Source.AREA
        }
        if (news.isEmpty()) return
        SoundPlayer.play(client, s.foundSound, s.foundPitch, s.foundVolume)
        if (!s.announce) return
        if (news.size <= MOST_LINES) {
            news.forEach { Notify.chat(client, line(client, "hex.structures.found", it), ChatFormatting.GRAY) }
        } else {
            val names = Component.empty()
            news.forEachIndexed { i, find ->
                if (i > 0) names.append(Component.translatable("hex.structures.list_separator"))
                names.append(name(find))
            }
            Notify.chat(client, Component.translatable("hex.structures.found_many", news.size, names), ChatFormatting.GRAY)
        }
    }

    private fun name(find: Find): MutableComponent =
        StructureNames.of(find.subject).copy().withColor(StructureNames.color(find) and 0xFFFFFF)

    /** `Key Guardian at 342 120 410, 85m away [Guide]`, the coordinates to copy and the last part to click. */
    fun line(client: Minecraft, key: String, find: Find): Component {
        val coordinates = StructureNames.coordinates(find.spot)
        val place = Component.literal(coordinates).withStyle {
            it.withColor(ChatFormatting.WHITE)
                .withClickEvent(ClickEvent.CopyToClipboard(coordinates))
                .withHoverEvent(HoverEvent.ShowText(Component.translatable("hex.structures.copy")))
        }
        val guide = Component.translatable("hex.structures.guide_link").withStyle {
            it.withColor(ChatFormatting.YELLOW)
                .withClickEvent(ClickEvent.RunCommand("hexa structures guide ${find.id}"))
                .withHoverEvent(HoverEvent.ShowText(Component.translatable("hex.structures.guide_link.tooltip")))
        }
        return Component.translatable(key, name(find), place, distance(client, find), guide)
    }

    /** How far away [find] is, in blocks. */
    fun distance(client: Minecraft, find: Find): Int {
        val here = here(client) ?: return 0
        return sqrt(here.distanceSq(find.spot).toDouble()).roundToInt()
    }

    /** Points the way to [find], or stops doing so. */
    fun guide(find: Find?) {
        guiding = find
        revision++
    }

    fun hide(find: Find, hidden: Boolean) {
        find.hidden = hidden
        if (hidden && guiding === find) guiding = null
        revision++
    }

    // ---- teaching ----------------------------------------------------------------------------------------------------

    /**
     * Learns the structure around [at] under [name]. When that is what Hex calls one it already knows, this becomes another
     * way to recognise that one. Returns what to tell the player.
     */
    fun teach(name: String, at: Spot): Component {
        if (!live()) return Component.translatable("hex.structures.teach.away")
        val ground = terrain[Hollows.zoneAt(at.x, at.y, at.z)].orEmpty()
        val cells = when (val sample = Teaching.sample(view, at, ground)) {
            is Teaching.Sample.Good -> sample.cells
            is Teaching.Sample.TooPlain -> return Component.translatable("hex.structures.teach.plain", sample.blocks, sample.types)
        }
        val kind = StructureKind.entries.firstOrNull {
            it.id.replace('_', ' ').equals(name, ignoreCase = true) || StructureNames.of(it).string.equals(name, ignoreCase = true)
        }
        TaughtConfig.list.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let(::disown)
        val taught = TaughtStructure(UUID.randomUUID().toString(), name, kind?.id.orEmpty(), Teaching.encode(cells).toMutableList())
        if (!TaughtConfig.add(taught)) return Component.translatable("hex.structures.teach.full", TaughtConfig.MOST)

        // Known from here on, without waiting for a scan to come to the same conclusion.
        ledger.adopt(taught.subject, at)
        revision++
        return Component.translatable("hex.structures.teach.done", Component.literal(name), cells.size)
    }

    fun forget(taught: TaughtStructure) {
        TaughtConfig.remove(taught)
        disown(taught)
        revision++
    }

    /** Drops the finds of [taught]. Those of a structure Hex knows by itself stay: they may be right all the same. */
    private fun disown(taught: TaughtStructure) {
        if (taught.subject is Subject.Taught) ledger.forget(taught.subject)
    }

    /** One line of status for `/hexa structures status`. */
    fun status(): Component = when {
        !StructureConfig.settings.enabled -> Component.translatable("hex.structures.status.off")
        !live() -> Component.translatable("hex.structures.status.away")
        else -> Component.translatable(
            "hex.structures.status.on",
            visible.size,
            percent(HollowsMap.share(explored, null)),
            WorldCache.serverOf(view) ?: "-",
        )
    }

    fun percent(share: Double): Int = (share * 100).toInt()

    private fun spot(pos: BlockPos) = Spot(pos.x, pos.y, pos.z)

    /** Twice a second is often enough for something that takes a minute to walk to. */
    private const val INTERVAL_TICKS = 10

    /** How many finds at once get a line each. A saved lobby can bring a dozen. */
    private const val MOST_LINES = 3
    private const val MOST_LOBBIES = 8
}
