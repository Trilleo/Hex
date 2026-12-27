package net.trilleo.config

import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.picker.ItemScope

/**
 * One configurable row inside a [ConfigCategory]. Kept as a small sealed hierarchy so a renderer switches on
 * the concrete type in a single `when`; adding a new control is a new subtype plus one branch there, and
 * nothing else.
 *
 * This is a backend-agnostic description of a setting, deliberately free of any GUI-toolkit types — it says
 * what the setting *is*, not how it is drawn. [net.trilleo.config.gui.ConfigEntryList] turns each one into a
 * widget row, and could be replaced wholesale without any feature changing.
 *
 * Every value-carrying entry reports its `default`, which is what lets a renderer offer "reset this row"
 * without each feature hand-rolling its own reset action.
 */
sealed interface ConfigEntry {
    /** The row's left-hand label. */
    val label: Component

    /** Optional hover text for the row's control, or null for none. */
    val tooltip: Component?
}

/**
 * A boolean setting, rendered as an on/off toggle. [get] is read when the screen is built and [set] receives
 * the flipped value, so a setter can persist immediately (or mark dirty) rather than relying on a later flush.
 */
class BooleanEntry(
    override val label: Component,
    override val tooltip: Component?,
    val default: Boolean,
    val get: () -> Boolean,
    val set: (Boolean) -> Unit,
) : ConfigEntry

/**
 * A button that performs an action. [onClick] receives the current [Screen] so it can open a sub-screen
 * (via `minecraft.setScreen`) or run one-off logic such as an on-demand check.
 */
class ActionEntry(
    override val label: Component,
    override val tooltip: Component?,
    val onClick: (Screen) -> Unit,
) : ConfigEntry

/**
 * A multiple-choice setting over [options]. [get] returns the current option's index and [set] receives the
 * chosen index.
 *
 * Prefer [EnumEntry] when the choices are a Kotlin enum — it keeps the type rather than flattening to an
 * index. This entry is for choices that are genuinely dynamic, such as the list of saved profile names.
 */
class CycleEntry(
    override val label: Component,
    override val tooltip: Component?,
    val options: List<Component>,
    val default: Int,
    val get: () -> Int,
    val set: (Int) -> Unit,
) : ConfigEntry

/**
 * A numeric setting over `[min, max]` snapped to [step]. [format] turns the current value into the handle's
 * label (e.g. `"1.25x"`).
 *
 * Unlike the other entries, [set] can fire continuously while the handle is dragged rather than once per
 * click, so a setter that persists should mark the config dirty rather than writing the file outright.
 */
class SliderEntry(
    override val label: Component,
    override val tooltip: Component?,
    val min: Double,
    val max: Double,
    val step: Double,
    val default: Double,
    val get: () -> Double,
    val set: (Double) -> Unit,
    val format: (Double) -> Component,
) : ConfigEntry

/**
 * A free-text setting. [validate] returns an error to show beneath the field for an unacceptable value, or
 * null when the value is fine; a renderer is expected to refuse to save while an error stands.
 *
 * [suggestions] is the field's whole vocabulary, unfiltered — every value it could hold. Filtering and
 * ranking against what has been typed is [Suggestions]' job, not each call site's, so a field backed by a
 * registry is one lambda returning that registry's ids. A field with no fixed vocabulary returns nothing and
 * behaves exactly as it did before completion existed.
 *
 * [several] marks a field that holds a list with commas in it, where completion is about the value being typed.
 */
class TextEntry(
    override val label: Component,
    override val tooltip: Component?,
    val default: String,
    val get: () -> String,
    val set: (String) -> Unit,
    val validate: (String) -> Component? = { null },
    val suggestions: () -> List<String> = { emptyList() },
    val several: Boolean = false,
) : ConfigEntry

/**
 * A colour setting, carried as text rather than a packed int so the JSON stays readable for anyone editing a
 * config file by hand. What the text may say — a hex colour, `"chroma"`, or nothing — is
 * [net.trilleo.color.ColorValue]'s to define; [chroma] and [optional] say which of those this particular
 * setting accepts.
 *
 * The renderer turns this into a swatch that opens [net.trilleo.color.gui.ColorPickerScreen], so every colour
 * in the mod is chosen the same way. A feature never builds a colour control of its own.
 *
 * @param alpha whether the value carries an alpha byte (`"#AARRGGBB"`) as well as a colour.
 * @param chroma whether this setting can flow through the rainbow. Only true where the thing being coloured is
 *   redrawn often enough to animate — a colour written once into a component that is then cached cannot.
 * @param optional whether an empty value is meaningful here, i.e. "leave whatever colour it already had".
 */
class ColorEntry(
    override val label: Component,
    override val tooltip: Component?,
    val default: String,
    val alpha: Boolean,
    val chroma: Boolean,
    val optional: Boolean,
    val get: () -> String,
    val set: (String) -> Unit,
) : ConfigEntry

