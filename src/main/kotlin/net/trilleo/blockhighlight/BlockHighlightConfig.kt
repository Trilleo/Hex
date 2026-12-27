package net.trilleo.blockhighlight

import com.google.gson.reflect.TypeToken
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.skyblock.LocationValue
import net.trilleo.util.Chroma
import java.util.*

/**
 * Everything about block highlights that is a *setting*, persisted at `config/hex/block_highlights.json`.
 *
 * @property enabled the master switch, nullable for the reason
 *   [net.trilleo.highlight.HighlightSettings.enabled] is. Read it through [BlockHighlightConfig.active].
 */
data class BlockHighlightSettings(
    var enabled: Boolean? = null,
    var rules: MutableList<BlockRule> = mutableListOf(),

    /** Fallback colour for a rule that names none of its own. May be `"chroma"`. */
    var defaultColor: String = "#55FFFF",

    /** How solid the inside of an outline is, 0 to 1. 0 draws the edges alone. */
    var fillOpacity: Double = 0.2,

    /** How thick an outline's edges are, in the game's line-width units. */
    var outlineWidth: Double = 2.0,

    /**
     * The most outlines drawn at once, nearest first.
     *
     * The one number that decides what drawing costs. Everything matching is still found and counted; only
     * the nearest this many are drawn, which is what keeps a rule for a common block from flooding the screen.
     */
    var maxDrawn: Int = 512,

    /** One trip through the rainbow, in seconds, shared by every chroma rule. */
    var chromaSeconds: Double = Chroma.SECONDS_DEFAULT,

    /** Whether rules are only live while the scoreboard looks like Skyblock's. */
    var skyblockOnly: Boolean = false,
)

/**
 * Loads and holds the singleton [BlockHighlightSettings].
 *
 * Its own file for the reason [net.trilleo.highlight.HighlightConfig] is: the tab's reset button restores the
 * sliders without destroying a list of rules, and registering with [ConfigRegistry] puts block highlights into
 * config profiles and clipboard export for free.
 *
 * Unlike entity highlights there is no revision counter here. What decides whether the world must be rescanned
 * is a signature [BlockScanner] computes from the rules themselves every tick, so an edit made anywhere — a
 * screen, a command, a profile switch — is noticed without the edit site having to remember to say so.
 */
object BlockHighlightConfig {
    private val config = JsonConfig(
        name = "block_highlights",
        type = object : TypeToken<BlockHighlightSettings>() {}.type,
        default = { BlockHighlightSettings() },
        normalizer = ::normalize,
    )

    var settings: BlockHighlightSettings = BlockHighlightSettings()
        private set

    val handle = ConfigRegistry.register(
        ConfigHandle(
            config,
            adopt = { settings = it },
            current = { settings },
        ),
    )

    /** Whether the feature is switched on, treating an absent key as on. */
    val active: Boolean get() = settings.enabled != false

    fun load() = handle.loadInitial()

    /** Writes immediately. Prefer [markDirty] from anything that fires repeatedly, such as a slider. */
    fun save() = handle.saveNow()

    /** Records that something changed; the write is batched and lands about a second later. */
    fun markDirty() = handle.markDirty()

    /** Repairs the live settings in place — for a rule added by code, which has never been through a load. */
    fun normalizeNow() = handle.json.normalize(settings)

    /** The rule with this (already lowercased) name, or null. */
    fun byName(name: String): BlockRule? = settings.rules.firstOrNull { it.name == name }

    /** A name like [wanted] that no rule other than [except] already holds, suffixed if it has to be. */
    fun uniqueName(wanted: String, except: BlockRule? = null): String {
        val base = wanted.trim().lowercase(Locale.ROOT).ifBlank { "blocks" }
        val taken = settings.rules.filter { it !== except }.mapTo(HashSet()) { it.name }
        if (base !in taken) return base
        var n = 2
        while ("$base $n" in taken) n++
        return "$base $n"
    }

