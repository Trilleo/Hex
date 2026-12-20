package net.trilleo.blockprotect

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.trilleo.Hex
import net.trilleo.blockhighlight.BlockHighlightCapture
import net.trilleo.blockhighlight.BlockIds
import net.trilleo.blockprotect.gui.ProtectPresetsScreen
import net.trilleo.blockprotect.gui.ProtectRuleEditScreen
import net.trilleo.blockprotect.gui.ProtectRulesScreen
import net.trilleo.blockprotect.model.HeldIdentity
import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.feature.Feature
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.skyblock.item.SkyblockItem
import net.trilleo.sound.SoundPlayer
import net.trilleo.sound.SoundSlot
import net.trilleo.util.Notify
import java.util.*

/**
 * Stops the player breaking blocks they did not mean to: block types named by a rule, and — with lock-on mining
 * — any block of another kind than the one the current attack press started on.
 *
 * **How a break is stopped.** Fabric's [AttackBlockCallback] fires at the head of
 * `MultiPlayerGameMode.startDestroyBlock`, and returning `FAIL` there cancels it before the start-destroy packet
 * is sent. Vanilla's `continueDestroyBlock` calls `startDestroyBlock` again whenever the crosshair lands on a new
 * block while attack is held, so the one hook covers both a fresh click and the crosshair drifting mid-swing.
 * Nothing reaches the server, and nothing about it needs the server's help.
 *
 * Like [net.trilleo.blockhighlight.BlockHighlightFeature], [enabled] stays `true` and behaviour is gated on
 * [BlockProtectConfig.active], so the tab and its switch never disappear.
 */
object BlockProtectFeature : Feature {
    override val id: String = "protect"

    private lateinit var openKey: KeyMapping
    private lateinit var addKey: KeyMapping

    private val decision = ProtectDecision(BlockProtectPresets::kindOf)

    override fun onInit() {
        BlockProtectConfig.load()
        openKey = registerKey("key.hex.protect.open")
        addKey = registerKey("key.hex.protect.add")
        AttackBlockCallback.EVENT.register { player, level, _, pos, _ ->
            // The callback also fires on the integrated server in singleplayer; only the client's own swing counts.
            if (level is ClientLevel && refuses(player, level, pos)) InteractionResult.FAIL else InteractionResult.PASS
        }
    }

