package net.trilleo.feature

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.chunk.LevelChunk
import net.minecraft.world.phys.BlockHitResult
import net.trilleo.config.ConfigCategory

/**
 * A self-contained mod feature (module). Implement this — usually as an `object` — and register it with
 * [Features.register] in the client entrypoint; [Features] wires the underlying Fabric events once and
 * dispatches to every registered feature.
 *
 * Every hook is a no-op by default, so a feature overrides only the lifecycle points it needs. Tick,
 * chat, world, and command dispatch are all skipped while [enabled] is `false`, making this the single
 * toggle point for a module.
 */
interface Feature {
    /** Stable identifier, e.g. `"keybinds"`. Used for logging and as the `/hexa <id>` subcommand namespace. */
    val id: String

    /** When `false`, the feature is registered but receives no event/command dispatch. */
    val enabled: Boolean get() = true

    /** Called once at startup, in registration order — register keymappings, load config, etc. */
    fun onInit() {}

    /** Add this feature's subcommands under the shared root `/hexa` command. */
    fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {}

    /**
     * Contribute this feature's settings tab to the `/hexa config` menu, or `null` (the default) for a
     * feature with no user-facing settings. Collected by [Features.categories] each time the menu opens.
     */
    fun settingsCategory(): ConfigCategory? = null

    /** Called every client tick (`END_CLIENT_TICK`). Guard on `client.player` / `client.screen` as needed. */
    fun onClientTick(client: Minecraft) {}

    /**
     * Draw this feature's HUD overlay, once per frame.
     *
     * Runs on the render thread inside a HUD element attached to the vanilla chat layer, so it inherits
     * vanilla's own render condition — nothing draws while the HUD is hidden with F1, and no feature has to
     * check for that itself.
     *
     * This is a frame callback, not a tick: at a high frame rate it runs several times per tick, so do no
     * work here beyond drawing. Anything that formats text, measures it, sorts, or reads config should
     * happen in [onClientTick] and leave a prepared model behind for this to walk.
     */
    fun onHudRender(extractor: GuiGraphicsExtractor, delta: DeltaTracker) {}

    /** The local player joined a world / server. */
    fun onWorldJoin(client: Minecraft) {}

    /** The local player left the world. */
    fun onWorldLeave(client: Minecraft) {}

    /**
     * A chunk arrived on the client — newly in range, or re-sent whole. Runs on the client thread. Keep it
     * cheap: a player flying fast loads dozens of these a second, so queue work for a tick rather than doing it.
     */
    fun onChunkLoad(level: ClientLevel, chunk: LevelChunk) {}

    /** A chunk left the client. Anything held about it should be dropped. */
    fun onChunkUnload(level: ClientLevel, chunk: LevelChunk) {}

    /**
     * The player right-clicked a block, before anything has happened because of it. Return `false` to stop it: the
     * click then does nothing and is never sent to the server. A single `false` is enough.
     *
     * Only for the client's own player and the main hand, so one click is one call.
     */
    fun onUseBlock(client: Minecraft, hit: BlockHitResult): Boolean = true

    /**
     * The player right-clicked an entity, before anything has happened because of it. Only to observe: the click goes
     * through whatever a feature makes of it. One click can call this twice, as the game asks an entity twice.
     */
    fun onUseEntity(client: Minecraft, entity: Entity) {}

    /**
     * An incoming game chat message. Return `false` to swallow it (hide it from the chat), `true` to let
     * it through. Runs for every feature; a single `false` cancels the message.
     */
    fun onChatReceive(message: Component): Boolean = true

    /**
     * A chat message that every feature has already allowed, on its way to being shown. Return a replacement, or
     * [message] itself to leave it alone.
     *
     * Separate from [onChatReceive] because the two answer different questions and Fabric asks them through
     * different events: `ALLOW_GAME` can only swallow a message, and `MODIFY_GAME` can only replace it. A feature
     * that wants to restyle chat has to be here; a feature that wants to hide it has to be there.
     *
     * Runs for every feature in registration order, each seeing what the one before returned, so two features
     * restyling the same line compose rather than overwrite. Never called for a message [onChatReceive]
     * swallowed.
     */
    fun onChatModify(message: Component): Component = message

    /** The client is stopping — flush any unsaved config here. */
    fun onShutdown() {}
}
