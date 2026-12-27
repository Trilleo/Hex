package net.trilleo.scatha

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.trilleo.Hex
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.feature.Feature
import net.trilleo.util.Chroma
import net.trilleo.worldcache.WorldCache
import java.util.*

/**
 * Scatha tunnel finder: picks out fresh Hard Stone with no gemstones in the way for the next scatha tunnel, and
 * marks the gemstones ahead of the one being dug.
 *
 * Built on the shared [WorldCache], which records the Crystal Hollows floor through a layer this registers; the
 * search is [TunnelSearch], the decisions [ScathaPlanner], the drawing [ScathaRenderer]. Like the block
 * highlights, [enabled] stays true and the work is gated on the settings switch, so the tab never disappears.
 */
object ScathaFeature : Feature {
    override val id: String = "scatha"

    private lateinit var skipKey: KeyMapping

    override fun onInit() {
        ScathaConfig.load()
        val view = WorldCache.register(ScathaBlocks.layer(active = { ScathaPlanner.live() }))
        ScathaPlanner.init(view)
        skipKey = KeyMapping("key.hex.scatha.skip", InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
            .also { KeyMappingHelper.registerKeyMapping(it) }
    }

    override fun onClientTick(client: Minecraft) {
        while (skipKey.consumeClick()) if (ScathaPlanner.live()) ScathaPlanner.skip(client)
        ScathaPlanner.tick(client)
        ScathaRenderer.tick(client)
    }

    override fun onWorldJoin(client: Minecraft) = ScathaPlanner.reset()

    override fun onWorldLeave(client: Minecraft) = ScathaPlanner.reset()

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("scatha")
                .executes { ctx ->
                    Commands.feedback(ctx.source, ScathaPlanner.status())
                    1
                }
                .then(
                    Commands.literal("skip").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { ScathaPlanner.skip(client) }
                        1
                    },
                ),
        )
    }

    private val defaults = ScathaSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("scatha", ConfigGroup.ACTIVITIES) {
        val s = { ScathaConfig.settings }
        toggle("enabled", defaults.enabled, get = { s().enabled }, set = { s().enabled = it; ScathaConfig.save() })
        enum("axis", defaults.axis, get = { s().axis }, set = { s().axis = it; ScathaConfig.markDirty() })
        slider(
            "tunnel_length",
            min = ScathaConfig.LENGTH_MIN.toDouble(),
            max = ScathaConfig.LENGTH_MAX.toDouble(),
            step = 1.0,
            default = defaults.tunnelLength.toDouble(),
            get = { s().tunnelLength.toDouble() },
            set = { s().tunnelLength = it.toInt(); ScathaConfig.markDirty() },
            format = ::whole,
        )
        slider(
            "max_gems",
            min = 0.0,
            max = ScathaConfig.GEMS_MAX.toDouble(),
            step = 1.0,
            default = defaults.maxGems.toDouble(),
            get = { s().maxGems.toDouble() },
            set = { s().maxGems = it.toInt(); ScathaConfig.markDirty() },
            format = ::whole,
        )
        slider(
            "gem_penalty",
            min = ScathaConfig.PENALTY_MIN,
            max = ScathaConfig.PENALTY_MAX,
            step = 1.0,
            default = defaults.gemPenalty,
            get = { s().gemPenalty },
            set = { s().gemPenalty = it; ScathaConfig.markDirty() },
            format = { String.format(Locale.ROOT, "×%.0f", it) },
        )
        slider(
            "max_y",
            min = ScathaConfig.MAX_Y_MIN.toDouble(),
            max = ScathaConfig.MAX_Y_MAX.toDouble(),
            step = 1.0,
            default = defaults.maxY.toDouble(),
            get = { s().maxY.toDouble() },
            set = { s().maxY = it.toInt(); ScathaConfig.markDirty() },
            format = ::whole,
        )
        slider(
            "search_radius",
            min = ScathaConfig.RADIUS_MIN.toDouble(),
            max = ScathaConfig.RADIUS_MAX.toDouble(),
            step = 8.0,
            default = defaults.searchRadius.toDouble(),
            get = { s().searchRadius.toDouble() },
            set = { s().searchRadius = it.toInt(); ScathaConfig.markDirty() },
            format = ::whole,
        )
        toggle("show_path", defaults.showPath, get = { s().showPath }, set = { s().showPath = it; ScathaConfig.markDirty() })
        color(
            "path_color",
            default = defaults.pathColor,
            chroma = true,
            get = { s().pathColor },
            set = { s().pathColor = it; ScathaConfig.markDirty() },
        )
        toggle("show_beacon", defaults.showBeacon, get = { s().showBeacon }, set = { s().showBeacon = it; ScathaConfig.markDirty() })
        color(
            "beacon_color",
            default = defaults.beaconColor,
            chroma = true,
            get = { s().beaconColor },
            set = { s().beaconColor = it; ScathaConfig.markDirty() },
        )
        toggle(
            "mark_gems_ahead",
            defaults.markGemsAhead,
            get = { s().markGemsAhead },
            set = { s().markGemsAhead = it; ScathaConfig.markDirty() },
        )
        slider(
            "ahead_distance",
            min = ScathaConfig.AHEAD_MIN.toDouble(),
            max = ScathaConfig.AHEAD_MAX.toDouble(),
            step = 1.0,
            default = defaults.aheadDistance.toDouble(),
            get = { s().aheadDistance.toDouble() },
            set = { s().aheadDistance = it.toInt(); ScathaConfig.markDirty() },
            format = ::whole,
        )
        color(
            "gem_color",
            default = defaults.gemColor,
            chroma = true,
            get = { s().gemColor },
            set = { s().gemColor = it; ScathaConfig.markDirty() },
        )
        toggle("announce", defaults.announce, get = { s().announce }, set = { s().announce = it; ScathaConfig.markDirty() })
        slider(
            "chroma_speed",
            min = Chroma.SECONDS_MIN,
            max = Chroma.SECONDS_MAX,
            step = Chroma.SECONDS_STEP,
            default = defaults.chromaSeconds,
            get = { s().chromaSeconds },
            set = { s().chromaSeconds = it; ScathaConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.1fs", it) },
        )
        resetsTo(ScathaConfig.handle)
    }

    private fun whole(value: Double): String = String.format(Locale.ROOT, "%.0f", value)
}
