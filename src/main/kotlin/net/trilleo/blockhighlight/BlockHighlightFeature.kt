package net.trilleo.blockhighlight

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.minecraft.world.level.chunk.LevelChunk
import net.trilleo.Hex
import net.trilleo.blockhighlight.gui.BlockPresetsScreen
import net.trilleo.blockhighlight.gui.BlockRuleEditScreen
import net.trilleo.blockhighlight.gui.BlockRulesScreen
import net.trilleo.blockhighlight.model.BlockRule
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.feature.Feature
import net.trilleo.sound.SoundPlayer
import net.trilleo.sound.SoundSlot
import net.trilleo.util.Chroma
import net.trilleo.util.Notify
import java.util.*
import kotlin.math.roundToInt

/**
 * Block types you choose, marked wherever they are in the loaded world.
 *
 * Like [net.trilleo.highlight.HighlightFeature], [enabled] stays `true` and behaviour is gated on
 * [BlockHighlightConfig.active], so the tab — and the switch that turns the feature back on — never disappears.
 *
 * [BlockScanner] finds matches and keeps them current, [BlockMarks] decides which of them get a box, an outline or a
 * dot, [BlockHighlightRenderer] draws those, and [BlockAlerts] announces new ones. This object wires keys, chunk events,
 * commands and the settings tab.
 */
object BlockHighlightFeature : Feature {
    override val id: String = "blocks"

    private lateinit var openKey: KeyMapping
    private lateinit var addKey: KeyMapping
    private lateinit var toggleKey: KeyMapping

    override fun onInit() {
        BlockHighlightConfig.load()
        openKey = registerKey("key.hex.blocks.open")
        addKey = registerKey("key.hex.blocks.add")
        toggleKey = registerKey("key.hex.blocks.toggle")
    }