    private fun registerKey(translationKey: String): KeyMapping =
        KeyMapping(translationKey, InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
            .also { KeyMappingHelper.registerKeyMapping(it) }

    override fun onClientTick(client: Minecraft) {
        while (openKey.consumeClick()) {
            if (client.gui.screen() == null) client.gui.setScreen(ProtectRulesScreen(null))
        }
        while (addKey.consumeClick()) addFromCrosshair(client)

        // End of tick, after this tick's attack input was handled: a released key frees the lock for the next press.
        if (!client.options.keyAttack.isDown) decision.release()
    }

    override fun onWorldJoin(client: Minecraft) = decision.release()

    override fun onWorldLeave(client: Minecraft) = decision.release()

    // ---- the guard ---------------------------------------------------------------------------------------

    /** Whether the client must not start breaking the block at [pos]. */
    private fun refuses(player: Player, level: ClientLevel, pos: BlockPos): Boolean {
        if (!BlockProtectConfig.active) return false
        val settings = BlockProtectConfig.settings
        if (settings.skyblockOnly && !SkyblockLocation.onSkyblock) return false
        val state = level.getBlockState(pos)
        if (state.isAir) return false

        val blockId = BlockIds.idOf(state.block)
        // Reading the Skyblock id copies the item's tag, so only pay for it when some rule asks what is held.
        val held = if (settings.rules.any { it.enabled && it.heldItems.isNotEmpty() }) {
            heldIdentity(player.mainHandItem)
        } else {
            HeldIdentity.EMPTY
        }
        val verdict = decision.decide(blockId, settings.rules, SkyblockLocation.current, held, settings.lockOn)
        return verdict != ProtectDecision.Verdict.ALLOW
    }

    /** What [stack] is, by Skyblock id and by vanilla item id. */
    fun heldIdentity(stack: ItemStack): HeldIdentity {
        if (stack.isEmpty) return HeldIdentity.EMPTY
        return HeldIdentity(SkyblockItem.idOf(stack), BuiltInRegistries.ITEM.getKey(stack.item).toString())
    }

    // ---- capture -----------------------------------------------------------------------------------------

    /**
     * Makes a rule for the block under the crosshair and opens it — or, when a rule already names that block,
     * opens that one instead.
     */
    fun addFromCrosshair(client: Minecraft, name: String? = null) {
        val id = BlockHighlightCapture.crosshairBlockId(client)
        if (id == null) {
            Notify.chat(client, Component.translatable("hex.block_protect.no_target"))
            return
        }

        val existing = BlockProtectConfig.ruleNaming(id)
        if (existing != null) {
            Notify.chat(client, Component.translatable("hex.block_protect.already", id, existing.name))
            client.execute { client.gui.setScreen(ProtectRuleEditScreen(null, existing)) }
            return
        }

        install(client, newRule(id, name))
    }

    /** A new rule for block [id], not yet added, named after the block and scoped to the current island. */
    fun newRule(id: String, name: String? = null): ProtectRule = ProtectRule().apply {
        this.id = UUID.randomUUID().toString()
        this.name = BlockProtectConfig.uniqueName(name ?: BlockIds.block(id)?.name?.string ?: id.substringAfter(':'))
        blocks = mutableListOf(id)
        island = SkyblockLocation.current.orEmpty()
    }

    /** Adds [rule] to the config, says so, and opens it for editing. */
    fun install(client: Minecraft, rule: ProtectRule, openEditor: Boolean = true) {
        BlockProtectConfig.settings.rules.add(rule)
        BlockProtectConfig.normalizeNow()
        BlockProtectConfig.save()
        Notify.chat(client, Component.translatable("hex.block_protect.added", rule.name, rule.summary()))
        SoundPlayer.feedback(client, SoundSlot.CAPTURED)
        // Deferred: a screen opened from inside the tick would be replaced the moment anything else sets one.
        if (openEditor) client.execute { client.gui.setScreen(ProtectRuleEditScreen(null, rule)) }
    }

    // ---- commands ----------------------------------------------------------------------------------------

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("protect")
                .executes { ctx ->
                    Commands.feedback(ctx.source, "/hexa protect add [name] — protect the block you are looking at")
                    Commands.feedback(ctx.source, "/hexa protect preset <name> — add a ready-made rule")
                    Commands.feedback(ctx.source, "/hexa protect list, edit, presets")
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
                                BlockProtectPresets.all.forEach { builder.suggest(it.key) }
                                builder.buildFuture()
                            }
                            .executes { ctx -> preset(ctx.source, StringArgumentType.getString(ctx, "preset")) },
                    ),
                )
                // Deferred: opening a screen mid-command is undone when the chat screen that ran it closes.
                .then(
                    Commands.literal("edit").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { client.gui.setScreen(ProtectRulesScreen(null)) }
                        1
                    },
                )
                .then(
                    Commands.literal("presets").executes { ctx ->
                        val client = ctx.source.client
                        client.execute { client.gui.setScreen(ProtectPresetsScreen(null)) }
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
        val preset = BlockProtectPresets.byKey(key.lowercase(Locale.ROOT))
        if (preset == null) {
            Commands.error(source, "No preset called \"$key\". Try /hexa protect presets.")
            return 0
        }
        install(source.client, preset.toRule(), openEditor = false)
        return 1
    }

    private fun list(source: FabricClientCommandSource): Int {
        val rules = BlockProtectConfig.settings.rules
        if (rules.isEmpty()) {
            Commands.feedback(source, "No protected blocks yet — protect one with /hexa protect add.")
        }
        rules.forEach { rule ->
            val state = if (rule.enabled) "on" else "off"
            Commands.feedback(source, "${rule.name} — ${rule.summary()} — $state")
        }
        val lock = if (BlockProtectConfig.settings.lockOn) "on" else "off"
        Commands.feedback(source, "Lock-on mining: $lock")
        return 1
    }

    // ---- settings ----------------------------------------------------------------------------------------

    private val defaults = BlockProtectSettings()

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("block_protect") {
        toggle(
            "enabled",
            default = true,
            get = { BlockProtectConfig.active },
            set = { BlockProtectConfig.settings.enabled = it; BlockProtectConfig.save() },
        )
        action("edit_list") { screen -> Minecraft.getInstance().gui.setScreen(ProtectRulesScreen(screen)) }
        action("presets") { screen -> Minecraft.getInstance().gui.setScreen(ProtectPresetsScreen(screen)) }
        toggle(
            "lock_on",
            default = defaults.lockOn,
            get = { BlockProtectConfig.settings.lockOn },
            set = { BlockProtectConfig.settings.lockOn = it; BlockProtectConfig.save() },
        )
        toggle(
            "skyblock_only",
            default = defaults.skyblockOnly,
            get = { BlockProtectConfig.settings.skyblockOnly },
            set = { BlockProtectConfig.settings.skyblockOnly = it; BlockProtectConfig.save() },
        )

        resetsTo(BlockProtectConfig.handle)
    }
}
