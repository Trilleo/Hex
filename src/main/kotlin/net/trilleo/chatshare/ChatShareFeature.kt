package net.trilleo.chatshare

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.Screens
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.Tooltip
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.network.chat.Component
import net.trilleo.Hex
import net.trilleo.chatshare.gui.ChatShareScreen
import net.trilleo.command.Commands
import net.trilleo.config.ConfigCategory
import net.trilleo.config.ConfigGroup
import net.trilleo.feature.Feature
import net.trilleo.mixin.AbstractContainerScreenAccessor

/**
 * Share to chat: a panel that writes where you are — coordinates, island, server, held item, Skyblock date —
 * into all, party, guild, officer, co-op or a private message, in one click.
 *
 * Three doors in: a small button on the player inventory, an unbound keybind, and `/hexa share`.
 *
 * Like [net.trilleo.itemcustom.ItemCustomizeFeature], [enabled] stays at its default and behaviour is gated
 * on [ChatShareConfig.active] instead, so the settings tab survives the feature being switched off.
 */
object ChatShareFeature : Feature {
    override val id: String = "chat_share"

    private lateinit var openKey: KeyMapping

    override fun onInit() {
        ChatShareConfig.load()

        openKey = KeyMapping("key.hex.chat_share.open", InputConstants.UNKNOWN.value, Hex.KEY_CATEGORY)
        KeyMappingHelper.registerKeyMapping(openKey)

        // The player inventory only. On a chest or a Hypixel menu, opening the panel would close the menu on
        // the server — fine for a deliberate edit, a nasty surprise for a button sitting in the corner.
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is InventoryScreen) return@register
            if (!ChatShareConfig.active || !ChatShareConfig.settings.showButton) return@register

            val button = Button.builder(Component.literal(BUTTON_LABEL)) {
                Minecraft.getInstance().gui.setScreen(ChatShareScreen(fromInventory = true))
            }
                .size(BUTTON_SIZE, BUTTON_SIZE)
                .tooltip(Tooltip.create(Component.translatable("hex.chat_share.button.tooltip")))
                .build()
            place(screen, button)
            Screens.getWidgets(screen).add(button)

            // The recipe book slides the inventory sideways without re-running init, so the button follows the
            // panel every frame rather than being placed once.
            ScreenEvents.beforeExtract(screen).register { target, _, _, _, _ -> place(target, button) }
        }
    }

    override fun onClientTick(client: Minecraft) {
        while (openKey.consumeClick()) {
            if (ChatShareConfig.active && client.player != null) open(client)
        }
    }

    override fun registerCommands(hex: LiteralArgumentBuilder<FabricClientCommandSource>) {
        hex.then(
            Commands.literal("share").executes { ctx ->
                // Deferred: a screen opened mid-command is replaced when the chat screen that ran it closes.
                val client = ctx.source.client
                client.execute { open(client) }
                1
            },
        )
    }

    override fun settingsCategory(): ConfigCategory = ConfigCategory.build("chat_share", ConfigGroup.CHAT) {
        toggle(
            "enabled",
            default = true,
            get = { ChatShareConfig.active },
            set = { ChatShareConfig.settings.enabled = it; ChatShareConfig.save() },
        )
        toggle(
            "show_button",
            default = true,
            get = { ChatShareConfig.settings.showButton },
            set = { ChatShareConfig.settings.showButton = it; ChatShareConfig.save() },
        )
        action("open") { Minecraft.getInstance().gui.setScreen(ChatShareScreen(fromInventory = false)) }
        resetsTo(ChatShareConfig.handle)
    }

    private fun open(client: Minecraft) {
        client.gui.setScreen(ChatShareScreen(fromInventory = false))
    }

    /** Inside the inventory's top-right corner, above the crafting output, where vanilla draws nothing. */
    private fun place(screen: Screen, button: Button) {
        val accessor = screen as? AbstractContainerScreenAccessor ?: return
        button.setX(accessor.hexLeftPos() + BUTTON_X)
        button.setY(accessor.hexTopPos() + BUTTON_Y)
    }

    /** Not language — an envelope glyph from the default font, as `□` is for the options shortcut. */
    private const val BUTTON_LABEL = "✉"
    private const val BUTTON_SIZE = 14
    private const val BUTTON_X = 158
    private const val BUTTON_Y = 5
}
