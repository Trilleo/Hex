package net.trilleo.structure

import com.google.gson.reflect.TypeToken
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.sound.SoundValue
import net.trilleo.structure.scan.StructureKind
import net.trilleo.structure.scan.Subject
import net.trilleo.structure.scan.Teaching
import net.trilleo.structure.scan.Template
import net.trilleo.util.Chroma
import java.util.*

/** What happens to the waypoint of a structure the player has been to. */
enum class VisitedStyle { KEEP, DIM, HIDE }

/** How one kind of structure is shown. */
class KindStyle(var show: Boolean = true, var color: String = "")

/**
 * Settings for the structure finder, persisted at `config/hex/structures.json`.
 *
 * @property enabled master switch. Off by default: finding things through walls is not what every server allows, and it
 *   should be the player who decides on that.
 * @property kinds by [StructureKind.id], whether and how to show each kind. Has every kind after loading.
 * @property unknown whether to point out structures that match nothing Hex knows.
 * @property waypoints labels in the world.
 * @property beams a line up from each structure that is near, and from the one being guided to.
 * @property visited what becomes of a waypoint once the player has been there.
 * @property announce a line in chat for each new find.
 * @property map the map on the screen while playing.
 * @property mapSize its width and height, in GUI pixels.
 * @property mapX where it is, as a share of the room there is to move it in, so that it stays on every screen.
 * @property chromaSeconds one trip round the rainbow, for any colour set to chroma.
 */
data class StructureSettings(
    var enabled: Boolean = false,
    var kinds: MutableMap<String, KindStyle> = LinkedHashMap(),
    var unknown: Boolean = true,
    var unknownColor: String = "#BBBBBB",
    var taughtColor: String = "#FFFFFF",
    var waypoints: Boolean = true,
    var beams: Boolean = true,
    var visited: VisitedStyle = VisitedStyle.DIM,
    var announce: Boolean = true,
    var foundSound: String = "minecraft:entity.experience_orb.pickup",
    var foundPitch: Double = 1.0,
    var foundVolume: Double = 1.0,
    var map: Boolean = true,
    var mapSize: Int = 100,
    var mapX: Double = 1.0,
    var mapY: Double = 0.0,
    var chromaSeconds: Double = Chroma.SECONDS_DEFAULT,
) {
    fun style(kind: StructureKind): KindStyle = kinds.getOrPut(kind.id) { StructureConfig.defaultStyle(kind) }
}

object StructureConfig {
    const val MAP_SIZE_MIN = 60
    const val MAP_SIZE_MAX = 240
    private const val PITCH_MIN = 0.5
    private const val PITCH_MAX = 2.0

    private val defaults = StructureSettings()

    /** Lava to fish worms in is no structure, and there is a lot of it, so it is only shown to who asks for it. */
    fun defaultStyle(kind: StructureKind) = KindStyle(show = kind != StructureKind.WORM_FISHING, color = kind.color)

    private val config = JsonConfig(
        name = "structures",
        type = object : TypeToken<StructureSettings>() {}.type,
        default = { StructureSettings().also(::normalize) },
        normalizer = ::normalize,
    )

    private fun normalize(s: StructureSettings) {
        // GSON leaves an absent field null despite the non-null Kotlin type.
        @Suppress("SENSELESS_COMPARISON")
        if (s.kinds == null) s.kinds = LinkedHashMap()
        for (kind in StructureKind.entries) {
            val style = s.style(kind)
            style.color = color(style.color, kind.color)
        }
        s.unknownColor = color(s.unknownColor, defaults.unknownColor)
        s.taughtColor = color(s.taughtColor, defaults.taughtColor)
        @Suppress("SENSELESS_COMPARISON")
        if (s.visited == null) s.visited = defaults.visited
        // Silence is a real choice, so a blank survives; only a missing key takes the default.
        @Suppress("SENSELESS_COMPARISON")
        s.foundSound = if (s.foundSound == null) defaults.foundSound else SoundValue.normalize(s.foundSound)
        s.foundPitch = s.foundPitch.coerceIn(PITCH_MIN, PITCH_MAX)
        s.foundVolume = s.foundVolume.coerceIn(0.0, 1.0)
        s.mapSize = s.mapSize.coerceIn(MAP_SIZE_MIN, MAP_SIZE_MAX)
        s.mapX = s.mapX.coerceIn(0.0, 1.0)
        s.mapY = s.mapY.coerceIn(0.0, 1.0)
        s.chromaSeconds = s.chromaSeconds.coerceIn(Chroma.SECONDS_MIN, Chroma.SECONDS_MAX)
    }

    /** Every colour here draws something the player has to see, so none of them has a "none". */
    private fun color(value: String?, fallback: String): String =
        if (value == null || ColorValue.isNone(value)) fallback else ColorValue.normalize(value, alpha = false)

    var settings: StructureSettings = StructureSettings()
        private set

    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }),
    )

    fun load() {
        handle.loadInitial()
        TaughtConfig.load()
    }

    fun save() = handle.saveNow()

    fun markDirty() = handle.markDirty()
}

/**
 * A structure the player taught Hex.
 *
 * @property kind the [StructureKind.id] when this is a new look for a structure Hex already has a name for, otherwise empty.
 * @property blocks what it is told by. See [Teaching.encode].
 */
class TaughtStructure(
    var id: String = "",
    var name: String = "",
    var kind: String = "",
    var blocks: MutableList<String> = ArrayList(),
) {
    val subject: Subject
        get() = StructureKind.byId(kind)?.let { Subject.Known(it) } ?: Subject.Taught(id)
}

/**
 * The structures the player taught Hex, persisted at `config/hex/taught_structures.json`.
 *
 * A file of their own, outside the profiles: what a structure looks like is a fact about the Hollows rather than a way of
 * playing, and resetting the settings should not cost the player what they have collected.
 */
object TaughtConfig {
    const val MOST = 32

    private val config = JsonConfig(
        name = "taught_structures",
        type = object : TypeToken<MutableList<TaughtStructure>>() {}.type,
        default = { ArrayList<TaughtStructure>() as MutableList<TaughtStructure> },
        normalizer = { list ->
            @Suppress("SENSELESS_COMPARISON")
            list.removeAll { it == null || it.blocks == null || it.name.isNullOrBlank() }
            for (taught in list) {
                @Suppress("SENSELESS_COMPARISON")
                if (taught.kind == null) taught.kind = ""
                @Suppress("SENSELESS_COMPARISON")
                if (taught.id == null || taught.id.isBlank()) taught.id = UUID.randomUUID().toString()
            }
            while (list.size > MOST) list.removeLast()
        },
    )

    var list: MutableList<TaughtStructure> = ArrayList()
        private set

    /** Bumped on every change, so the scanner knows to start over. */
    var revision: Int = 0
        private set

    private val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { list = it; revision++ }, current = { list }, global = true),
    )

    fun load() = handle.loadInitial()

    fun byId(id: String): TaughtStructure? = list.firstOrNull { it.id == id }

    /** Adds [taught], replacing one of the same name. False when there is no room for another. */
    fun add(taught: TaughtStructure): Boolean {
        list.removeAll { it.name.equals(taught.name, ignoreCase = true) }
        if (list.size >= MOST) return false
        list += taught
        changed()
        return true
    }

    fun remove(taught: TaughtStructure) {
        if (list.remove(taught)) changed()
    }

    fun templates(): List<Template> = list.flatMap { Teaching.templates(it.subject, Teaching.decode(it.blocks)) }

    private fun changed() {
        revision++
        handle.saveNow()
    }
}