    /**
     * Repairs a loaded value: nulls GSON left behind, case, duplicates, and numbers out of range.
     *
     * Block ids are deliberately not checked against the registry, for the reason entity type ids are not —
     * the registry is not necessarily there when configs load. An unknown id simply matches nothing, and the
     * picker shows it as unknown so the player can remove it.
     */
    private fun normalize(settings: BlockHighlightSettings) {
        val stock = BlockHighlightSettings()
        @Suppress("SENSELESS_COMPARISON")
        if (settings.rules == null) settings.rules = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        if (settings.defaultColor == null) settings.defaultColor = stock.defaultColor
        settings.defaultColor = ColorValue.normalize(settings.defaultColor, alpha = false)
            .ifBlank { stock.defaultColor }

        settings.fillOpacity = settings.fillOpacity.sane(stock.fillOpacity).coerceIn(0.0, 1.0)
        // Zero is how an absent key arrives, and below the slider's floor, so it reads as "not set".
        settings.outlineWidth = settings.outlineWidth.sane(stock.outlineWidth)
            .takeIf { it > 0.0 }?.coerceIn(OUTLINE_WIDTH_MIN, OUTLINE_WIDTH_MAX) ?: stock.outlineWidth
        settings.maxDrawn = if (settings.maxDrawn <= 0) stock.maxDrawn else
            settings.maxDrawn.coerceIn(MAX_DRAWN_MIN, MAX_DRAWN_MAX)
        settings.chromaSeconds = settings.chromaSeconds.sane(Chroma.SECONDS_DEFAULT)
            .takeIf { it > 0.0 }?.coerceIn(Chroma.SECONDS_MIN, Chroma.SECONDS_MAX) ?: Chroma.SECONDS_DEFAULT

        val seenIds = HashSet<String>()
        val seenNames = HashSet<String>()
        // A stray `null,` in a hand-edited list arrives as a null element, which Kotlin's types cannot see.
        @Suppress("SENSELESS_COMPARISON")
        settings.rules.removeAll { it == null }
        settings.rules.forEach { rule -> normalizeRule(rule, seenIds, seenNames) }
    }

    private fun normalizeRule(rule: BlockRule, seenIds: MutableSet<String>, seenNames: MutableSet<String>) {
        @Suppress("SENSELESS_COMPARISON")
        if (rule.id == null) rule.id = ""
        @Suppress("SENSELESS_COMPARISON")
        if (rule.name == null) rule.name = ""
        @Suppress("SENSELESS_COMPARISON")
        if (rule.blocks == null) rule.blocks = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        rule.blocks.removeAll { it == null }
        @Suppress("SENSELESS_COMPARISON")
        if (rule.island == null) rule.island = ""
        @Suppress("SENSELESS_COMPARISON")
        if (rule.color == null) rule.color = ""
        rule.color = ColorValue.normalize(rule.color, alpha = false)

        if (rule.id.isBlank() || !seenIds.add(rule.id)) {
            rule.id = UUID.randomUUID().toString()
            seenIds.add(rule.id)
        }

        rule.island = LocationValue.normalize(rule.island)
        rule.name = rule.name.trim().lowercase(Locale.ROOT).ifBlank { "blocks" }
        if (!seenNames.add(rule.name)) {
            var n = 2
            while (!seenNames.add("${rule.name} $n")) n++
            rule.name = "${rule.name} $n"
        }

        rule.normalizeBlocks()
        rule.maxDistance = rule.maxDistance.sane(BlockRule.DEFAULT_MAX_DISTANCE)
            .takeIf { it > 0.0 }?.coerceIn(BlockRule.MAX_DISTANCE_MIN, BlockRule.MAX_DISTANCE_MAX)
            ?: BlockRule.DEFAULT_MAX_DISTANCE
    }

    /** Replaces a NaN or infinite value — which no slider can produce but a hand-edited file can. */
    private fun Double.sane(fallback: Double): Double = if (isFinite()) this else fallback

    const val OUTLINE_WIDTH_MIN: Double = 1.0
    const val OUTLINE_WIDTH_MAX: Double = 6.0
    const val MAX_DRAWN_MIN: Int = 16
    const val MAX_DRAWN_MAX: Int = 4096
}
