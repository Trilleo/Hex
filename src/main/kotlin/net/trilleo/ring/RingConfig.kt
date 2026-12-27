package net.trilleo.ring

import com.google.gson.reflect.TypeToken
import net.minecraft.client.Minecraft
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.keybind.KeybindAction
import net.trilleo.keybind.LegacyKeyCodes
import net.trilleo.ring.model.CommandRing
import net.trilleo.ring.model.RingSlice
import net.trilleo.ring.model.SliceKind
import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.item.ItemValue
import net.trilleo.sound.SoundValue
import java.util.*

/**
 * Everything about command rings that is a setting, persisted at `config/hex/command_rings.json`.
 *
 * [enabled] and [tapRepeat] are nullable for the reason every default-on switch in this mod is: GSON leaves an
 * absent `boolean` at `false`. Read them through [RingConfig.active] and [RingConfig.tapRepeat].
 *
 * @property radius the ring's outer radius in GUI pixels.
 * @property background the fill of a slice that has no colour of its own, with alpha.
 * @property highlight the fill of the slice under the pointer, with alpha.
 * @property dwellMs how long the pointer rests on a sub-ring slice (or the Back slice) before it opens.
 * @property hoverSound played as the pointer moves onto a slice; `""` for silence.
 * @property runSound played when a slice runs; `""` for silence.
 */
data class RingSettings(
    var enabled: Boolean? = null,
    var rings: MutableList<CommandRing> = mutableListOf(),
    var radius: Double = 90.0,
    var background: String = "#B0101010",
    var highlight: String = "#C04A90E2",
    var labels: Boolean? = null,
    var tapRepeat: Boolean? = null,
    var dwellMs: Double = 350.0,
    var hoverSound: String = "minecraft:ui.button.click",
    var hoverPitch: Double = 1.8,
    var hoverVolume: Double = 0.25,
    var runSound: String = "minecraft:block.note_block.pling",
    var runPitch: Double = 1.4,
    var runVolume: Double = 0.6,
)

/** Loads and holds the singleton [RingSettings]. */
object RingConfig {
    private val config = JsonConfig(
        name = "command_rings",
        type = object : TypeToken<RingSettings>() {}.type,
        default = { RingSettings() },
        normalizer = ::normalize,
    )

    const val RADIUS_MIN: Double = 50.0
    const val RADIUS_MAX: Double = 160.0
    const val DWELL_MIN: Double = 100.0
    const val DWELL_MAX: Double = 1500.0

    /** More than this and a slice is too narrow to flick onto, and too narrow to draw a label in. */
    const val SLICES_MAX: Int = 12

    var settings: RingSettings = RingSettings()
        private set

    val handle = ConfigRegistry.register(
        ConfigHandle(
            config,
            adopt = { settings = it },
            current = { settings },
            // A profile switch can swap the rings out from under an open one; the slice it is holding may be gone.
            afterReload = { RingState.close(Minecraft.getInstance()) },
        ),
    )

    /** Whether the feature is switched on, treating an absent key as on. */
    val active: Boolean get() = settings.enabled != false

    /** Whether a quick tap repeats the last slice, treating an absent key as on. */
    val tapRepeat: Boolean get() = settings.tapRepeat != false

    /** Whether slices without an icon show their label on the ring, treating an absent key as on. */
    val labels: Boolean get() = settings.labels != false

    fun load() = handle.loadInitial()

    fun save() = handle.saveNow()

    fun markDirty() = handle.markDirty()

    fun normalizeNow() = handle.json.normalize(settings)

    fun byId(id: String): CommandRing? = settings.rings.firstOrNull { it.id == id }

    /** The ring whose name matches [name] ignoring case, or null. */
    fun byName(name: String): CommandRing? =
        settings.rings.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    /** A name like [wanted] that no ring other than [except] holds, suffixed if it has to be. */
    fun uniqueName(wanted: String, except: CommandRing? = null): String {
        val base = wanted.trim().ifBlank { "Ring" }
        val taken = settings.rings.filter { it !== except }.mapTo(HashSet()) { it.name.lowercase(Locale.ROOT) }
        if (base.lowercase(Locale.ROOT) !in taken) return base
        var n = 2
        while ("${base.lowercase(Locale.ROOT)} $n" in taken) n++
        return "$base $n"
    }

