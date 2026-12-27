package net.trilleo.feature

import com.mojang.blaze3d.platform.InputConstants
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.trilleo.Hex
import net.trilleo.color.ColorConfig
import net.trilleo.config.*
import net.trilleo.picker.PickerConfig
import net.trilleo.skyblock.IslandResolver
import net.trilleo.skyblock.ServerClock
import net.trilleo.skyblock.Sidebar
import net.trilleo.skyblock.SkyblockEvents
import net.trilleo.skyblock.SkyblockProfile
import net.trilleo.skyblock.TabList
import net.trilleo.skyblock.item.HeldItem
import net.trilleo.worldcache.WorldCache
import org.slf4j.LoggerFactory

/**
 * Central registry and event hub for [Feature]s.
 *
 * Features register themselves via [register] in the client entrypoint, then [bootstrap] wires each
 * underlying Fabric callback exactly once and fans it out to every registered feature. This is the only
 * place event wiring lives — new features never touch the entrypoint or register their own callbacks.
 *
 * All commands are nested under a single root `/hexa` (the bare `hex` name is a Skyblock command); each
 * feature contributes subcommands through
 * [Feature.registerCommands]. Dispatch (tick, chat, world, commands) is skipped for a feature whenever
 * its [Feature.enabled] flag is `false`.
 */
object Features {
    private val LOGGER = LoggerFactory.getLogger("hex/features")

    private val features = mutableListOf<Feature>()

    /** Rebindable key that opens the universal `/hexa config` menu. Owned centrally; unbound by default. */
    private lateinit var openConfigKey: KeyMapping

    /** Register one or more features. Call before [bootstrap]. */
    fun register(vararg fs: Feature) {
        features += fs
    }

    /**
     * Every enabled feature's settings tab, in registration order — the sidebar of the `/hexa config`
     * menu, which sorts them under their [ConfigGroup]s. Rebuilt each call so it always reflects the current
     * feature set.
     */
    fun categories(): List<ConfigCategory> =
        features.filter { it.enabled }.mapNotNull { it.settingsCategory() }