    private fun registerKey(translationKey: String): KeyMapping =
        KeyMapping(translationKey, InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
            .also { KeyMappingHelper.registerKeyMapping(it) }

    override fun onClientTick(client: Minecraft) {
        // Outside the master switch, so the screen that switches it back on stays reachable.
        while (openKey.consumeClick()) {
            if (client.gui.screen() == null) client.gui.setScreen(BlockRulesScreen(null))
        }
        while (addKey.consumeClick()) addFromCrosshair(client)
        while (toggleKey.consumeClick()) toggle(client)

        // Ticked regardless of the switch: turning the feature off changes the scanner's signature to "nothing",
        // which is what clears every outline at once.
        BlockScanner.tick(client)
        BlockHighlightRenderer.tick(client)
    }

    /** Turns the whole feature on or off, and says which. */
    private fun toggle(client: Minecraft) {
        val on = !BlockHighlightConfig.active
        BlockHighlightConfig.settings.enabled = on
        BlockHighlightConfig.save()
        Notify.chat(client, Component.translatable(if (on) "hex.block_highlights.on" else "hex.block_highlights.off"))
        SoundPlayer.feedback(client, if (on) SoundSlot.TOGGLE_ON else SoundSlot.TOGGLE_OFF)
    }

    override fun onWorldJoin(client: Minecraft) = BlockScanner.reset()

    override fun onWorldLeave(client: Minecraft) = BlockScanner.reset()

    override fun onChunkLoad(level: ClientLevel, chunk: LevelChunk) = BlockScanner.onChunkLoad(level, chunk)

    override fun onChunkUnload(level: ClientLevel, chunk: LevelChunk) = BlockScanner.onChunkUnload(level, chunk)

    // ---- capture -----------------------------------------------------------------------------------------

    /**
     * Makes a rule for the block under the crosshair and opens it — or, when a rule already names that block,
     * opens that one instead, since a second rule for the same block would only fight the first for it.
     */
    fun addFromCrosshair(client: Minecraft, name: String? = null) {
        val id = BlockHighlightCapture.crosshairBlockId(client)
        if (id == null) {
            Notify.chat(client, Component.translatable("hex.block_highlights.no_target"))
            return
        }

        val existing = BlockHighlightCapture.ruleNaming(id)
        if (existing != null) {
            Notify.chat(client, Component.translatable("hex.block_highlights.already", id, existing.name))
            client.execute { client.gui.setScreen(BlockRuleEditScreen(null, existing)) }
            return
        }

        val rule = BlockHighlightCapture.newRule(id, name)
        install(client, rule)
    }

    /** Adds [rule] to the config, says so, and opens it for editing. */
    fun install(client: Minecraft, rule: BlockRule, openEditor: Boolean = true) {
        BlockHighlightConfig.settings.rules.add(rule)
        BlockHighlightConfig.normalizeNow()
        BlockHighlightConfig.save()
        Notify.chat(client, Component.translatable("hex.block_highlights.added", rule.name, rule.summary()))
        SoundPlayer.feedback(client, SoundSlot.CAPTURED)
        // Deferred: a screen opened from inside the tick would be replaced the moment anything else sets one.
        if (openEditor) client.execute { client.gui.setScreen(BlockRuleEditScreen(null, rule)) }
    }

    // ---- commands ----------------------------------------------------------------------------------------

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("blocks")
                .executes { ctx ->
                    Commands.feedback(ctx.source, "/hexa blocks add [name] — a rule for the block you are looking at")
                    Commands.feedback(ctx.source, "/hexa blocks preset <name> — add a ready-made rule")
                    Commands.feedback(ctx.source, "/hexa blocks list, edit, presets, toggle")
                    1
                }
                .then(
                    Commands.literal("add")
                        .executes { ctx -> add(ctx.source, null) }
                        .then(
                            Commands.argument("name", StringArgumentType.greedyString()).executes { ctx ->
                                add(ctx.source, StringArgumentType.getString(ctx, "name"))
                            },
                        ),
                )
                .then(Commands.literal("list").executes { ctx -> list(ctx.source) })
                .then(Commands.literal("toggle").executes { ctx -> toggle(ctx.source.client); 1 })
                .then(
                    Commands.literal("preset").then(
                        Commands.argument("preset", StringArgumentType.word())
                            .suggests { _, builder ->
                                BlockPresets.all.forEach { builder.suggest(it.key) }
                                builder.buildFuture()
                            }
                            .executes { ctx -> preset(ctx.source, StringArgumentType.getString(ctx, "preset")) },
                    ),
                )
                // Deferred: opening a screen mid-command is undone when the chat screen that ran it closes.
                .then(
                    Commands.literal("edit").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { client.gui.setScreen(BlockRulesScreen(null)) }
                        1
                    },
                )
                .then(
                    Commands.literal("presets").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { client.gui.setScreen(BlockPresetsScreen(null)) }
                        1
                    },
                ),
        )
    }

    private fun add(source: FabricClientCommandSource, name: String?): Int {
        val client = source.client
        if (client.player == null) {
            Commands.error(source, "You have to be in a world.")
            return 0
        }
        addFromCrosshair(client, name)
        return 1
    }

    private fun preset(source: FabricClientCommandSource, key: String): Int {
        val preset = BlockPresets.byKey(key.lowercase(Locale.ROOT))
        if (preset == null) {
            Commands.error(source, "No preset called \"$key\". Try /hexa blocks presets.")
            return 0
        }
        install(source.client, preset.toRule(), openEditor = false)
        return 1
    }

    private fun list(source: FabricClientCommandSource): Int {
        val rules = BlockHighlightConfig.settings.rules
        if (rules.isEmpty()) {
            Commands.feedback(source, "No block highlights yet — make one with /hexa blocks add.")
            return 1
        }
        rules.forEach { rule ->
            val count = BlockMarks.countFor(rule)
            val state = when {
                !rule.enabled -> "off"
                count > 0 -> "in range $count"
                else -> "idle"
            }
            Commands.feedback(source, "${rule.name} — ${rule.summary()} — $state")
        }
        return 1
    }

    // ---- settings ----------------------------------------------------------------------------------------

    private val defaults = BlockHighlightSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("block_highlights", ConfigGroup.WORLD) {
        toggle(
            "enabled",
            default = true,
            get = { BlockHighlightConfig.active },
            set = { BlockHighlightConfig.settings.enabled = it; BlockHighlightConfig.save() },
        )
        action("edit_list") { screen -> Minecraft.getInstance().gui.setScreen(BlockRulesScreen(screen)) }
        action("presets") { screen -> Minecraft.getInstance().gui.setScreen(BlockPresetsScreen(screen)) }

        color(
            "default_color",
            default = defaults.defaultColor,
            chroma = true,
            get = { BlockHighlightConfig.settings.defaultColor },
            set = { BlockHighlightConfig.settings.defaultColor = it; BlockHighlightConfig.markDirty() },
        )
        slider(
            "fill_opacity",
            min = 0.0,
            max = 1.0,
            step = 0.05,
            default = defaults.fillOpacity,
            get = { BlockHighlightConfig.settings.fillOpacity },
            set = { BlockHighlightConfig.settings.fillOpacity = it; BlockHighlightConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f%%", it * 100) },
        )
        slider(
            "outline_width",
            min = BlockHighlightConfig.OUTLINE_WIDTH_MIN,
            max = BlockHighlightConfig.OUTLINE_WIDTH_MAX,
            step = 0.5,
            default = defaults.outlineWidth,
            get = { BlockHighlightConfig.settings.outlineWidth },
            set = { BlockHighlightConfig.settings.outlineWidth = it; BlockHighlightConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.1f", it) },
        )
        toggle(
            "fit_shape",
            default = defaults.fitShape,
            get = { BlockHighlightConfig.settings.fitShape },
            set = { BlockHighlightConfig.settings.fitShape = it; BlockHighlightConfig.save() },
        )
        slider(
            "fade",
            min = 0.0,
            max = BlockHighlightConfig.FADE_MAX,
            step = 0.05,
            default = defaults.fadeStrength,
            get = { BlockHighlightConfig.settings.fadeStrength },
            set = { BlockHighlightConfig.settings.fadeStrength = it; BlockHighlightConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f%%", it * 100) },
        )

        enum(
            "look",
            default = defaults.look,
            get = { BlockHighlightConfig.settings.look },
            set = { BlockHighlightConfig.settings.look = it; BlockHighlightConfig.save() },
        )
        slider(
            "expand",
            min = 0.0,
            max = BlockHighlightConfig.EXPAND_MAX,
            step = 2.0,
            default = defaults.expandDistance,
            get = { BlockHighlightConfig.settings.expandDistance },
            set = { BlockHighlightConfig.settings.expandDistance = it; BlockHighlightConfig.markDirty() },
            format = { if (it > 0) blocks(it) else Component.translatable("hex.block_highlights.never").string },
        )
        slider(
            "cluster_min",
            min = BlockHighlightConfig.CLUSTER_MIN_MIN.toDouble(),
            max = BlockHighlightConfig.CLUSTER_MIN_MAX.toDouble(),
            step = 1.0,
            default = defaults.clusterMin.toDouble(),
            get = { BlockHighlightConfig.settings.clusterMin.toDouble() },
            set = { BlockHighlightConfig.settings.clusterMin = it.roundToInt(); BlockHighlightConfig.markDirty() },
            format = ::blocks,
        )
        slider(
            "cluster_reach",
            min = 1.0,
            max = BlockHighlightConfig.CLUSTER_REACH_MAX.toDouble(),
            step = 1.0,
            default = defaults.clusterReach.toDouble(),
            get = { BlockHighlightConfig.settings.clusterReach.toDouble() },
            set = { BlockHighlightConfig.settings.clusterReach = it.roundToInt(); BlockHighlightConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f", it) },
        )
        slider(
            "cluster_span",
            min = BlockHighlightConfig.CLUSTER_SPAN_MIN.toDouble(),
            max = BlockHighlightConfig.CLUSTER_SPAN_MAX.toDouble(),
            step = 4.0,
            default = defaults.clusterSpan.toDouble(),
            get = { BlockHighlightConfig.settings.clusterSpan.toDouble() },
            set = { BlockHighlightConfig.settings.clusterSpan = it.roundToInt(); BlockHighlightConfig.markDirty() },
            format = ::blocks,
        )
        slider(
            "dot_size",
            min = BlockHighlightConfig.DOT_SIZE_MIN,
            max = BlockHighlightConfig.DOT_SIZE_MAX,
            step = 0.1,
            default = defaults.dotSize,
            get = { BlockHighlightConfig.settings.dotSize },
            set = { BlockHighlightConfig.settings.dotSize = it; BlockHighlightConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f%%", it * 100) },
        )
        toggle(
            "dot_count",
            default = defaults.dotCount,
            get = { BlockHighlightConfig.settings.dotCount },
            set = { BlockHighlightConfig.settings.dotCount = it; BlockHighlightConfig.save() },
        )

        slider(
            "max_drawn",
            min = BlockHighlightConfig.MAX_DRAWN_MIN.toDouble(),
            max = BlockHighlightConfig.MAX_DRAWN_MAX.toDouble(),
            step = 16.0,
            default = defaults.maxDrawn.toDouble(),
            get = { BlockHighlightConfig.settings.maxDrawn.toDouble() },
            set = { BlockHighlightConfig.settings.maxDrawn = it.toInt(); BlockHighlightConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.0f", it) },
        )
        slider(
            "chroma_speed",
            min = Chroma.SECONDS_MIN,
            max = Chroma.SECONDS_MAX,
            step = Chroma.SECONDS_STEP,
            default = defaults.chromaSeconds,
            get = { BlockHighlightConfig.settings.chromaSeconds },
            set = { BlockHighlightConfig.settings.chromaSeconds = it; BlockHighlightConfig.markDirty() },
            format = { String.format(Locale.ROOT, "%.1fs", it) },
        )
        toggle(
            "skyblock_only",
            default = defaults.skyblockOnly,
            get = { BlockHighlightConfig.settings.skyblockOnly },
            set = { BlockHighlightConfig.settings.skyblockOnly = it; BlockHighlightConfig.save() },
        )

        resetsTo(BlockHighlightConfig.handle)
    }

    /** A number of blocks as a slider shows it, in the player's language. */
    fun blocks(count: Double): String = Component.translatable("hex.block_highlights.blocks", count.roundToInt()).string
}