    /** Repairs a loaded value: nulls GSON left behind, ids, out-of-range numbers and colours. */
    private fun normalize(settings: RingSettings) {
        val stock = RingSettings()
        @Suppress("SENSELESS_COMPARISON")
        if (settings.rings == null) settings.rings = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        settings.rings.removeAll { it == null }

        settings.radius = settings.radius.sane(stock.radius).coerceIn(RADIUS_MIN, RADIUS_MAX)
        settings.dwellMs = settings.dwellMs.sane(stock.dwellMs).coerceIn(DWELL_MIN, DWELL_MAX)

        // Both ring colours draw something you have to be able to see, so neither has a "none".
        @Suppress("SENSELESS_COMPARISON")
        settings.background = if (settings.background == null || ColorValue.isNone(settings.background)) {
            stock.background
        } else {
            ColorValue.normalize(settings.background, alpha = true)
        }
        @Suppress("SENSELESS_COMPARISON")
        settings.highlight = if (settings.highlight == null || ColorValue.isNone(settings.highlight)) {
            stock.highlight
        } else {
            ColorValue.normalize(settings.highlight, alpha = true)
        }

        // Silence is a real choice for both sounds, so a blank survives; only a missing key takes the default.
        @Suppress("SENSELESS_COMPARISON")
        settings.hoverSound = if (settings.hoverSound == null) stock.hoverSound else SoundValue.normalize(settings.hoverSound)
        @Suppress("SENSELESS_COMPARISON")
        settings.runSound = if (settings.runSound == null) stock.runSound else SoundValue.normalize(settings.runSound)
        settings.hoverPitch = settings.hoverPitch.sane(stock.hoverPitch).takeIf { it > 0.0 } ?: stock.hoverPitch
        settings.runPitch = settings.runPitch.sane(stock.runPitch).takeIf { it > 0.0 } ?: stock.runPitch
        settings.hoverVolume = settings.hoverVolume.sane(stock.hoverVolume).coerceIn(0.0, 1.0)
        settings.runVolume = settings.runVolume.sane(stock.runVolume).coerceIn(0.0, 1.0)

        val seenRings = HashSet<String>()
        settings.rings.forEach { normalizeRing(it, seenRings) }
    }

    private fun normalizeRing(ring: CommandRing, seen: MutableSet<String>) {
        @Suppress("SENSELESS_COMPARISON")
        if (ring.id == null) ring.id = ""
        @Suppress("SENSELESS_COMPARISON")
        if (ring.name == null) ring.name = ""
        @Suppress("SENSELESS_COMPARISON")
        if (ring.slices == null) ring.slices = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        ring.slices.removeAll { it == null }

        if (ring.id.isBlank() || !seen.add(ring.id)) {
            ring.id = UUID.randomUUID().toString()
            seen.add(ring.id)
        }
        ring.name = ring.name.trim().ifBlank { "Ring" }
        ring.scancode = LegacyKeyCodes.migrate(ring.scancode, ring.keyCode)
        ring.keyCode = -1
        if (ring.slices.size > SLICES_MAX) ring.slices = ring.slices.take(SLICES_MAX).toMutableList()

        val seenSlices = HashSet<String>()
        ring.slices.forEach { normalizeSlice(it, seenSlices) }
    }

    private fun normalizeSlice(slice: RingSlice, seen: MutableSet<String>) {
        @Suppress("SENSELESS_COMPARISON")
        if (slice.id == null) slice.id = ""
        @Suppress("SENSELESS_COMPARISON")
        if (slice.label == null) slice.label = ""
        @Suppress("SENSELESS_COMPARISON")
        if (slice.icon == null) slice.icon = ""
        @Suppress("SENSELESS_COMPARISON")
        if (slice.color == null) slice.color = ""
        // An unknown kind arrives as null too, and the safe reading of a slice nobody understands is "run nothing".
        @Suppress("SENSELESS_COMPARISON")
        if (slice.kind == null) slice.kind = SliceKind.COMMANDS
        @Suppress("SENSELESS_COMPARISON")
        if (slice.actions == null) slice.actions = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        slice.actions.removeAll { it == null }
        slice.actions.forEach { action ->
            @Suppress("SENSELESS_COMPARISON")
            if (action.command == null) action.command = ""
            action.delayTicks = action.delayTicks.coerceAtLeast(0)
        }
        @Suppress("SENSELESS_COMPARISON")
        if (slice.subRing == null) slice.subRing = ""
        @Suppress("SENSELESS_COMPARISON")
        if (slice.islands == null) slice.islands = ""

        if (slice.id.isBlank() || !seen.add(slice.id)) {
            slice.id = UUID.randomUUID().toString()
            seen.add(slice.id)
        }
        slice.icon = ItemValue.normalizeIcon(slice.icon)
        slice.color = ColorValue.normalize(slice.color, alpha = false)
        slice.islands = LocationValue.normalize(slice.islands)
    }

    /** A new slice that runs [command], not yet added to any ring. */
    fun newSlice(label: String = "", command: String = "", icon: String = ""): RingSlice = RingSlice().apply {
        id = UUID.randomUUID().toString()
        this.label = label
        this.icon = icon
        if (command.isNotEmpty()) actions.add(KeybindAction().apply { this.command = command })
    }

    private fun Double.sane(fallback: Double): Double = if (isFinite()) this else fallback
}