    /** Initialize every feature and wire all Fabric events. Call once from `onInitializeClient`. */
    fun bootstrap() {
        // Before the features: their configs register with ConfigRegistry as they initialise, and the
        // profile bookkeeping wants to know which profile is active from the very first frame.
        ConfigProfiles.load()

        features.forEach { it.onInit() }

        // Not a feature — it belongs to the profile system — but it registers a config like one, so it has
        // to load alongside them and before the active profile is seeded.
        VanillaKeysConfig.load()

        // Likewise: the colour picker's remembered colours belong to the mod rather than to any one feature,
        // and every feature's colour rows read them.
        ColorConfig.load()
        // And what was chosen lately on the item and location pickers, for the same reason.
        PickerConfig.load()

        // Only now are the feature configs registered and loaded, so only now can the active profile be
        // seeded from them.
        ConfigProfiles.ensureActiveSnapshot()

        // The universal config menu is owned centrally (like the /hexa config command), so its keybind is
        // registered here rather than by any single feature. Shown under the shared "Hex" category.
        openConfigKey = KeyMapping("key.hex.open_config", InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
        KeyMappingHelper.registerKeyMapping(openConfigKey)

        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            val hex = ClientCommands.literal("hexa")
            hex.executes { ctx ->
                ctx.source.sendFeedback(rootHelp())
                1
            }
            // The universal config menu is owned centrally, not by any single feature. Defer to the next
            // tick: opening a screen mid-command would be overridden when the chat screen closes.
            hex.then(
                ClientCommands.literal("config").executes { ctx ->
                    HexConfigScreens.open(ctx.source.client, null)
                    1
                },
            )
            features.forEach { if (it.enabled) it.registerCommands(hex) }
            dispatcher.register(hex)
        }

        ClientTickEvents.END_CLIENT_TICK.register { client ->
            // Ahead of feature dispatch, and outside the enabled check: a disabled feature's pending config
            // write still has to land.
            ConfigRegistry.tick()
            // Key bindings read from a profile at startup wait for the options to exist; this is where they
            // finally land.
            VanillaKeysConfig.tick()
            // Ahead of ProfileAutoSwitch and the region tracker, which read what it feeds. Owned here rather
            // than by any one feature for the same reason HeldItem is: profiles, reminders and command
            // suggestions all read it now. It used to be ticked from inside ProfileAutoSwitch, which stopped
            // ticking the moment the player chose a profile by hand — freezing the area, the Skyblock date and
            // the event (and, through the resolver below, the island) for every other reader too.
            Sidebar.tick(client)
            // After the sidebar, which is what tells it whether this is Skyblock at all, and before the event
            // resolver it feeds. The player list carries the events the sidebar never mentions.
            TabList.tick(client)
            // Last of the three, so a claim made by the sidebar or the player list this tick is already in
            // when the boss bar is read alongside them.
            SkyblockEvents.tick(client)
            // After the sidebar and the player list, both of which it reads for the profile's name and mode.
            SkyblockProfile.tick(client)
            // Between the sidebar and its readers: the sidebar gives the area, the resolver turns that server
            // into an island, and ProfileAutoSwitch (and the region tracker) read the island it produces.
            IslandResolver.tick(client)
            // Learns the areas the player walks through, for whichever setting asks for one later.
            PickerConfig.tick()
            ProfileAutoSwitch.tick(client)
            // Owned here rather than by any one feature: the held-item cache has several consumers now (the
            // hand mixins and the reminder engine), and it has to stay live even when the feature that used
            // to tick it is switched off.
            HeldItem.tick(client)
            // Shared like the readers above: one feature's switch must not stop it recording for another. After
            // the island resolver, whose server id it keys saved lobbies by.
            WorldCache.tick(client)
            // Ahead of the features, so that one keeping time with the server reads this tick's count.
            ServerClock.tick()

            while (openConfigKey.consumeClick()) {
                client.gui.setScreen(HexConfigScreens.create(client.gui.screen()))
            }
            features.forEach { if (it.enabled) it.onClientTick(client) }
        }

        // Attached to the vanilla chat element rather than added first or last, because attaching relative to
        // a vanilla element inherits its render condition — which for every vanilla element but SLEEP is
        // `hideGui`, so F1 hides mod overlays too without a single feature checking for it. Before CHAT puts
        // mod overlays above the scoreboard and title but below chat and the player list.
        //
        // Registered once here and gated at dispatch, never re-registered: `removeElement` exists but Fabric
        // gives no ordering guarantee on re-adding, so a feature toggling `enabled` at runtime must not be
        // able to move itself in the draw order.
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Hex.id("overlays")) { extractor, delta ->
            features.forEach { if (it.enabled) it.onHudRender(extractor, delta) }
        }

        ClientPlayConnectionEvents.JOIN.register { _, _, client ->
            // Ahead of the features and outside the enabled check: profiles are not a feature, and the
            // profile that is about to be adopted decides what the features see.
            ProfileAutoSwitch.onJoin()
            // Islands on Hypixel are separate servers, so a join is the moment to (re)resolve which one this is.
            IslandResolver.onJoin()
            features.forEach { if (it.enabled) it.onWorldJoin(client) }
        }

        ClientPlayConnectionEvents.DISCONNECT.register { _, client ->
            ProfileAutoSwitch.onDisconnect()
            // Alongside the tick, and for the same reason: an item — or an island, or a Skyblock date — from
            // the last server must not go on matching into the next one, whichever features happen to be
            // enabled.
            HeldItem.reset()
            Sidebar.reset()
            // Sidebar.reset clears the island and every event claim; these clear the readers that are not
            // views over it — the resolver's own request state and the player list's cached lines.
            IslandResolver.reset()
            TabList.reset()
            // The next server may be another account, and a profile ID must never carry across to it.
            SkyblockProfile.reset()
            // The next server may not send the pings this one did.
            ServerClock.reset()
            features.forEach { if (it.enabled) it.onWorldLeave(client) }
        }

