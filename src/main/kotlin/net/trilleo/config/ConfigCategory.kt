package net.trilleo.config

import net.minecraft.client.gui.screens.Screen
import net.trilleo.picker.ItemScope
import net.trilleo.skyblock.item.ItemValue
import net.minecraft.locale.Language
import net.minecraft.network.chat.Component
import java.util.*

/**
 * A named group of [ConfigEntry] rows — one tab in the `/hexa config` menu. A [net.trilleo.feature.Feature]
 * contributes one by overriding [net.trilleo.feature.Feature.settingsCategory]; the menu collects every
 * enabled feature's category into the sidebar automatically.
 *
 * Labels are translation keys rather than literal English, derived from the category [id] and each entry's
 * key so call sites never repeat a prefix:
 * ```
 * hex.config.category.<id>            the tab title
 * hex.config.<id>.<key>               an entry's label
 * hex.config.<id>.<key>.tooltip       its tooltip, if the lang file defines one
 * ```
 * Build one with the [build] DSL rather than the constructor:
 * ```
 * ConfigCategory.build("updates", ConfigGroup.GENERAL) {
 *     toggle("enabled", default = true,
 *            get = { UpdateConfig.settings.enabled },
 *            set = { UpdateConfig.settings.enabled = it; UpdateConfig.save() })
 *     action("check_now") { UpdateFeature.checkNow() }
 * }
 * ```
 *
 * @param id stable identifier for the category, e.g. `"updates"`; also the translation-key prefix.
 * @param title the tab label shown in the sidebar.
 * @param entries the rows, in display order.
 * @param group the sidebar heading the tab is listed under. Means nothing for the categories that editor screens
 *   build for their own forms, which is why it has a default; a feature's tab always names one.
 * @param reset restores this category's settings to stock, or null for a category that owns no single config
 *   (the Keybinds tab, which is only a door to another screen). The menu renders this as one button in a
 *   consistent place rather than each feature hand-rolling a reset row somewhere in its own list.
 */
