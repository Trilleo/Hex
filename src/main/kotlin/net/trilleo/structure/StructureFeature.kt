package net.trilleo.structure

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.DeltaTracker
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component
import net.trilleo.Hex
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.feature.Feature
import net.trilleo.finder.FinderFeature
import net.trilleo.structure.gui.StructureKindsScreen
import net.trilleo.structure.gui.StructureMapScreen
import net.trilleo.structure.gui.StructuresScreen
import net.trilleo.util.Chroma
import net.trilleo.util.Notify
import net.trilleo.worldcache.WorldCache
import java.util.*

/**
 * Finds the structures of the Crystal Hollows, the small ones without a name in the sidebar included, by what is around the
 * player.
 *
 * Built on the shared [WorldCache], which records the Hollows through a layer this registers. The looking is done by the
 * pure code in `scan`, [StructureTracker] runs it and keeps the books, and [StructureRenderer] and [MapRenderer] show the
 * outcome. Like the other world features, [enabled] stays true and the work is gated on the settings, so the tab never
 * disappears.
 */
object StructureFeature : Feature {
    override val id: String = "structure"

    private lateinit var openKey: KeyMapping
    private lateinit var mapKey: KeyMapping

    override fun onInit() {
        StructureConfig.load()
        StructureTracker.init(WorldCache.register(StructureBlocks.layer(active = { StructureTracker.live() })))
        openKey = key("open")
        mapKey = key("map")
    }

