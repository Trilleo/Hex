package net.trilleo.worldcache

import com.google.gson.reflect.TypeToken
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.config.ConfigHandle
import net.trilleo.config.ConfigRegistry
import net.trilleo.config.JsonConfig
import net.trilleo.feature.Feature
import net.trilleo.util.Notify
import java.util.*

/**
 * Settings for the shared world cache, persisted at `config/hex/world_cache.json`.
 *
 * @property persist save what was recorded per server, and load it back on the next visit to the same lobby.
 * @property keepHours how long a saved lobby is kept. Hypixel closes a lobby after a few hours, so older files are
 *   almost certainly of a lobby that no longer exists.
 */
data class WorldCacheSettings(
    var persist: Boolean = true,
    var keepHours: Double = 6.0,
)

object WorldCacheConfig {
    const val KEEP_MIN = 1.0
    const val KEEP_MAX = 48.0

    private val config = JsonConfig(
        name = "world_cache",
        type = object : TypeToken<WorldCacheSettings>() {}.type,
        default = { WorldCacheSettings() },
        normalizer = { it.keepHours = it.keepHours.coerceIn(KEEP_MIN, KEEP_MAX) },
    )

    var settings: WorldCacheSettings = WorldCacheSettings()
        private set

    /**
     * Global: how long to keep a cache on disk is a fact about this installation's disk, not part of a loadout a
     * player would switch between.
     */
    val handle = ConfigRegistry.register(
        ConfigHandle(config, adopt = { settings = it }, current = { settings }, global = true),
    )

    fun load() = handle.loadInitial()

    fun markDirty() = handle.markDirty()
}

/**
 * The settings tab and `/hexa cache` command for [WorldCache]. The cache itself is driven from
 * [net.trilleo.feature.Features]; this feature only configures and reports on it, so it has no switch of its own —
 * features that use the cache each have theirs.
 */
object WorldCacheFeature : Feature {
    override val id: String = "cache"

    override fun onInit() {
        WorldCacheConfig.load()
        WorldCache.persistEnabled = { WorldCacheConfig.settings.persist }
        WorldCache.keepMillis = { (WorldCacheConfig.settings.keepHours * 3_600_000).toLong() }
        WorldCache.purgeExpired()
    }

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("cache")
                .executes { ctx -> status(ctx.source) }
                .then(
                    Commands.literal("clear").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { clear(client) }
                        1
                    },
                ),
        )
    }

    private fun status(source: FabricClientCommandSource): Int {
        val views = WorldCache.views()
        if (views.isEmpty()) {
            Commands.feedback(source, Component.translatable("hex.world_cache.none"))
            return 1
        }
        views.forEach { view ->
            val server = WorldCache.serverOf(view)
            Commands.feedback(
                source,
                Component.translatable(
                    "hex.world_cache.layer",
                    view.layer.id,
                    view.sectionCount,
                    kilobytes(view.approximateBytes),
                    if (server == null) Component.translatable("hex.world_cache.memory_only") else Component.literal(server),
                ),
            )
        }
        val (files, bytes) = WorldCache.diskUsage()
        Commands.feedback(source, Component.translatable("hex.world_cache.disk", files, kilobytes(bytes)))
        return 1
    }

    private fun clear(client: Minecraft) {
        WorldCache.clearAll(client)
        Notify.chat(client, Component.translatable("hex.world_cache.cleared"))
    }

    private fun kilobytes(bytes: Long): String = String.format(Locale.ROOT, "%,d", (bytes + 1023) / 1024)

    private val defaults = WorldCacheSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("world_cache", ConfigGroup.WORLD) {
        toggle(
            "persist",
            default = defaults.persist,
            get = { WorldCacheConfig.settings.persist },
            set = { WorldCacheConfig.settings.persist = it; WorldCacheConfig.markDirty() },
        )
        slider(
            "keep_hours",
            min = WorldCacheConfig.KEEP_MIN,
            max = WorldCacheConfig.KEEP_MAX,
            step = 1.0,
            default = defaults.keepHours,
            get = { WorldCacheConfig.settings.keepHours },
            set = { WorldCacheConfig.settings.keepHours = it; WorldCacheConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0fh", it) },
        )
        action("clear") { _ -> clear(Minecraft.getInstance()) }
        resetsTo(WorldCacheConfig.handle)
    }
}