class ConfigCategory(
    val id: String,
    val title: Component,
    val entries: List<ConfigEntry>,
    val group: ConfigGroup,
    val reset: (() -> Unit)? = null,
) {
    companion object {
        /** Build a category with the [Builder] DSL. The title comes from `hex.config.category.<id>`. */
        fun build(
            id: String,
            group: ConfigGroup = ConfigGroup.GENERAL,
            block: Builder.() -> Unit,
        ): ConfigCategory {
            val builder = Builder(id).apply(block)
            return ConfigCategory(
                id,
                Component.translatable("hex.config.category.$id"),
                builder.entries,
                group,
                builder.reset,
            )
        }
    }

    /**
     * Collects [ConfigEntry] rows for [build]; one call per row.
     *
     * Every method takes the entry's key, not its text. Tooltips are implicit: a row gets one exactly when
     * the language file defines `<label key>.tooltip`, so adding help text is a lang-file edit with no code
     * change. Overloads taking a [Component] outright exist for genuinely dynamic labels, such as a saved
     * profile's name, which have no translation key.
     */
    class Builder(private val categoryId: String) {
        val entries: MutableList<ConfigEntry> = mutableListOf()

        /** What this tab's reset button does, set by [resetsTo]. */
        var reset: (() -> Unit)? = null
            private set

        /**
         * Gives this tab a reset button that restores [handle]'s config to its defaults.
         *
         * Note this resets the whole config, the feature's own enabled toggle included — "reset" that leaves
         * some settings behind is the more surprising behaviour of the two.
         */
        fun resetsTo(handle: ConfigHandle<*>) {
            reset = { handle.resetToDefault() }
        }

        /** The translation key for an entry, e.g. `hex.config.hand.offset_x`. */
        private fun keyOf(key: String) = "hex.config.$categoryId.$key"

        private fun label(key: String): Component = Component.translatable(keyOf(key))

        /**
         * The tooltip for an entry, or null when the language file has no `.tooltip` key for it.
         * [Component.translatable] renders the raw key when a translation is missing, so absence has to be
         * detected up front rather than discovered as a stray `hex.config.…` string on screen.
         */
        private fun tooltip(key: String): Component? {
            val tooltipKey = "${keyOf(key)}.tooltip"
            return if (Language.getInstance().has(tooltipKey)) Component.translatable(tooltipKey) else null
        }

        /** Add a boolean toggle. [set] runs on each flip, so persist (or mark dirty) there. */
        fun toggle(key: String, default: Boolean, get: () -> Boolean, set: (Boolean) -> Unit) {
            entries += BooleanEntry(label(key), tooltip(key), default, get, set)
        }

        /** Add a boolean toggle whose label comes from elsewhere, such as the name of the thing it switches. */
        fun toggle(label: Component, tooltip: Component?, default: Boolean, get: () -> Boolean, set: (Boolean) -> Unit) {
            entries += BooleanEntry(label, tooltip, default, get, set)
        }

        /** Add an action button. [onClick] receives the live [Screen] for opening sub-screens. */
        fun action(key: String, onClick: (Screen) -> Unit) {
            entries += ActionEntry(label(key), tooltip(key), onClick)
        }

        /** Add an action button whose label is computed rather than translated. */
        fun action(label: Component, tooltip: Component? = null, onClick: (Screen) -> Unit) {
            entries += ActionEntry(label, tooltip, onClick)
        }

        /**
         * Add a multiple-choice cycler over pre-rendered [options]. Prefer [enum] for a fixed set of
         * choices; this exists for dynamic ones such as saved profile names.
         */
        fun cycle(
            label: Component,
            tooltip: Component? = null,
            options: List<Component>,
            default: Int,
            get: () -> Int,
            set: (Int) -> Unit,
        ) {
            entries += CycleEntry(label, tooltip, options, default, get, set)
        }

        /**
         * Add a numeric slider over `[min, max]`, snapped to [step]. [set] can fire continuously while the
         * handle is dragged, so mark the config dirty there rather than writing the file. [format] renders
         * the value on the handle; it defaults to two decimals.
         */
        fun slider(
            key: String,
            min: Double,
            max: Double,
            step: Double,
            default: Double,
            get: () -> Double,
            set: (Double) -> Unit,
            // Locale.ROOT so the decimal separator is a dot regardless of the client's language.
            format: (Double) -> String = { String.format(Locale.ROOT, "%.2f", it) },
        ) {
            entries += SliderEntry(
                label(key),
                tooltip(key),
                min,
                max,
                step,
                default,
                get,
                set,
                { Component.literal(format(it)) },
            )
        }

        /**
         * Add a free-text field. [validate] returns an error message for a bad value, or null.
         *
         * [suggestions] returns every value the field could hold, unfiltered; supplying it turns the row into
         * a completing one, with Tab and the arrow keys. Leave it out for free text. Set [several] for a field
         * that takes a list of them with commas in between.
         */
        fun text(
            key: String,
            default: String,
            get: () -> String,
            set: (String) -> Unit,
            validate: (String) -> Component? = { null },
            suggestions: () -> List<String> = { emptyList() },
            several: Boolean = false,
        ) {
            entries += TextEntry(label(key), tooltip(key), default, get, set, validate, suggestions, several)
        }

        /**
         * Add a colour row — a swatch that opens the mod's colour picker, plus the value as text.
         *
         * This is the only way a feature should ask for a colour. Everything the picker offers (the palettes,
         * the shared recent colours, hex and RGB entry, chroma) comes with the row, so a new setting is
         * consistent with the rest of the mod without doing anything to be.
         *
         * @param alpha the value carries an alpha byte as well as a colour.
         * @param chroma this setting may flow through the rainbow. Only set it where whatever draws the colour
         *   re-reads it every frame or every tick; a colour baked into a cached component cannot animate, and
         *   offering chroma there would produce a setting that visibly does nothing.
         * @param optional an empty value means "no colour of its own", which the picker offers as **None**.
         *   Defaults to true exactly when the setting's own default is empty, which is what that already meant
         *   at every call site.
         */
        fun color(
            key: String,
            default: String,
            alpha: Boolean = false,
            chroma: Boolean = false,
            optional: Boolean = default.isBlank(),
            get: () -> String,
            set: (String) -> Unit,
        ) {
            entries += ColorEntry(label(key), tooltip(key), default, alpha, chroma, optional, get, set)
        }

        /** Add a colour row whose label comes from elsewhere. Otherwise the same as the one above. */
        fun color(
            label: Component,
            tooltip: Component?,
            default: String,
            chroma: Boolean = false,
            get: () -> String,
            set: (String) -> Unit,
        ) {
            entries += ColorEntry(label, tooltip, default, alpha = false, chroma, optional = default.isBlank(), get, set)
        }

        /**
         * Add a sound row — a preview button plus a button that opens the mod's sound picker.
         *
         * This is the only way a feature should ask for a sound. Everything the picker offers (browsing the
         * registry by group, search, click-to-preview, and the saved sequences) comes with the row, so a new
         * setting is consistent with the rest of the mod without doing anything to be.
         *
         * The pitch and volume lambdas are part of this row rather than two sliders beside it, because they
         * are how the chosen sound is played rather than settings of their own. Leave them out for a setting
         * that has no pitch to give, and the picker hides those controls.
         *
         * @param optional an empty value means "make no sound", which the picker offers as **None**. Pass
         *   false wherever the owning model rewrites a blank value back to a default when it loads — offering
         *   silence there would ship a control that appears to work and reverts on restart.
         * @param sequences this setting may name a saved sequence. False for anything a sequence would
         *   recurse through, such as a step inside one.
         */
        fun sound(
            key: String,
            default: String,
            optional: Boolean = false,
            sequences: Boolean = true,
            get: () -> String,
            set: (String) -> Unit,
            defaultPitch: Double = 1.0,
            getPitch: (() -> Double)? = null,
            setPitch: ((Double) -> Unit)? = null,
            defaultVolume: Double = 1.0,
            getVolume: (() -> Double)? = null,
            setVolume: ((Double) -> Unit)? = null,
        ) {
            // Nullable rather than defaulted lambdas, so "this setting has no pitch" is a thing the entry can
            // actually say. A no-op setter would be indistinguishable from a working one, and the picker
            // would offer a slider that writes nowhere.
            val tunable = getPitch != null && setPitch != null
            entries += SoundEntry(
                label(key),
                tooltip(key),
                default,
                optional,
                sequences,
                get,
                set,
                tunable,
                defaultPitch,
                getPitch ?: { 1.0 },
                setPitch ?: {},
                defaultVolume,
                getVolume ?: { 1.0 },
                setVolume ?: {},
            )
        }

        /**
         * Add an item row: the item's icon, and a button that opens the mod's item picker.
         *
         * This and [items] are the only ways a feature should ask for an item. Everything the picker offers (every
         * Skyblock item, the copies the player owns, search, what was chosen lately) comes with the row. Compare what it
         * stores with [net.trilleo.skyblock.item.ItemValue.matches], and put what is read from a file through its
         * `normalize`.
         *
         * @param scope whether one single copy can be chosen as well as a kind of item. Only for a setting that is
         *   compared with an actual item, which has a uuid to compare.
         * @param vanilla whether plain Minecraft items can be chosen as well.
         * @param optional an empty value means "no item in particular", which the picker offers as **None**.
         */
        fun item(
            key: String,
            default: String = "",
            scope: ItemScope = ItemScope.KINDS_AND_COPIES,
            vanilla: Boolean = false,
            optional: Boolean = default.isBlank(),
            get: () -> String,
            set: (String) -> Unit,
        ) {
            entries += ItemEntry(
                label(key), tooltip(key), ItemValue.entries(default), several = false, optional, scope, vanilla,
                { ItemValue.entries(get()) }, { set(it.firstOrNull().orEmpty()) },
            )
        }

        /** Add a row for any number of items. See [item]. */
        fun items(
            key: String,
            default: List<String> = emptyList(),
            scope: ItemScope = ItemScope.KINDS_AND_COPIES,
            vanilla: Boolean = false,
            optional: Boolean = true,
            get: () -> List<String>,
            set: (List<String>) -> Unit,
        ) {
            entries += ItemEntry(label(key), tooltip(key), default, several = true, optional, scope, vanilla, get, set)
        }

        /**
         * Add a location row: a button that opens the mod's location picker.
         *
         * This is the only way a feature should ask for a place. Every island and area comes with the row, under the
         * names they have today. Compare what it stores with [net.trilleo.skyblock.LocationValue.allows], never with
         * `==`: an island can be renamed.
         *
         * @param several this setting takes any number of places. What it stores is then a list with commas in between.
         * @param areas single areas can be chosen as well as whole islands. Pass false for a setting that is about the
         *   island as such, like the one a set of coordinates is on.
         * @param optional an empty value means "anywhere", which the picker offers by that name.
         */
        fun location(
            key: String,
            default: String = "",
            several: Boolean = false,
            areas: Boolean = true,
            optional: Boolean = default.isBlank(),
            get: () -> String,
            set: (String) -> Unit,
        ) {
            entries += LocationEntry(label(key), tooltip(key), default, several, areas, optional, get, set)
        }

        /** Add a key-combination capture row. */
        fun keybind(key: String, default: KeyCombo, get: () -> KeyCombo, set: (KeyCombo) -> Unit) {
            entries += KeybindEntry(label(key), tooltip(key), default, get, set)
        }

        /**
         * Add a choice over an enum's constants. Each constant is named by
         * `hex.config.<category>.<key>.<constant lowercased>`, so the options translate alongside the label.
         */
        inline fun <reified T : Enum<T>> enum(
            key: String,
            default: T,
            noinline get: () -> T,
            noinline set: (T) -> Unit,
        ) = enumOf(T::class.java, key, default, get, set)

        /** Non-reified backing for [enum]; call that instead. */
        fun <T : Enum<T>> enumOf(
            type: Class<T>,
            key: String,
            default: T,
            get: () -> T,
            set: (T) -> Unit,
        ) {
            entries += EnumEntry(
                label(key),
                tooltip(key),
                type,
                default,
                get,
                set,
                { Component.translatable("${keyOf(key)}.${it.name.lowercase(Locale.ROOT)}") },
            )
        }
    }
}
