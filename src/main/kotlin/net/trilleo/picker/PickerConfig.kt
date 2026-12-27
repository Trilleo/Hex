package net.trilleo.picker

import com.google.gson.reflect.TypeToken
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.repo.LiveArea
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.Islands
import net.trilleo.skyblock.LocationValue
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.skyblock.item.ItemValue

/**
 * What the item and location pickers remember, persisted at `config/hex/pickers.json`.
 *
 * @property items items chosen anywhere in the mod, the last one first.
 * @property locations the same for places.
 * @property seen areas the player has stood in that no list had, by the island's mode.
 */
data class PickerSettings(
    var items: MutableList<String> = mutableListOf(),
    var locations: MutableList<String> = mutableListOf(),
    var seen: MutableMap<String, MutableList<String>> = mutableMapOf(),
)

/**
 * The pickers' memory, shared by every setting that opens one: the item a reminder waits for is often the item a block
 * rule is about.
 *
 * **Registered as `global`**, for the reason [net.trilleo.color.ColorConfig] gives: this is a record of what the player
 * did, not a setting, and switching profiles must not roll it back.
 */
object PickerConfig {
    /** More than fit on the screen at once would no longer be the recent ones. */
    const val MOST_RECENT: Int = 24

    private const val MOST_SEEN = 80

    private val config = JsonConfig(
        name = "pickers",
        type = object : TypeToken<PickerSettings>() {}.type,
        default = { PickerSettings() },
        normalizer = ::normalize,
    )

    var settings: PickerSettings = PickerSettings()
        private set

    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }, global = true),
    )

    fun load() = handle.loadInitial()

    fun rememberItems(values: List<String>) = remember(settings.items, values, ItemValue::same)

    fun rememberLocations(entries: List<String>) = remember(settings.locations, entries, LocationValue::same)

    private fun remember(list: MutableList<String>, values: List<String>, same: (String, String) -> Boolean) {
        if (values.isEmpty()) return
        values.asReversed().forEach { value ->
            list.removeAll { same(it, value) }
            list.add(0, value)
        }
        while (list.size > MOST_RECENT) list.removeAt(list.size - 1)
        handle.markDirty()
    }

    // ---- areas ---------------------------------------------------------------------------------------

    /** The areas of the island with this [mode] that only the player's own sidebar has told of. */
    fun seenAreas(mode: String): List<LiveArea> = settings.seen[mode].orEmpty().map { LiveArea(it, small = false) }

    private var last: Here? = null

    /**
     * Notes the area the player is in, if no list has it yet. So the picker knows every place the player has been to,
     * new ones and ones only their sidebar names included, and does so without any live data.
     */
    fun tick() {
        val here = SkyblockLocation.here
        if (here === last) return
        last = here
        val title = SkyblockLocation.areaTitle ?: return
        val island = here.island?.let(Islands::find) ?: return
        if (!isArea(title) || Islands.same(title, island.name) || island.areas.any { it.name.equals(title, ignoreCase = true) }) return
        val seen = settings.seen.getOrPut(island.mode) { mutableListOf() }
        if (seen.size >= MOST_SEEN || seen.any { it.equals(title, ignoreCase = true) }) return
        seen += title
        handle.markDirty()
    }

    /** Nothing that a [LocationValue] could not hold. */
    private fun isArea(name: String): Boolean =
        name.length in 2..40 && name.any(Char::isLetter) && LocationValue.SEPARATOR !in name && LocationValue.AREA !in name

    @Suppress("SENSELESS_COMPARISON")
    private fun normalize(settings: PickerSettings) {
        if (settings.items == null) settings.items = mutableListOf()
        if (settings.locations == null) settings.locations = mutableListOf()
        if (settings.seen == null) settings.seen = mutableMapOf()
        settings.items = ItemValue.clean(settings.items).take(MOST_RECENT).toMutableList()
        settings.locations = settings.locations.filterNotNull().flatMap(LocationValue::entries).distinct().take(MOST_RECENT).toMutableList()
        settings.seen = settings.seen.filterValues { it != null }.mapValuesTo(mutableMapOf()) { (_, names) ->
            names.filterNotNull().map { it.trim() }.filter(::isArea).distinctBy { it.lowercase() }.take(MOST_SEEN).toMutableList()
        }
    }
}