    private fun key(name: String): KeyMapping =
        KeyMapping("key.hex.structures.$name", InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
            .also { KeyMappingHelper.registerKeyMapping(it) }

    override fun onClientTick(client: Minecraft) {
        while (openKey.consumeClick()) client.gui.setScreen(StructuresScreen(null))
        while (mapKey.consumeClick()) {
            StructureConfig.settings.map = !StructureConfig.settings.map
            StructureConfig.markDirty()
        }
        StructureTracker.tick(client)
        StructureRenderer.tick(client)
        MapRenderer.tick(client)
    }

    override fun onHudRender(extractor: GuiGraphicsExtractor, delta: DeltaTracker) = MapRenderer.drawHud(extractor)

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("structures")
                .executes { ctx ->
                    // Deferred, or closing the chat would close the screen again.
                    val client = ctx.source.client
                    client.execute { client.gui.setScreen(StructuresScreen(null)) }
                    1
                }
                .then(Commands.literal("status").executes { ctx -> status(ctx.source) })
                .then(
                    Commands.literal("guide").then(
                        Commands.argument("id", IntegerArgumentType.integer(1)).executes { ctx ->
                            guide(ctx.source, IntegerArgumentType.getInteger(ctx, "id"))
                        },
                    ).executes { ctx ->
                        StructureTracker.guide(null)
                        Commands.feedback(ctx.source, Component.translatable("hex.structures.guide.off"))
                        1
                    },
                )
                .then(
                    Commands.literal("learn").then(
                        Commands.argument("name", StringArgumentType.greedyString()).executes { ctx ->
                            learn(ctx.source, StringArgumentType.getString(ctx, "name"))
                        },
                    ),
                )
                .then(
                    Commands.literal("forget").then(
                        Commands.argument("name", StringArgumentType.greedyString())
                            .suggests { _, builder ->
                                TaughtConfig.list.map { it.name }
                                    .filter { it.startsWith(builder.remaining, ignoreCase = true) }
                                    .forEach(builder::suggest)
                                builder.buildFuture()
                            }
                            .executes { ctx -> forget(ctx.source, StringArgumentType.getString(ctx, "name")) },
                    ),
                ),
        )
    }

    /** One line in total, one for each find, and one for what is still out there. */
    private fun status(source: FabricClientCommandSource): Int {
        val client = source.client
        Commands.feedback(source, Notify.line(StructureTracker.status()))
        if (!StructureTracker.live()) return 1
        StructureTracker.visible.forEach { Commands.feedback(source, StructureTracker.line(client, "hex.structures.status.find", it)) }
        val missing = StructureTracker.missing()
        if (missing.isNotEmpty()) {
            val names = Component.empty()
            missing.forEachIndexed { i, kind ->
                if (i > 0) names.append(Component.translatable("hex.structures.list_separator"))
                names.append(StructureNames.of(kind))
            }
            Commands.feedback(source, Component.translatable("hex.structures.status.missing", names))
        }
        return 1
    }

    private fun guide(source: FabricClientCommandSource, id: Int): Int {
        val find = StructureTracker.ledger.finds.firstOrNull { it.id == id }?.takeIf { StructureTracker.live() }
        if (find == null) {
            Commands.error(source, Component.translatable("hex.structures.guide.gone"))
            return 0
        }
        StructureTracker.guide(find)
        Commands.feedback(source, Component.translatable("hex.structures.guide.on", StructureNames.of(find.subject)))
        return 1
    }

    private fun learn(source: FabricClientCommandSource, typed: String): Int {
        val name = typed.trim().take(FinderFeature.MOST_LABEL)
        val here = StructureTracker.here(source.client) ?: return 0
        Commands.feedback(source, StructureTracker.teach(name, here))
        return 1
    }

    private fun forget(source: FabricClientCommandSource, typed: String): Int {
        val taught = TaughtConfig.list.firstOrNull { it.name.equals(typed.trim(), ignoreCase = true) }
        if (taught == null) {
            Commands.error(source, Component.translatable("hex.structures.forget.none", typed.trim()))
            return 0
        }
        StructureTracker.forget(taught)
        Commands.feedback(source, Component.translatable("hex.structures.forget.done", taught.name))
        return 1
    }

    private val defaults = StructureSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("structures", ConfigGroup.ACTIVITIES) {
        val s = { StructureConfig.settings }
        val dirty = StructureConfig::markDirty
        toggle("enabled", defaults.enabled, get = { s().enabled }, set = { s().enabled = it; StructureConfig.save() })
        action("open") { screen -> Minecraft.getInstance().gui.setScreen(StructuresScreen(screen)) }
        action("kinds") { screen -> Minecraft.getInstance().gui.setScreen(StructureKindsScreen(screen)) }
        toggle("unknown", defaults.unknown, get = { s().unknown }, set = { s().unknown = it; dirty() })
        color(
            "unknown_color",
            default = defaults.unknownColor,
            chroma = true,
            get = { s().unknownColor },
            set = { s().unknownColor = it; dirty() },
        )
        color(
            "taught_color",
            default = defaults.taughtColor,
            chroma = true,
            get = { s().taughtColor },
            set = { s().taughtColor = it; dirty() },
        )
        toggle("waypoints", defaults.waypoints, get = { s().waypoints }, set = { s().waypoints = it; dirty() })
        toggle("beams", defaults.beams, get = { s().beams }, set = { s().beams = it; dirty() })
        enum("visited", defaults.visited, get = { s().visited }, set = { s().visited = it; dirty() })
        toggle("announce", defaults.announce, get = { s().announce }, set = { s().announce = it; dirty() })
        // The normalizer keeps a blank sound blank, so silence is a real choice.
        sound(
            "found_sound",
            default = defaults.foundSound,
            optional = true,
            get = { s().foundSound },
            set = { s().foundSound = it; StructureConfig.save() },
            defaultPitch = defaults.foundPitch,
            getPitch = { s().foundPitch },
            setPitch = { s().foundPitch = it; dirty() },
            defaultVolume = defaults.foundVolume,
            getVolume = { s().foundVolume },
            setVolume = { s().foundVolume = it; dirty() },
        )
        toggle("map", defaults.map, get = { s().map }, set = { s().map = it; dirty() })
        slider(
            "map_size",
            min = StructureConfig.MAP_SIZE_MIN.toDouble(),
            max = StructureConfig.MAP_SIZE_MAX.toDouble(),
            step = 5.0,
            default = defaults.mapSize.toDouble(),
            get = { s().mapSize.toDouble() },
            set = { s().mapSize = it.toInt(); dirty() },
            format = { String.format(Locale.ROOT, "%.0f", it) },
        )
        action("map_position") { screen -> Minecraft.getInstance().gui.setScreen(StructureMapScreen(screen)) }
        slider(
            "chroma_speed",
            min = Chroma.SECONDS_MIN,
            max = Chroma.SECONDS_MAX,
            step = Chroma.SECONDS_STEP,
            default = defaults.chromaSeconds,
            get = { s().chromaSeconds },
            set = { s().chromaSeconds = it; dirty() },
            format = { String.format(Locale.ROOT, "%.1fs", it) },
        )
        resetsTo(StructureConfig.handle)
    }
}
