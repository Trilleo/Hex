package net.trilleo.blockhighlight

import com.google.gson.reflect.TypeToken
import net.trilleo.blockhighlight.model.BlockLook
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.blockhighlight.model.RuleLook
import net.trilleo.color.ColorValue
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.reminder.model.ActionKind
import net.trilleo.reminder.model.ReminderAction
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

    /** Whether a box follows the block's own shape, such as a thin pane, rather than the whole block it is in. */
    var fitShape: Boolean = true,

    /** How much fainter the marks at the end of a rule's range are, 0 to [BlockHighlightConfig.FADE_MAX]. */
    var fadeStrength: Double = 0.5,

    /** How matches close to each other are drawn by a rule that does not say otherwise. */
    var look: BlockLook = BlockLook.BLOCKS,

    /** How far apart two blocks of one cluster can be, on every axis. 1 is blocks that touch, if only at a corner. */
    var clusterReach: Int = 2,

    /** The fewest blocks that are merged. Fewer keep a box each. */
    var clusterMin: Int = 3,

    /** How wide a cluster can be before it gets more than one dot, in blocks. */
    var clusterSpan: Int = 16,

    /** How near the player has to be for a cluster to be shown block by block. 0 for never. */
    var expandDistance: Double = 8.0,

    /** How large dots are, 1 being the usual size. */
    var dotSize: Double = 1.0,

    /** Whether a dot says how many blocks it stands for. */
    var dotCount: Boolean = true,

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
        settings.fadeStrength = settings.fadeStrength.sane(stock.fadeStrength).coerceIn(0.0, FADE_MAX)
        @Suppress("SENSELESS_COMPARISON")
        if (settings.look == null) settings.look = stock.look
        settings.clusterReach = settings.clusterReach.coerceIn(1, CLUSTER_REACH_MAX)
        settings.clusterMin = settings.clusterMin.coerceIn(CLUSTER_MIN_MIN, CLUSTER_MIN_MAX)
        settings.clusterSpan = settings.clusterSpan.coerceIn(CLUSTER_SPAN_MIN, CLUSTER_SPAN_MAX)
        settings.expandDistance = settings.expandDistance.sane(stock.expandDistance).coerceIn(0.0, EXPAND_MAX)
        settings.dotSize = settings.dotSize.sane(stock.dotSize).coerceIn(DOT_SIZE_MIN, DOT_SIZE_MAX)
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
        @Suppress("SENSELESS_COMPARISON")
        if (rule.look == null) rule.look = RuleLook.DEFAULT
        @Suppress("SENSELESS_COMPARISON")
        if (rule.notifyText == null) rule.notifyText = ""
        @Suppress("SENSELESS_COMPARISON")
        if (rule.actions == null) rule.actions = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        rule.actions.removeAll { it == null }
        rule.actions.forEach { it.normalize() }
        // Only a reminder has a line on the panel to show, so here this would do nothing.
        rule.actions.removeAll { it.kind == ActionKind.HUD }
        if (rule.notify && rule.actions.isEmpty()) rule.actions.add(ReminderAction.title())
        rule.cooldownSeconds = rule.cooldownSeconds.sane(BlockRule.DEFAULT_COOLDOWN_SECONDS)
            .coerceIn(0.0, BlockRule.COOLDOWN_MAX)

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

    /** Short of 1, so that nothing within range ever fades away altogether. */
    const val FADE_MAX: Double = 0.9
    const val CLUSTER_REACH_MAX: Int = 3
    const val CLUSTER_MIN_MIN: Int = 2
    const val CLUSTER_MIN_MAX: Int = 20
    const val CLUSTER_SPAN_MIN: Int = 8
    const val CLUSTER_SPAN_MAX: Int = 64
    const val EXPAND_MAX: Double = 32.0
    const val DOT_SIZE_MIN: Double = 0.5
    const val DOT_SIZE_MAX: Double = 3.0
}
