package net.trilleo.blockhighlight.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.blockhighlight.BlockHighlightConfig
import net.trilleo.blockhighlight.BlockHighlightFeature
import net.trilleo.blockhighlight.BlockPresets
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.skyblock.LocationValue
import java.util.*

/**
 * The ready-made rules, one button each, grouped under headings. Pressing one copies it into the player's own
 * rules and leaves the screen open, so several can be added in a row.
 *
 * Built on [ConfigEntryList] with action rows, which gives the headings, scrolling and tooltips for nothing.
 */
class BlockPresetsScreen(private val parent: Screen?) :
    Screen(Component.translatable("hex.block_highlights.presets.title")) {

    private var list: ConfigEntryList? = null

    override fun init() {
        list = addRenderableWidget(ConfigEntryList(minecraft, width, height - TOP - FOOTER_HEIGHT, TOP, this))
        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))
        addRenderableWidget(
            Button.builder(Component.translatable("hex.block_highlights.done")) { onClose() }
                .bounds(width / 2 - BUTTON_WIDTH / 2, height - 28, BUTTON_WIDTH, 20).build(),
        )
        rebuild(preserveScroll = false)
    }

    private fun rebuild(preserveScroll: Boolean = true) {
        val sections = BlockPresets.Group.entries.map { group ->
            val category = ConfigCategory.build("block_presets") {
                BlockPresets.all.filter { it.group == group }.forEach { preset ->
                    // A rule named like the preset means it was added already; it can still be added again,
                    // and gets a numbered name, but the mark stops it happening by accident.
                    val added = BlockHighlightConfig.byName(preset.title.string.lowercase(Locale.ROOT)) != null
                    val where = LocationValue.entries(preset.island).joinToString(", ") { LocationValue.title(it) }.ifEmpty { "—" }
                    val label = Component.empty()
                        .append(if (added) Component.literal("✔ ") else Component.empty())
                        .append(preset.title)
                        .append(Component.literal("  ($where)"))
                    val tooltip = Component.literal(preset.blocks.joinToString("\n") { it.removePrefix("minecraft:") })
                    action(label, tooltip) {
                        BlockHighlightFeature.install(minecraft, preset.toRule(), openEditor = false)
                        rebuild()
                    }
                }
            }
            Component.translatable("hex.block_highlights.presets.group.${group.name.lowercase(Locale.ROOT)}") to category.entries
        }
        list?.show(sections, preserveScroll)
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
