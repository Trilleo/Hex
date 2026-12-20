package net.trilleo.blockprotect.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.blockprotect.BlockProtectConfig
import net.trilleo.blockprotect.BlockProtectFeature
import net.trilleo.blockprotect.BlockProtectPresets
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import java.util.*

/**
 * The ready-made protection rules, one button each. Pressing one copies it into the player's own rules and
 * leaves the screen open, so several can be added in a row.
 */
class ProtectPresetsScreen(private val parent: Screen?) :
    Screen(Component.translatable("hex.block_protect.presets.title")) {

    private var list: ConfigEntryList? = null

    override fun init() {
        list = addRenderableWidget(ConfigEntryList(minecraft, width, height - TOP - FOOTER_HEIGHT, TOP, this))
        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_protect.done")) { onClose() }
                .bounds(width / 2 - BUTTON_WIDTH / 2, height - 28, BUTTON_WIDTH, 20).build(),
        )
        rebuild(preserveScroll = false)
    }

    private fun rebuild(preserveScroll: Boolean = true) {
        val category = ConfigCategory.build("block_protect_presets") {
            BlockProtectPresets.all.forEach { preset ->
                // A rule named like the preset means it was added already; the mark stops a second by accident.
                val added = BlockProtectConfig.byName(preset.title.string.lowercase(Locale.ROOT)) != null
                val label = Component.empty()
                    .append(if (added) Component.literal("✔ ") else Component.empty())
                    .append(preset.title)
                val tooltip = Component.literal(preset.blocks.joinToString("\n") { it.removePrefix("minecraft:") })
                action(label, tooltip) {
                    BlockProtectFeature.install(minecraft, preset.toRule(), openEditor = false)
                    rebuild()
                }
            }
        }
        list?.show(listOf(category.title to category.entries), preserveScroll)
    }

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER_HEIGHT = 40
        const val BUTTON_WIDTH = 120
    }
}