        ClientChunkEvents.CHUNK_LOAD.register { level, chunk ->
            WorldCache.onChunkLoad(level, chunk)
            features.forEach { if (it.enabled) it.onChunkLoad(level, chunk) }
        }

        ClientChunkEvents.CHUNK_UNLOAD.register { level, chunk ->
            features.forEach { if (it.enabled) it.onChunkUnload(level, chunk) }
        }

        UseBlockCallback.EVENT.register { player, level, hand, hit ->
            // The callback also fires on the integrated server in singleplayer, and again for the off hand.
            if (level !is ClientLevel || hand != InteractionHand.MAIN_HAND || player.isSpectator) {
                return@register InteractionResult.PASS
            }
            // Every feature gets to see the click, even one another feature refuses: `all` would stop early.
            val refused = features.count { it.enabled && !it.onUseBlock(Minecraft.getInstance(), hit) } > 0
            // FAIL is what keeps the click from being sent.
            if (refused) InteractionResult.FAIL else InteractionResult.PASS
        }

        UseEntityCallback.EVENT.register { player, level, hand, entity, _ ->
            if (level is ClientLevel && hand == InteractionHand.MAIN_HAND && !player.isSpectator) {
                features.forEach { if (it.enabled) it.onUseEntity(Minecraft.getInstance(), entity) }
            }
            InteractionResult.PASS
        }

        ClientReceiveMessageEvents.ALLOW_GAME.register { message, _ ->
            // The island resolver gets first sight so it can swallow the reply to its own /locraw request
            // before any reminder pattern — or the chat log — sees the raw JSON. A swallowed message never
            // reaches anything below either.
            if (!IslandResolver.onChatReceive(message)) return@register false
            // Then the event reader, ahead of the features and outside any enabled check, for the same reason
            // the sidebar is ticked centrally: an event broadcast is shared state, not one feature's. It only
            // observes and never swallows.
            SkyblockEvents.onChatReceive(message)
            // Likewise shared and observe-only: the profile ID and name arrive in chat.
            SkyblockProfile.onChatReceive(message)
            features.all { !it.enabled || it.onChatReceive(message) }
        }

        // Fabric fires ALLOW_GAME, then MODIFY_GAME, then GAME — so a message swallowed above never reaches
        // this, and by the time it does every feature has already had its say on whether to show it at all.
        // Separate from the block above because the two events answer different questions: that one can only
        // swallow a message, this one can only replace it. Folded through the features in registration order,
        // each seeing what the one before returned, so two features restyling one line compose rather than
        // fight over it.
        ClientReceiveMessageEvents.MODIFY_GAME.register { message, _ ->
            var current = message
            features.forEach { if (it.enabled) current = it.onChatModify(current) }
            current
        }

        ClientLifecycleEvents.CLIENT_STOPPING.register {
            // Features first, then the flush: a feature that mutates settings while shutting down still gets
            // those changes written.
            features.forEach { it.onShutdown() }
            ConfigRegistry.flushAll()
            // Saves whatever lobby the player is still in when the game closes.
            WorldCache.shutdown()
        }

        LOGGER.info("Bootstrapped {} feature(s)", features.size)
    }

    /** Help line for bare `/hexa`: the mod version plus the available feature subcommands. */
    private fun rootHelp(): Component {
        val version = FabricLoader.getInstance().getModContainer("hex")
            .map { it.metadata.version.friendlyString }
            .orElse("?")
        // "config" is a central subcommand, not a feature id, so list it ahead of the feature ids.
        val names = listOf("config") + features.filter { it.enabled }.map { it.id }
        val suffix = " — /hexa ${names.joinToString(", ")}"
        return Component.literal("Hex v$version$suffix")
    }
}
