package net.trilleo.blockprotect

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.trilleo.Hex
import net.trilleo.blockhighlight.BlockHighlightCapture
import net.trilleo.blockhighlight.BlockIds
import net.trilleo.blockprotect.gui.ProtectPresetsScreen
import net.trilleo.blockprotect.gui.ProtectRuleEditScreen
import net.trilleo.blockprotect.gui.ProtectRulesScreen
import net.trilleo.blockprotect.model.ProtectRule
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.feature.Feature
import net.trilleo.skyblock.SkyblockLocation
import net.trilleo.skyblock.item.ItemIdentity
import net.trilleo.sound.SoundPlayer
import net.trilleo.sound.SoundSlot
import net.trilleo.util.Notify
import java.util.*

/**
 * Stops the player breaking blocks they did not mean to: block types named by a rule, the ground below their feet, and
 * — with lock-on mining — any block of another kind than the one the current attack press started on.
 *
 * **How a break is stopped.** Fabric's [AttackBlockCallback] fires at the head of
 * `MultiPlayerGameMode.startDestroyBlock`, and returning `FAIL` there cancels it before the start-destroy packet
 * is sent. Vanilla's `continueDestroyBlock` calls `startDestroyBlock` again whenever the crosshair lands on a new
 * block while attack is held, so the one hook covers both a fresh click and the crosshair drifting mid-swing.
 * Nothing reaches the server, and nothing about it needs the server's help.
 *
 * What that hook never sees is a break already under way, and for a rule about the ground the answer changes as the
 * player moves: they can step up onto the block they are breaking. [ClientPreAttackCallback] is asked every tick attack
 * is held, and cancelling there has the client send the server an abort. It has to be refused every tick rather than
 * once, because vanilla remembers the block and would otherwise carry on with it a tick later.
 *
 * Like [net.trilleo.blockhighlight.BlockHighlightFeature], [enabled] stays `true` and behaviour is gated on
 * [BlockProtectConfig.active], so the tab and its switch never disappear.
 */
object BlockProtectFeature : Feature {
    override val id: String = "protect"

    private lateinit var openKey: KeyMapping
    private lateinit var addKey: KeyMapping

    /** Held to dig down: rules for the ground let go while it is down, every other rule stays. */
    private lateinit var digKey: KeyMapping

    private val decision = ProtectDecision(BlockProtectPresets::kindOf)

    override fun onInit() {
        BlockProtectConfig.load()
        openKey = registerKey("key.hex.protect.open")
        addKey = registerKey("key.hex.protect.add")
        digKey = registerKey("key.hex.protect.dig")
        AttackBlockCallback.EVENT.register { player, level, _, pos, _ ->
            // The callback also fires on the integrated server in singleplayer; only the client's own swing counts.
            if (level is ClientLevel && refuses(player, level, pos)) InteractionResult.FAIL else InteractionResult.PASS
        }
        // Only while attack is held: a fresh click starts a break, which the hook above answers, and still swings.
        ClientPreAttackCallback.EVENT.register { client, player, clicks -> clicks == 0 && targetIsGround(client, player) }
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
        if (!guarding()) return false
        val settings = BlockProtectConfig.settings
        val state = level.getBlockState(pos)
        if (state.isAir) return false

        val below = protectsGround() && isBelowFeet(player, level, pos, state)
        val verdict = decision.decide(
            BlockIds.idOf(state.block), settings.rules, SkyblockLocation.here, heldBy(player), settings.lockOn, below,
        )
        return verdict != ProtectDecision.Verdict.ALLOW
    }

    /** Whether the block under the crosshair has become ground that a rule protects, so that breaking it must stop. */
    private fun targetIsGround(client: Minecraft, player: Player): Boolean {
        if (!guarding() || !protectsGround()) return false
        val level = client.level ?: return false
        val hit = client.hitResult as? BlockHitResult ?: return false
        if (hit.type != HitResult.Type.BLOCK) return false
        val state = level.getBlockState(hit.blockPos)
        if (state.isAir || !isBelowFeet(player, level, hit.blockPos, state)) return false
        val rules = BlockProtectConfig.settings.rules
        return decision.refusesGround(BlockIds.idOf(state.block), rules, SkyblockLocation.here, heldBy(player))
    }

    private fun guarding(): Boolean =
        BlockProtectConfig.active && (!BlockProtectConfig.settings.skyblockOnly || SkyblockLocation.onSkyblock)

    /** Whether any rule guards the ground right now. While [digKey] is held none does, and no block counts as ground. */
    private fun protectsGround(): Boolean =
        !digKey.isDown && BlockProtectConfig.settings.rules.any { it.enabled && it.belowFeet }

    /**
     * What the main hand holds, or null when no rule asks: reading the Skyblock id copies the item's tag, so it is only
     * paid for when it matters.
     */
    private fun heldBy(player: Player): ItemIdentity? {
        val asked = BlockProtectConfig.settings.rules.any { it.enabled && it.heldItems.isNotEmpty() }
        return if (asked) ItemIdentity.of(player.mainHandItem) else null
    }

    private fun isBelowFeet(player: Player, level: ClientLevel, pos: BlockPos, state: BlockState): Boolean {
        // What the player stands on is the collision shape, which on soul sand is lower than the block looks. Grass and
        // the like have none, and are as tall as they look.
        val shape = state.getCollisionShape(level, pos).takeUnless { it.isEmpty } ?: state.getShape(level, pos)
        val height = if (shape.isEmpty) 1.0 else shape.max(Direction.Axis.Y)
        return ProtectDecision.isBelowFeet(pos.y, height, player.y)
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

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("block_protect", ConfigGroup.WORLD) {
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
