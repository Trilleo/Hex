package net.trilleo.blockprotect

import com.google.gson.reflect.TypeToken
import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.skyblock.LocationValue
import java.util.*

/**
 * Everything about block protection that is a *setting*, persisted at `config/hex/block_protection.json`.
 *
 * @property enabled the master switch, nullable so an absent key reads as on. Read it through
 *   [BlockProtectConfig.active].
 */
data class BlockProtectSettings(
    var enabled: Boolean? = null,
    var rules: MutableList<ProtectRule> = mutableListOf(),

    /** Holding attack only breaks blocks of the kind the press started on. */
    var lockOn: Boolean = false,

    /** Whether protection — rules and lock-on alike — is only live while the scoreboard looks like Skyblock's. */
    var skyblockOnly: Boolean = false,
)

/**
 * Loads and holds the singleton [BlockProtectSettings]. Its own file, registered with [ConfigRegistry], so it
 * joins config profiles and clipboard export, and so the tab's reset button is self-contained.
 */
object BlockProtectConfig {
    private val config = JsonConfig(
        name = "block_protection",
        type = object : TypeToken<BlockProtectSettings>() {}.type,
        default = { BlockProtectSettings() },
        normalizer = ::normalize,
    )

    var settings: BlockProtectSettings = BlockProtectSettings()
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

    /** Writes immediately. Prefer [markDirty] from anything that fires repeatedly. */
    fun save() = handle.saveNow()

    /** Records that something changed; the write is batched and lands about a second later. */
    fun markDirty() = handle.markDirty()

    /** Repairs the live settings in place — for a rule added by code, which has never been through a load. */
    fun normalizeNow() = handle.json.normalize(settings)

    /** The rule with this (already lowercased) name, or null. */
    fun byName(name: String): ProtectRule? = settings.rules.firstOrNull { it.name == name }

    /** The first rule already naming block [id], or null. One for the ground leaves the block unprotected elsewhere. */
    fun ruleNaming(id: String): ProtectRule? = settings.rules.firstOrNull { !it.belowFeet && id in it.blocks }

    /** A name like [wanted] that no rule other than [except] already holds, suffixed if it has to be. */
    fun uniqueName(wanted: String, except: ProtectRule? = null): String {
        val base = wanted.trim().lowercase(Locale.ROOT).ifBlank { "protected" }
        val taken = settings.rules.filter { it !== except }.mapTo(HashSet()) { it.name }
        if (base !in taken) return base
        var n = 2
        while ("$base $n" in taken) n++
        return "$base $n"
    }

    /** Repairs a loaded value: nulls GSON left behind, case, and duplicate ids and names. */
    private fun normalize(settings: BlockProtectSettings) {
        @Suppress("SENSELESS_COMPARISON")
        if (settings.rules == null) settings.rules = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        settings.rules.removeAll { it == null }

        val seenIds = HashSet<String>()
        val seenNames = HashSet<String>()
        settings.rules.forEach { rule -> normalizeRule(rule, seenIds, seenNames) }
    }

    private fun normalizeRule(rule: ProtectRule, seenIds: MutableSet<String>, seenNames: MutableSet<String>) {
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
        if (rule.heldItems == null) rule.heldItems = mutableListOf()
        @Suppress("SENSELESS_COMPARISON")
        rule.heldItems.removeAll { it == null }

        if (rule.id.isBlank() || !seenIds.add(rule.id)) {
            rule.id = UUID.randomUUID().toString()
            seenIds.add(rule.id)
        }

        rule.island = LocationValue.normalize(rule.island)
        rule.name = rule.name.trim().lowercase(Locale.ROOT).ifBlank { "protected" }
        if (!seenNames.add(rule.name)) {
            var n = 2
            while (!seenNames.add("${rule.name} $n")) n++
            rule.name = "${rule.name} $n"
        }

        rule.normalizeBlocks()
        rule.normalizeHeldItems()
    }
}
