package net.trilleo.ring.model

import net.trilleo.keybind.KeybindAction
import net.trilleo.skyblock.Here
import net.trilleo.skyblock.LocationValue

/** What a [RingSlice] does when it is chosen. */
enum class SliceKind {
    /** Runs [RingSlice.actions], the same command-and-delay steps a keybind shortcut runs. */
    COMMANDS,

    /** Swaps the open ring for another one, named by [RingSlice.subRing], while the key stays down. */
    SUB_RING,
}

/**
 * One command ring: a key that, while held, shows a ring of [slices] around the crosshair.
 *
 * A ring with no key is still useful — it can only be reached as another ring's sub-ring, which is how a
 * player builds a folder without spending a key on it.
 *
 * A plain class, not a `data class`, for the reason [net.trilleo.keybind.Keybind] is one: the editor screens
 * hold a ring by identity while they change it, and two new empty rings must not compare equal. Every field is
 * a `var` with a default so GSON can build one without a constructor; the config's normalizer repairs what
 * GSON leaves null.
 */
class CommandRing {
    /** Stable identity, a UUID string. Sub-ring slices point at a ring by this, so a rename never breaks one. */
    var id: String = ""

    /** What the ring is called — shown in the list, in the middle of the ring and in a sub-ring slice's editor. */
    var name: String = ""

    var enabled: Boolean = true

    /**
     * SDL scancode of the key, the numbering [com.mojang.blaze3d.platform.InputConstants] uses since Minecraft
     * 26.3; `0` means unbound.
     */
    var scancode: Int = 0

    /**
     * Legacy: the GLFW key code Minecraft used before 26.3. Kept only so an older file, profile or shared export
     * can be read and moved into [scancode]; `-1` once migrated. See [net.trilleo.keybind.LegacyKeyCodes].
     */
    var keyCode: Int = -1

    var ctrl: Boolean = false
    var shift: Boolean = false
    var alt: Boolean = false

    /** The slices clockwise from the top. */
    var slices: MutableList<RingSlice> = mutableListOf()

    val isBound: Boolean get() = scancode > 0

    /** The slices that are shown at [here]: every slice with no place of its own, plus those naming this one. */
    fun visibleSlices(here: Here): List<RingSlice> = slices.filter { it.showsAt(here) }
}

/**
 * One section of a [CommandRing].
 *
 * Everything that changes how it looks — [label], [icon], [color] — is optional, so a slice that only has a
 * command is still a usable one: it draws the command itself as its label.
 */
class RingSlice {
    /** Stable identity, a UUID string. What "tap to repeat" remembers, so reordering a ring does not move it. */
    var id: String = ""

    /** What the slice says. Blank shows the first command instead. */
    var label: String = ""

    /** The item drawn on the slice, as an [net.trilleo.skyblock.item.ItemValue]. Blank draws no icon. */
    var icon: String = ""

    /**
     * The slice's own fill, as a colour value (`#RRGGBB`, `chroma`), or `""` for the ring's shared background.
     * See [net.trilleo.color.ColorValue].
     */
    var color: String = ""

    var kind: SliceKind = SliceKind.COMMANDS

    /** [SliceKind.COMMANDS] only: the steps to run. */
    var actions: MutableList<KeybindAction> = mutableListOf()

    /** [SliceKind.SUB_RING] only: the [CommandRing.id] to open. */
    var subRing: String = ""

    /**
     * Where this slice appears: islands, areas of them, or `""` for everywhere. See [LocationValue].
     */
    var islands: String = ""

    /** Whether this slice is shown while the player is at [here]. */
    fun showsAt(here: Here): Boolean = LocationValue.allows(islands, here)

    /** The first non-blank command line, trimmed, or null. */
    fun firstCommand(): String? = actions.firstOrNull { it.command.isNotBlank() }?.command?.trim()
}
