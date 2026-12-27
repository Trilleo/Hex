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

/**
 * Block types you choose, outlined wherever they are in the loaded world.
 *
 * Like [net.trilleo.highlight.HighlightFeature], [enabled] stays `true` and behaviour is gated on
 * [BlockHighlightConfig.active], so the tab — and the switch that turns the feature back on — never disappears.
 *
 * The work is split three ways: [BlockScanner] finds matches and keeps them current, [BlockHighlightRenderer]
 * draws the nearest of them, and this object wires keys, chunk events, commands and the settings tab.
 */
object BlockHighlightFeature : Feature {
    override val id: String = "blocks"

    private lateinit var openKey: KeyMapping
    private lateinit var addKey: KeyMapping

    override fun onInit() {
        BlockHighlightConfig.load()
        openKey = registerKey("key.hex.blocks.open")
        addKey = registerKey("key.hex.blocks.add")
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

        // Ticked regardless of the switch: turning the feature off changes the scanner's signature to "nothing",
        // which is what clears every outline at once.
        BlockScanner.tick(client)
        BlockHighlightRenderer.tick(client)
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
                    Commands.feedback(ctx.source, "/hexa blocks list, edit, presets")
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
            val count = BlockScanner.countFor(rule)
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
}
