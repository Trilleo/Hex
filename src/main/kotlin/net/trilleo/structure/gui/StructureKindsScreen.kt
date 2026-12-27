package net.trilleo.structure.gui

import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.StringWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.trilleo.config.ConfigCategory
import net.trilleo.config.gui.ConfigEntryList
import net.trilleo.structure.StructureConfig
import net.trilleo.structure.StructureNames
import net.trilleo.structure.scan.StructureKind

/** Which kinds of structure to show, and in what colour. Built from [ConfigEntryList] rows like the settings themselves. */
class StructureKindsScreen(private val parent: Screen?) : Screen(Component.translatable("hex.structures.kinds.title")) {

    override fun init() {
        val list = addRenderableWidget(ConfigEntryList(minecraft, width, height - TOP - FOOTER, TOP, this))
        addRenderableWidget(StringWidget(MARGIN, 12, width - MARGIN * 2, 12, title, font))
        addRenderableWidget(
            Button.builder(Component.translatable("hex.structures.done")) { onClose() }
                .bounds(width / 2 - 50, height - 28, 100, 20).build(),
        )
        val rows = category()
        list.show(listOf(rows.title to rows.entries))
    }

    private fun category(): ConfigCategory = ConfigCategory.build("structure_kinds") {
        val s = StructureConfig.settings
        for (kind in StructureKind.entries) {
            val style = s.style(kind)
            val defaults = StructureConfig.defaultStyle(kind)
            toggle(
                StructureNames.of(kind),
                StructureNames.about(kind),
                default = defaults.show,
                get = { style.show },
                set = { style.show = it; StructureConfig.markDirty() },
            )
            color(
                Component.translatable("hex.structures.kinds.color", StructureNames.of(kind)),
                tooltip = null,
                default = defaults.color,
                chroma = true,
                get = { style.color },
                set = { style.color = it; StructureConfig.markDirty() },
            )
        }
    }

    override fun onClose() = minecraft.gui.setScreen(parent)

    override fun removed() = StructureConfig.save()

    private companion object {
        const val MARGIN = 24
        const val TOP = 32
        const val FOOTER = 40
    }
}
