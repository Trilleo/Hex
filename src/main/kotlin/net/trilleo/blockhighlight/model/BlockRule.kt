package net.trilleo.blockhighlight.model

import net.trilleo.reminder.model.ReminderAction
import net.trilleo.skyblock.LocationValue
import java.util.*

/**
 * One rule saying which block types to outline, in what colour and shape, how far out, whether hidden ones count, and
 * whether a new one is announced.
 *
 * A deliberately plain class rather than a data class, so equality is identity — the editor screens hold rows
 * by reference to delete them, exactly as [net.trilleo.highlight.model.Highlight] does. `var`-only with a
 * no-arg constructor because GSON instantiates it reflectively and never runs Kotlin's defaults.
 */
class BlockRule {
    /** Stable identity, a UUID string. */
    var id: String = ""

    /** The rule's name, lowercased and unique — what `/hexa blocks` and the list name it by. */
    var name: String = ""

    var enabled: Boolean = true

    /**
     * The block ids this rule outlines, e.g. `minecraft:gray_wool`, lowercased, de-duplicated and sorted.
     *
     * Ids rather than block states: every Skyblock block worth finding — the Mithril wools, the gemstone glass
     * colours, Titanium's polished diorite — is its own block id once the server's 1.8 data reaches a modern
     * client, so a state matcher would be machinery nothing needs.
     */
    var blocks: MutableList<String> = mutableListOf()

    /** Where this rule applies: islands, areas of them, or `""` for anywhere. See [LocationValue]. */
    var island: String = ""

    /** `"#RRGGBB"`, `"chroma"`, or `""` for the tab's default. See [net.trilleo.color.ColorValue]. */
    var color: String = ""

    /** How matches close to each other are drawn. */
    var look: RuleLook = RuleLook.DEFAULT

    /** How far away a match is still drawn, in blocks. */
    var maxDistance: Double = DEFAULT_MAX_DISTANCE

    /**
     * Whether hidden blocks count too, and outlines draw through terrain.
     *
     * Off by default, and it should stay off on Hypixel: with it off only a block with a face open to the
     * world is outlined, and the outline is depth tested like any other piece of the world, so the feature
     * shows nothing a player could not already see. With it on it is X-ray, which Hypixel's rules forbid.
     */
    var seeThrough: Boolean = false

    /** Whether a match that appears nearby runs [actions]. */
    var notify: Boolean = false

    /** The message the alert shows. Blank for [name]. */
    var notifyText: String = ""

    /** How long this rule stays quiet after an alert, in seconds. */
    var cooldownSeconds: Double = DEFAULT_COOLDOWN_SECONDS

    /** What an alert does. Never empty while [notify] is on, and never the HUD, as for [net.trilleo.highlight.model.Highlight]. */
    var actions: MutableList<ReminderAction> = mutableListOf()

    /** A short description of what this rule catches, for the list screen and `/hexa blocks list`. */
    fun summary(): String {
        val what = when (blocks.size) {
            0 -> "no blocks"
            1 -> blocks[0].removePrefix("minecraft:")
            else -> "${blocks.size} blocks"
        }
        val where = LocationValue.phrase(island)
        val xray = if (seeThrough) " — x-ray" else ""
        return String.format(Locale.ROOT, "%s — %s — %.0fm%s", what, where, maxDistance, xray)
    }

    /** Folds, de-duplicates and sorts [blocks]. Called whenever the list changes. */
    fun normalizeBlocks() {
        blocks = blocks.asSequence()
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .map { if (':' in it) it else "minecraft:$it" }
            .distinct()
            .sorted()
            .toMutableList()
    }

    companion object {
        const val DEFAULT_MAX_DISTANCE: Double = 64.0
        const val MAX_DISTANCE_MIN: Double = 8.0

        /** Twelve chunks: past the render distance most people play at, and nothing past it is loaded. */
        const val MAX_DISTANCE_MAX: Double = 192.0

        const val DEFAULT_COOLDOWN_SECONDS: Double = 10.0
        const val COOLDOWN_MAX: Double = 300.0
    }
}
