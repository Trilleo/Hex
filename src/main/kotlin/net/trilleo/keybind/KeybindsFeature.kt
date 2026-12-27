package net.trilleo.keybind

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
import net.trilleo.keybind.gui.KeybindScreen

/**
 * The keybind shortcuts feature: user-defined key combos that run a sequence of commands / chat messages.
 *
 * Owns the rebindable "open menu" [KeyMapping] (shown under Options → Controls) and drives per-tick combo
 * detection through [KeybindManager]. Persistence lives in [KeybindConfig]; the config GUI is
 * [KeybindScreen], reachable via the keymapping or the `/hexa keybinds` command.
 */
object KeybindsFeature : Feature {
    override val id: String = "keybinds"

    /** The rebindable key that opens the Keybinds screen. Unbound by default. */
    private lateinit var openMenuKey: KeyMapping

    override fun onInit() {
        KeybindConfig.load()

        openMenuKey = KeyMapping(
            "key.hex.open_menu",
            InputConstants.UNKNOWN.value,
            Hex.KEY_CATEGORY,
        )
        KeyMappingHelper.registerKeyMapping(openMenuKey)
    }

    override fun onClientTick(client: Minecraft) {
        while (openMenuKey.consumeClick()) {
            client.gui.setScreen(KeybindScreen(client.gui.screen()))
        }
        KeybindManager.onEndTick(client)
    }

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("keybinds").executes { ctx ->
                // Defer to the next tick: opening a screen mid-command would be overridden when the chat
                // screen that ran the command closes.
                val client = ctx.source.client
                client.execute { client.gui.setScreen(KeybindScreen(null)) }
                1
            },
        )
    }

    /**
     * A single row linking through to [KeybindScreen]. Custom shortcuts are a dynamic, add-and-remove list
     * with in-place key capture, which no config-menu row type expresses — so the settings menu offers the
     * door and the editor stays its own screen.
     */
    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("keybinds", ConfigGroup.CONTROLS) {
        action("open_screen") { screen -> Minecraft.getInstance().gui.setScreen(KeybindScreen(screen)) }
        // Resetting here removes every custom shortcut, which is drastic but is what "reset this tab" has to
        // mean when the tab's only content is the shortcut list.
        resetsTo(KeybindConfig.handle)
    }
}
