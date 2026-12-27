package net.trilleo.hand

import com.google.gson.annotations.SerializedName
import com.google.gson.reflect.TypeToken
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.skyblock.item.ItemValue

/**
 * The per-item swing list, persisted at `config/hex/swing_items.json`.
 *
 * @property enabled the list's own master switch. Nullable on purpose: GSON leaves an absent `boolean` at the
 *   JVM default of `false`, so a hand-written file that omits the key would load as *disabled* — the opposite
 *   of what omitting a setting should mean. A nullable [Boolean] makes "absent" distinguishable from
 *   "explicitly false"; read it through [SwingItemsConfig.active] rather than directly.
 * @property items the items whose swing is hidden, each an [ItemValue], in the order the editor shows them.
 * @property legacyRules what this list was up to 1.15.1, see [LegacySwingRule]. Always null once loaded.
 */
data class SwingItemSettings(
    var enabled: Boolean? = null,
    var items: MutableList<String> = mutableListOf(),
    @SerializedName("rules") var legacyRules: MutableList<LegacySwingRule?>? = null,
)

/**
 * Legacy: an item as this list kept it before every item in the mod became an [ItemValue]. Only here so that an older
 * file, profile or shared export can be read; [SwingItemsConfig] turns it into one.
 *
 * @property kind `SKYBLOCK_ID` or `UUID`. Anything else was read as the former.
 * @property label what the item was called, which mattered for a uuid.
 */
class LegacySwingRule(var kind: String? = null, var value: String? = null, var label: String? = null) {
    fun toItem(): String {
        val text = value?.trim().orEmpty()
        return if (kind == "UUID" && text.isNotEmpty()) ItemValue.ofUuid(text, label.orEmpty()) else ItemValue.normalize(text)
    }
}

/**
 * Loads and holds the singleton [SwingItemSettings]. Call [load] once at feature init.
 *
 * Kept in its own file rather than folded into [HandConfig] so that the Hand tab's "reset tab" button
 * restores the sliders without also destroying a hand-curated item list — the same separation the Keybinds
 * tab has. Registering with [ConfigRegistry] means the list joins config profiles and clipboard
 * export/import at no extra cost.
 */
object SwingItemsConfig {
    private val config = JsonConfig(
        name = "swing_items",
        type = object : TypeToken<SwingItemSettings>() {}.type,
        default = { SwingItemSettings() },
        normalizer = ::normalize,
    )

    var settings: SwingItemSettings = SwingItemSettings()
        private set

    /** Exposed so a reset can be offered, and so profiles can snapshot this config. */
    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }),
    )

    /**
     * Whether the list is switched on, treating an absent key as on. See [SwingItemSettings.enabled] for why
     * that asymmetry exists.
     */
    val active: Boolean get() = settings.enabled != false

    /**
     * Repairs a loaded value, which is the whole of the file's hand-edit safety: GSON leaves absent objects null, a
     * hand-typed `hyperion` has to match, and a blank entry never can. The rules that 1.15.1 and earlier saved join the
     * list here, so that an old profile or export is as good as an old file.
     */
    internal fun normalize(settings: SwingItemSettings) {
        @Suppress("SENSELESS_COMPARISON")
        val items = if (settings.items == null) emptyList<String?>() else settings.items
        settings.items = ItemValue.clean(items + settings.legacyRules.orEmpty().map { it?.toItem() }).toMutableList()
        settings.legacyRules = null
    }

    fun load() = handle.loadInitial()

    /** Writes immediately. */
    fun save() = handle.saveNow()
}