/**
 * A sound setting, carried as text rather than a registry reference so the JSON stays readable for anyone
 * editing a config file by hand. What the text may say — a sound id, `"@a-sequence"`, or nothing — is
 * [net.trilleo.sound.SoundValue]'s to define; [optional] and [sequences] say which of those this particular
 * setting accepts.
 *
 * The renderer turns this into a preview button plus a button that opens
 * [net.trilleo.sound.gui.SoundPickerScreen], so every sound in the mod is chosen the same way. A feature
 * never builds a sound field of its own.
 *
 * Pitch and volume ride along on the same entry rather than sitting in two sliders beside it. They are not
 * separate settings — they are how the chosen sound is played — and keeping them here is what lets one row
 * replace the three that every sound-carrying editor used to repeat. A setting with no pitch of its own
 * simply leaves the lambdas at their defaults, and the picker hides those controls.
 *
 * @param optional whether an empty value is meaningful here, i.e. "make no sound". False wherever the owning
 *   model would rewrite a blank back to a default on the next load.
 * @param sequences whether this setting may name a saved sequence as well as a single sound.
 */
class SoundEntry(
    override val label: Component,
    override val tooltip: Component?,
    val default: String,
    val optional: Boolean,
    val sequences: Boolean,
    val get: () -> String,
    val set: (String) -> Unit,
    /**
     * Whether this setting carries a pitch and a volume of its own.
     *
     * False for a setting that only names a sound, and the picker then hides those two controls rather than
     * offering sliders that write nowhere.
     */
    val tunable: Boolean,
    val defaultPitch: Double,
    val getPitch: () -> Double,
    val setPitch: (Double) -> Unit,
    val defaultVolume: Double,
    val getVolume: () -> Double,
    val setVolume: (Double) -> Unit,
) : ConfigEntry

/**
 * An item setting. What the text may say (a Skyblock item, one kind of it, one single copy, a Minecraft item) is
 * [net.trilleo.skyblock.item.ItemValue]'s to define; [scope], [vanilla] and [optional] say which of those this particular
 * setting accepts.
 *
 * The renderer turns this into an icon and a button that opens [net.trilleo.picker.gui.ItemPickerScreen], so every item
 * in the mod is chosen the same way. A feature never builds an item field of its own.
 *
 * Always a list here. A setting that takes one item holds a list of at most one.
 *
 * @param several whether this setting takes more than one item.
 * @param optional whether an empty value is meaningful here, i.e. "no item in particular".
 */
class ItemEntry(
    override val label: Component,
    override val tooltip: Component?,
    val default: List<String>,
    val several: Boolean,
    val optional: Boolean,
    val scope: ItemScope,
    val vanilla: Boolean,
    val get: () -> List<String>,
    val set: (List<String>) -> Unit,
) : ConfigEntry

/**
 * A location setting. What the text may say (an island, an area of one, or several of those) is
 * [net.trilleo.skyblock.LocationValue]'s to define; [several], [areas] and [optional] say which of those this particular
 * setting accepts.
 *
 * The renderer turns this into a button that opens [net.trilleo.picker.gui.LocationPickerScreen], so every place in the
 * mod is chosen the same way. A feature never builds a location field of its own.
 *
 * @param areas whether a single area can be chosen, or whole islands only.
 * @param optional whether an empty value is meaningful here, i.e. "anywhere".
 */
class LocationEntry(
    override val label: Component,
    override val tooltip: Component?,
    val default: String,
    val several: Boolean,
    val areas: Boolean,
    val optional: Boolean,
    val get: () -> String,
    val set: (String) -> Unit,
) : ConfigEntry

/**
 * A single key combination, expressed in the mod's own [KeyCombo] vocabulary so that no GUI-toolkit type
 * leaks into the settings model.
 */
class KeybindEntry(
    override val label: Component,
    override val tooltip: Component?,
    val default: KeyCombo,
    val get: () -> KeyCombo,
    val set: (KeyCombo) -> Unit,
) : ConfigEntry

/**
 * A choice among an enum's constants. [nameOf] renders one constant; keep it translation-backed rather than
 * relying on [Enum.name].
 */
class EnumEntry<T : Enum<T>>(
    override val label: Component,
    override val tooltip: Component?,
    val type: Class<T>,
    val default: T,
    val get: () -> T,
    val set: (T) -> Unit,
    val nameOf: (T) -> Component,
) : ConfigEntry

/**
 * A key plus its modifiers — the same shape [net.trilleo.keybind.Keybind] already persists, so a keybind row
 * and a stored binding speak the same language without either depending on the GUI toolkit.
 */
data class KeyCombo(
    val scancode: Int,
    val ctrl: Boolean = false,
    val shift: Boolean = false,
    val alt: Boolean = false,
)
