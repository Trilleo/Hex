package net.trilleo.finder

import com.google.gson.reflect.TypeToken
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.finder.model.PlaceGroup

/**
 * Settings of the item finder, persisted at `config/hex/item_finder.json`. What it has found is not a setting and is
 * kept apart, by [ItemStore].
 *
 * The switches named after places decide both whether a place is read and whether it is shown, so one that is off holds
 * nothing back that the player would not see.
 *
 * @property warpHome picking an island chest from elsewhere warps to the island first.
 * @property highlightSeconds how long a chest stays marked when it is not opened.
 */
data class FinderSettings(
    var enabled: Boolean = true,
    var island: Boolean = true,
    var minions: Boolean = true,
    var storage: Boolean = true,
    var sacks: Boolean = true,
    var vault: Boolean = true,
    var wardrobe: Boolean = true,
    var bags: Boolean = true,
    var carried: Boolean = true,
    var warpHome: Boolean = true,
    var highlightSlots: Boolean = true,
    var showLine: Boolean = true,
    var color: String = FinderConfig.DEFAULT_COLOR,
    var highlightSeconds: Double = 60.0,
)

object FinderConfig {
    const val DEFAULT_COLOR: String = "#55FF55"
    const val SECONDS_MIN: Double = 10.0
    const val SECONDS_MAX: Double = 300.0

    private val config = JsonConfig(
        name = "item_finder",
        type = object : TypeToken<FinderSettings>() {}.type,
        default = { FinderSettings() },
        normalizer = {
            // GSON can leave a field the file lacks at null, whatever its type says.
            @Suppress("USELESS_ELVIS")
            it.color = ColorValue.normalize(it.color ?: DEFAULT_COLOR, alpha = false).ifBlank { DEFAULT_COLOR }
            it.highlightSeconds = it.highlightSeconds.coerceIn(SECONDS_MIN, SECONDS_MAX)
        },
    )

    var settings: FinderSettings = FinderSettings()
        private set

    val handle = ConfigRegistry.register(ConfigHandle(config, adopt = { settings = it }, current = { settings }))

    fun load() = handle.loadInitial()

    fun save() = handle.saveNow()

    fun markDirty() = handle.markDirty()

    fun covers(group: PlaceGroup): Boolean = settings.enabled && when (group) {
        PlaceGroup.ISLAND -> settings.island
        PlaceGroup.MINIONS -> settings.minions
        PlaceGroup.STORAGE -> settings.storage
        PlaceGroup.SACKS -> settings.sacks
        PlaceGroup.VAULT -> settings.vault
        PlaceGroup.WARDROBE -> settings.wardrobe
        PlaceGroup.BAGS -> settings.bags
        PlaceGroup.CARRIED -> settings.carried
    }
}
